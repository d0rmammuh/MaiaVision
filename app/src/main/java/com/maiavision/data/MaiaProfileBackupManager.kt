package com.maiavision.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import com.maiavision.data.local.GameLibraryDatabase
import com.maiavision.data.local.GamePlatform
import com.maiavision.data.local.SyncAccountRecord
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Maia Vision v34.0 — Unified Device-Persistent Settings & Profile Backup System.
 *
 * Captures EVERY user setting in one versioned JSON snapshot:
 * - All Jetpack DataStore preferences (arrows, animations, bot Elo/style, Human Realism, premove, etc.)
 * - All SharedPreferences files (`maia_studio_lite`, `maia_arrow_palette`, `maia_opening_repertoire_v1`,
 *   `maia_turbo_state`, `maia_session_stats`)
 * - Saved Chess.com / Lichess sync accounts
 * - Named profile slots
 *
 * Auto-saves debounced changes to:
 * 1) App-private `filesDir/maia_profiles/autosave.json`
 * 2) Public `Documents/MaiaVision/maia_vision_autosave.json` via MediaStore (survives uninstall on Android 10+)
 * 3) Root (`su`) mirror on `/sdcard/Documents/MaiaVision/maia_vision_autosave.json` (zero-click auto-restore
 *    after reinstall on rooted OnePlus Pad 4 / rooted Android devices)
 */
object MaiaProfileBackupManager {

    private const val TAG = "MaiaProfileBackup"
    private const val SCHEMA_VERSION = 1
    private const val AUTOSAVE_FILENAME = "maia_vision_autosave.json"
    private const val PUBLIC_SUBDIR = "MaiaVision"
    private const val ROOT_BACKUP_PATH = "/sdcard/Documents/MaiaVision/maia_vision_autosave.json"
    private const val STUDIO_PREFS = "maia_studio_lite"
    private const val KEY_PROFILE_INITIALIZED = "profile_initialized_v34"
    private const val KEY_ACTIVE_PROFILE = "active_device_profile_name"
    private const val KEY_LAST_AUTOSAVE_MS = "last_profile_autosave_ms"

    private val SHARED_PREFS_FILES = listOf(
        "maia_studio_lite",
        "maia_arrow_palette",
        "maia_opening_repertoire_v1",
        "maia_turbo_state",
        "maia_session_stats"
    )

    data class ProfileMeta(
        val name: String,
        val savedAtMs: Long,
        val isActive: Boolean
    )

    data class RestoreOutcome(
        val restored: Boolean,
        val profileName: String = "Default",
        val savedAtMs: Long = 0L,
        val sourceLabel: String = ""
    )

    private val backupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var pendingAutoSaveJob: Job? = null
    @Volatile var lastAutoSavedMs: Long = 0L
        private set

    fun getActiveProfileName(context: Context): String {
        return context.applicationContext
            .getSharedPreferences(STUDIO_PREFS, Context.MODE_PRIVATE)
            .getString(KEY_ACTIVE_PROFILE, "Default")
            ?.takeIf { it.isNotBlank() } ?: "Default"
    }

    fun setActiveProfileName(context: Context, name: String) {
        val clean = sanitizeProfileName(name)
        context.applicationContext
            .getSharedPreferences(STUDIO_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACTIVE_PROFILE, clean)
            .apply()
    }

    fun getLastAutoSavedMs(context: Context): Long {
        if (lastAutoSavedMs > 0L) return lastAutoSavedMs
        return context.applicationContext
            .getSharedPreferences(STUDIO_PREFS, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_AUTOSAVE_MS, 0L)
    }

    fun sanitizeProfileName(raw: String): String {
        val cleaned = raw.trim().replace(Regex("[^A-Za-z0-9_\\- ]"), "").trim()
        return cleaned.ifBlank { "Default" }.take(32)
    }

