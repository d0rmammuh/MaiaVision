package com.maiavision.data

import android.content.Context
import com.maiavision.chess.OpeningBook
import com.maiavision.chess.OpeningRepertoireManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Persistent reactive store for Maia Vision's White & Black Opening Repertoire Picker,
 * 1-tap Mood Presets, and Anti-Repeat Session Rotation.
 */
object OpeningRepertoireStore {

    private const val PREFS_NAME = "maia_vision_opening_repertoire"
    private const val KEY_WHITE_IDS = "white_ids"
    private const val KEY_BLACK_E4_IDS = "black_e4_ids"
    private const val KEY_BLACK_D4_IDS = "black_d4_ids"
    private const val KEY_MOOD = "mood"
    private const val KEY_ANTI_REPEAT = "anti_repeat"

    private val _config = MutableStateFlow(OpeningRepertoireManager.RepertoireConfig())
    val config: StateFlow<OpeningRepertoireManager.RepertoireConfig> = _config.asStateFlow()

    @Volatile
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val loaded = OpeningRepertoireManager.RepertoireConfig(
            selectedWhiteIds = parseCsv(prefs.getString(KEY_WHITE_IDS, "")),
            selectedBlackVsE4Ids = parseCsv(prefs.getString(KEY_BLACK_E4_IDS, "")),
            selectedBlackVsD4Ids = parseCsv(prefs.getString(KEY_BLACK_D4_IDS, "")),
            mood = OpeningRepertoireManager.RepertoireMood.fromId(prefs.getString(KEY_MOOD, "balanced")),
            antiRepeatEnabled = prefs.getBoolean(KEY_ANTI_REPEAT, true)
        )
        _config.value = loaded
        OpeningBook.activeRepertoireConfig = loaded
        initialized = true
    }

    fun update(context: Context, transform: (OpeningRepertoireManager.RepertoireConfig) -> OpeningRepertoireManager.RepertoireConfig) {
        init(context)
        val next = transform(_config.value)
        _config.value = next
        OpeningBook.activeRepertoireConfig = next
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_WHITE_IDS, next.selectedWhiteIds.joinToString(","))
            .putString(KEY_BLACK_E4_IDS, next.selectedBlackVsE4Ids.joinToString(","))
            .putString(KEY_BLACK_D4_IDS, next.selectedBlackVsD4Ids.joinToString(","))
            .putString(KEY_MOOD, next.mood.id)
            .putBoolean(KEY_ANTI_REPEAT, next.antiRepeatEnabled)
            .apply()
    }

    fun toggleFamily(context: Context, side: String, familyId: String) {
        update(context) { cur ->
            when (side) {
                "WHITE" -> cur.copy(
                    selectedWhiteIds = if (familyId in cur.selectedWhiteIds) cur.selectedWhiteIds - familyId else cur.selectedWhiteIds + familyId
                )
                "BLACK_E4" -> cur.copy(
                    selectedBlackVsE4Ids = if (familyId in cur.selectedBlackVsE4Ids) cur.selectedBlackVsE4Ids - familyId else cur.selectedBlackVsE4Ids + familyId
                )
                else -> cur.copy(
                    selectedBlackVsD4Ids = if (familyId in cur.selectedBlackVsD4Ids) cur.selectedBlackVsD4Ids - familyId else cur.selectedBlackVsD4Ids + familyId
                )
            }
        }
    }

    fun setMood(context: Context, mood: OpeningRepertoireManager.RepertoireMood) {
        update(context) { it.copy(mood = mood) }
    }

    fun setAntiRepeat(context: Context, enabled: Boolean) {
        update(context) { it.copy(antiRepeatEnabled = enabled) }
    }

    fun clearSelections(context: Context) {
        update(context) {
            it.copy(
                selectedWhiteIds = emptySet(),
                selectedBlackVsE4Ids = emptySet(),
                selectedBlackVsD4Ids = emptySet()
            )
        }
    }

    private fun parseCsv(raw: String?): Set<String> =
        raw.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
}