    /**
     * Debounced (1.5s) automatic backup triggered whenever any setting changes.
     */
    fun scheduleAutoSave(
        context: Context,
        prefsRepo: PreferencesRepository,
        debounceMs: Long = 1500L,
        onSaved: ((Long) -> Unit)? = null
    ) {
        val appCtx = context.applicationContext
        pendingAutoSaveJob?.cancel()
        pendingAutoSaveJob = backupScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            val ts = performAutoSaveNow(appCtx, prefsRepo)
            if (ts > 0L) onSaved?.invoke(ts)
        }
    }

    suspend fun performAutoSaveNow(
        context: Context,
        prefsRepo: PreferencesRepository
    ): Long = withContext(Dispatchers.IO) {
        runCatching {
            val appCtx = context.applicationContext
            val activeName = getActiveProfileName(appCtx)
            val json = buildFullBackupJson(appCtx, prefsRepo, activeName, includeNamedProfiles = true)
            val now = System.currentTimeMillis()

            // 1. Private internal mirror
            val dir = File(appCtx.filesDir, "maia_profiles").apply { mkdirs() }
            File(dir, AUTOSAVE_FILENAME).writeText(json, Charsets.UTF_8)

            // 2. Public Documents/MaiaVision via MediaStore (survives uninstall on Android 10+)
            writePublicDocumentsBackup(appCtx, json)

            // 3. Root (su) mirror for zero-click auto-restore after reinstall on rooted devices
            writeRootMirrorIfAvailable(json)

            lastAutoSavedMs = now
            appCtx.getSharedPreferences(STUDIO_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putLong(KEY_LAST_AUTOSAVE_MS, now)
                .putBoolean(KEY_PROFILE_INITIALIZED, true)
                .apply()
            now
        }.getOrElse { e ->
            Log.w(TAG, "Auto-save failed: ${e.message}")
            0L
        }
    }

    /**
     * Called once on app startup. If this is a fresh install (no local settings initialized yet),
     * attempts zero-click auto-restore from Root mirror or MediaStore `Documents/MaiaVision/`.
     */
    suspend fun tryAutoRestoreOnFreshInstall(
        context: Context,
        prefsRepo: PreferencesRepository
    ): RestoreOutcome = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val sp = appCtx.getSharedPreferences(STUDIO_PREFS, Context.MODE_PRIVATE)
        if (sp.getBoolean(KEY_PROFILE_INITIALIZED, false)) {
            return@withContext RestoreOutcome(restored = false)
        }

        // Try 1: Root (su) read of /sdcard/Documents/MaiaVision/maia_vision_autosave.json
        val rootJson = readRootMirrorIfAvailable()
        if (!rootJson.isNullOrBlank()) {
            val outcome = applyFullBackupJson(appCtx, prefsRepo, rootJson, sourceLabel = "Root Auto-Backup")
            if (outcome.restored) {
                sp.edit().putBoolean(KEY_PROFILE_INITIALIZED, true).apply()
                return@withContext outcome
            }
        }

        // Try 2: Public Documents/MaiaVision via MediaStore / direct file
        val publicJson = readPublicDocumentsBackup(appCtx)
        if (!publicJson.isNullOrBlank()) {
            val outcome = applyFullBackupJson(appCtx, prefsRepo, publicJson, sourceLabel = "Documents/MaiaVision")
            if (outcome.restored) {
                sp.edit().putBoolean(KEY_PROFILE_INITIALIZED, true).apply()
                return@withContext outcome
            }
        }

        // Mark initialized so we don't repeatedly probe on every launch
        sp.edit().putBoolean(KEY_PROFILE_INITIALIZED, true).apply()
        RestoreOutcome(restored = false)
    }

    suspend fun saveNamedProfile(
        context: Context,
        prefsRepo: PreferencesRepository,
        profileName: String
    ): ProfileMeta = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val clean = sanitizeProfileName(profileName)
        setActiveProfileName(appCtx, clean)
        val json = buildFullBackupJson(appCtx, prefsRepo, clean, includeNamedProfiles = false)
        val dir = File(appCtx.filesDir, "maia_profiles/named").apply { mkdirs() }
        val fileKey = clean.lowercase().replace(Regex("[^a-z0-9_\\-]"), "_")
        File(dir, "$fileKey.json").writeText(json, Charsets.UTF_8)
        val now = performAutoSaveNow(appCtx, prefsRepo)
        ProfileMeta(name = clean, savedAtMs = if (now > 0L) now else System.currentTimeMillis(), isActive = true)
    }

    suspend fun loadNamedProfile(
        context: Context,
        prefsRepo: PreferencesRepository,
        profileName: String
    ): RestoreOutcome = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val clean = sanitizeProfileName(profileName)
        val dir = File(appCtx.filesDir, "maia_profiles/named")
        val fileKey = clean.lowercase().replace(Regex("[^a-z0-9_\\-]"), "_")
        val file = File(dir, "$fileKey.json")
        if (!file.exists()) return@withContext RestoreOutcome(restored = false)
        val json = file.readText(Charsets.UTF_8)
        val outcome = applyFullBackupJson(appCtx, prefsRepo, json, sourceLabel = "Profile: $clean")
        if (outcome.restored) {
            setActiveProfileName(appCtx, clean)
            performAutoSaveNow(appCtx, prefsRepo)
        }
        outcome
    }

    fun deleteNamedProfile(context: Context, profileName: String): Boolean {
        val clean = sanitizeProfileName(profileName)
        val dir = File(context.applicationContext.filesDir, "maia_profiles/named")
        val fileKey = clean.lowercase().replace(Regex("[^a-z0-9_\\-]"), "_")
        val file = File(dir, "$fileKey.json")
        return file.exists() && file.delete()
    }

    fun listNamedProfiles(context: Context): List<ProfileMeta> {
        val appCtx = context.applicationContext
        val active = getActiveProfileName(appCtx)
        val dir = File(appCtx.filesDir, "maia_profiles/named")
        if (!dir.exists()) return emptyList()
        return dir.listFiles { f -> f.isFile && f.name.endsWith(".json") }
            ?.mapNotNull { file ->
                runCatching {
                    val obj = JSONObject(file.readText(Charsets.UTF_8))
                    val name = obj.optString("profileName", file.nameWithoutExtension).ifBlank { file.nameWithoutExtension }
                    val ts = obj.optLong("savedAtMs", file.lastModified())
                    ProfileMeta(name = name, savedAtMs = ts, isActive = name.equals(active, ignoreCase = true))
                }.getOrNull()
            }
            ?.sortedByDescending { it.savedAtMs }
            ?: emptyList()
    }

    suspend fun exportToUri(
        context: Context,
        prefsRepo: PreferencesRepository,
        uri: Uri
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val appCtx = context.applicationContext
            val json = buildFullBackupJson(appCtx, prefsRepo, getActiveProfileName(appCtx), includeNamedProfiles = true)
            appCtx.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
            } ?: return@runCatching false
            true
        }.getOrDefault(false)
    }

    suspend fun importFromUri(
        context: Context,
        prefsRepo: PreferencesRepository,
        uri: Uri
    ): RestoreOutcome = withContext(Dispatchers.IO) {
        runCatching {
            val appCtx = context.applicationContext
            val json = appCtx.contentResolver.openInputStream(uri)?.use { inp ->
                inp.readBytes().toString(Charsets.UTF_8)
            } ?: return@runCatching RestoreOutcome(restored = false)
            val outcome = applyFullBackupJson(appCtx, prefsRepo, json, sourceLabel = "Imported File")
            if (outcome.restored) {
                performAutoSaveNow(appCtx, prefsRepo)
            }
            outcome
        }.getOrDefault(RestoreOutcome(restored = false))
    }

    suspend fun buildFullBackupJson(
        context: Context,
        prefsRepo: PreferencesRepository,
        profileName: String,
        includeNamedProfiles: Boolean
    ): String {
        val root = JSONObject()
        root.put("schemaVersion", SCHEMA_VERSION)
        root.put("profileName", sanitizeProfileName(profileName))
        root.put("savedAtMs", System.currentTimeMillis())

        // 1. Jetpack DataStore (every key/value)
        root.put("dataStore", prefsRepo.exportAllAsJson())

        // 2. All SharedPreferences files
        val spBundle = JSONObject()
        for (spName in SHARED_PREFS_FILES) {
            val sp = context.getSharedPreferences(spName, Context.MODE_PRIVATE)
            spBundle.put(spName, serializeSharedPrefsMap(sp.all))
        }
        root.put("sharedPrefs", spBundle)

        // 3. Chess.com & Lichess sync accounts
        val accountsArr = JSONArray()
        runCatching {
            val db = GameLibraryDatabase.getInstance(context)
            for (acc in db.listAccounts()) {
                accountsArr.put(
                    JSONObject().apply {
                        put("accountKey", acc.accountKey)
                        put("platform", acc.platform.wire)
                        put("username", acc.username)
                        put("lastSyncedMs", acc.lastSyncedMs)
                        put("totalGames", acc.totalGames)
                    }
                )
            }
        }
        root.put("syncAccounts", accountsArr)

        // 4. Named profiles embedded so uninstall preserves ALL slots
        if (includeNamedProfiles) {
            val namedDir = File(context.filesDir, "maia_profiles/named")
            val namedObj = JSONObject()
            if (namedDir.exists()) {
                namedDir.listFiles { f -> f.isFile && f.name.endsWith(".json") }?.forEach { f ->
                    runCatching { namedObj.put(f.name, f.readText(Charsets.UTF_8)) }
                }
            }
            root.put("namedProfiles", namedObj)
        }

        return root.toString(2)
    }

    suspend fun applyFullBackupJson(
        context: Context,
        prefsRepo: PreferencesRepository,
        rawJson: String,
        sourceLabel: String
    ): RestoreOutcome {
        return runCatching {
            val root = JSONObject(rawJson)
            if (!root.has("dataStore") && !root.has("sharedPrefs")) {
                return@runCatching RestoreOutcome(restored = false)
            }
            val profileName = root.optString("profileName", "Default").ifBlank { "Default" }
            val savedAtMs = root.optLong("savedAtMs", System.currentTimeMillis())

            // 1. Restore Jetpack DataStore
            root.optJSONObject("dataStore")?.let { dsObj ->
                prefsRepo.importAllFromJson(dsObj)
            }

            // 2. Restore SharedPreferences files
            root.optJSONObject("sharedPrefs")?.let { spBundle ->
                for (spName in SHARED_PREFS_FILES) {
                    val entries = spBundle.optJSONObject(spName) ?: continue
                    val sp = context.getSharedPreferences(spName, Context.MODE_PRIVATE)
                    restoreSharedPrefsFromJson(sp.edit(), entries)
                }
            }

            // 3. Re-initialize OpeningRepertoireStore in-memory cache
            runCatching { OpeningRepertoireStore.init(context.applicationContext) }

            // 4. Restore Chess.com / Lichess sync accounts
            root.optJSONArray("syncAccounts")?.let { arr ->
                runCatching {
                    val db = GameLibraryDatabase.getInstance(context)
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val key = o.optString("accountKey").takeIf { it.isNotBlank() } ?: continue
                        val username = o.optString("username").takeIf { it.isNotBlank() } ?: continue
                        val platform = GamePlatform.fromWire(o.optString("platform", "chesscom"))
                        db.upsertAccount(
                            SyncAccountRecord(
                                accountKey = key,
                                platform = platform,
                                username = username,
                                lastSyncedMs = 0L, // Trigger fresh game sync on restored device
                                totalGames = 0
                            )
                        )
                    }
                }
            }

            // 5. Restore embedded named profiles
            root.optJSONObject("namedProfiles")?.let { namedObj ->
                val namedDir = File(context.filesDir, "maia_profiles/named").apply { mkdirs() }
                val keys = namedObj.keys()
                while (keys.hasNext()) {
                    val fname = keys.next()
                    if (fname.endsWith(".json") && !fname.contains("/") && !fname.contains("..")) {
                        runCatching {
                            File(namedDir, fname).writeText(namedObj.getString(fname), Charsets.UTF_8)
                        }
                    }
                }
            }

            setActiveProfileName(context, profileName)
            RestoreOutcome(
                restored = true,
                profileName = profileName,
                savedAtMs = savedAtMs,
                sourceLabel = sourceLabel
            )
        }.getOrElse { e ->
            Log.w(TAG, "Restore failed: ${e.message}")
            RestoreOutcome(restored = false)
        }
    }

    internal fun serializeSharedPrefsMap(entries: Map<String, *>): JSONObject {
        val out = JSONObject()
        for ((k, v) in entries) {
            if (v == null) continue
            val item = JSONObject()
            when (v) {
                is Boolean -> {
                    item.put("t", "B")
                    item.put("v", v)
                }
                is Int -> {
                    item.put("t", "I")
                    item.put("v", v)
                }
                is Long -> {
                    item.put("t", "L")
                    item.put("v", v)
                }
                is Float -> {
                    item.put("t", "F")
                    item.put("v", v.toDouble())
                }
                is String -> {
                    item.put("t", "S")
                    item.put("v", v)
                }
                is Set<*> -> {
                    item.put("t", "SS")
                    val arr = JSONArray()
                    v.forEach { if (it is String) arr.put(it) }
                    item.put("v", arr)
                }
                else -> continue
            }
            out.put(k, item)
        }
        return out
    }

    internal fun restoreSharedPrefsFromJson(
        editor: android.content.SharedPreferences.Editor,
        entries: JSONObject
    ) {
        val keys = entries.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val item = entries.optJSONObject(k) ?: continue
            when (item.optString("t")) {
                "B" -> editor.putBoolean(k, item.optBoolean("v"))
                "I" -> editor.putInt(k, item.optInt("v"))
                "L" -> editor.putLong(k, item.optLong("v"))
                "F" -> editor.putFloat(k, item.optDouble("v").toFloat())
                "S" -> editor.putString(k, item.optString("v"))
                "SS" -> {
                    val arr = item.optJSONArray("v")
                    val set = LinkedHashSet<String>()
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            set.add(arr.optString(i))
                        }
                    }
                    editor.putStringSet(k, set)
                }
            }
        }
        editor.apply()
    }

    private fun writePublicDocumentsBackup(context: Context, json: String) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val collection = MediaStore.Files.getContentUri("external")
                val relPath = "${Environment.DIRECTORY_DOCUMENTS}/$PUBLIC_SUBDIR/"
                val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} = ?"
                val selectionArgs = arrayOf(AUTOSAVE_FILENAME, relPath)
                var targetUri: Uri? = null
                resolver.query(collection, arrayOf(MediaStore.MediaColumns._ID), selection, selectionArgs, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val id = c.getLong(0)
                        targetUri = Uri.withAppendedPath(collection, id.toString())
                    }
                }
                if (targetUri == null) {
                    val cv = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, AUTOSAVE_FILENAME)
                        put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
                        put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
                    }
                    targetUri = resolver.insert(collection, cv)
                }
                targetUri?.let { uri ->
                    resolver.openOutputStream(uri, "wt")?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                val docs = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
                val dir = File(docs, PUBLIC_SUBDIR).apply { mkdirs() }
                File(dir, AUTOSAVE_FILENAME).writeText(json, Charsets.UTF_8)
            }
        }.onFailure { e ->
            Log.d(TAG, "Public MediaStore write skipped: ${e.message}")
        }
    }

    private fun readPublicDocumentsBackup(context: Context): String? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val collection = MediaStore.Files.getContentUri("external")
                val relPath = "${Environment.DIRECTORY_DOCUMENTS}/$PUBLIC_SUBDIR/"
                val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} = ?"
                val selectionArgs = arrayOf(AUTOSAVE_FILENAME, relPath)
                resolver.query(collection, arrayOf(MediaStore.MediaColumns._ID), selection, selectionArgs, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val uri = Uri.withAppendedPath(collection, c.getLong(0).toString())
                        return@runCatching resolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                    }
                }
                null
            } else {
                @Suppress("DEPRECATION")
                val docs = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
                val f = File(File(docs, PUBLIC_SUBDIR), AUTOSAVE_FILENAME)
                if (f.exists()) f.readText(Charsets.UTF_8) else null
            }
        }.getOrNull()
    }

    private fun writeRootMirrorIfAvailable(json: String) {
        runCatching {
            val proc = ProcessBuilder("su", "-c", "mkdir -p /sdcard/Documents/MaiaVision && cat > $ROOT_BACKUP_PATH")
                .redirectErrorStream(true)
                .start()
            proc.outputStream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            proc.waitFor()
        }
    }

    private fun readRootMirrorIfAvailable(): String? {
        return runCatching {
            val proc = ProcessBuilder("su", "-c", "test -f $ROOT_BACKUP_PATH && cat $ROOT_BACKUP_PATH")
                .redirectErrorStream(false)
                .start()
            val text = proc.inputStream.bufferedReader(Charsets.UTF_8).readText()
            val exit = proc.waitFor()
            if (exit == 0 && text.trimStart().startsWith("{")) text else null
        }.getOrNull()
    }
}
