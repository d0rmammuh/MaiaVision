package com.maiavision.engine

import android.os.Build
import android.os.Process
import android.util.Log
import android.view.Display
import android.view.Window
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

internal data class PrewarmStats(
    val fileName: String,
    val bytesWarmed: Long,
    val durationMs: Long,
    val skippedCooldown: Boolean
)

internal data class RootTelemetrySnapshot(
    val isRootAvailable: Boolean = false,
    val deviceTempC: Float = -1f,
    val batteryTempC: Float = -1f,
    val thermalSource: String = "SoC",
    val thermalThrottled: Boolean = false,
    val ramTotalMb: Int = 0,
    val ramAvailableMb: Int = 0,
    val appRssMb: Int = 0,
    val cpuMaxMhz: Int = 0,
    val oomScoreAdj: Int = 0,
    val activeBoostLabel: String = "Normal",
    val maxSupportedHz: Float = 0f,
    val currentAppliedHz: Float = 0f
)

/**
 * Maia Vision v35.5 — Safe Root & Hardware Performance Manager (Su + Non-Root Fallbacks).
 *
 * Provides safe, reversible performance optimizations with Dual Thermal Guard
 * (auto-step-down at SoC >= 82°C or Battery >= 45°C):
 * 1) Anti-Kill RAM Lock (`oom_score_adj = -500` with readback verification & resume re-lock).
 * 2) TID-level CPU/I/O Boost (each thread under proc task dir: `renice -n -12`, `taskset` perf cores, `ionice`).
 * 3) Engine-Active Performance Profile with 15s idle-hold debounce (zero per-move su fork jitter in Bullet/Blitz).
 * 4) Adaptive Max Refresh Rate (`preferredDisplayModeId` + `preferredRefreshRate` + integer Hz root lock).
 *
 * Safely no-ops on non-rooted devices without disabling device thermal protection or unsafe overclocking.
 */
object RootTurboManager {
    private const val TAG = "RootTurboManager"
    const val THERMAL_THROTTLE_THRESHOLD_C = 82.0f
    const val BATTERY_THROTTLE_THRESHOLD_C = 45.0f
    internal const val ENGINE_BOOST_IDLE_HOLD_MS = 15_000L

    private val CPU_ZONE_INCLUDE_TOKENS = listOf(
        "cpu", "tsens", "soc", "ap_", "ap-", "big", "prime", "silver", "gold",
        "cluster", "core", "kryo", "oryon", "sdm", "sm8", "mtktscpu", "exynos"
    )
    private val CPU_ZONE_EXCLUDE_TOKENS = listOf(
        "virtual", "trip", "max", "limit", "skin", "quiet", "batt", "chg",
        "usb", "pa_", "modem", "xo", "ddr", "pmic", "wcn", "camera", "flash",
        "display", "backlight", "ambient", "board", "shell", "sys-therm", "step",
        "gpu", "npu", "video", "mdss", "wlan", "bt_"
    )

    @Volatile
    var isRootAvailable: Boolean? = null
        private set

    @Volatile
    var thermalGuardTripped: Boolean = false
        private set

    @Volatile
    var isCpuBoostCurrentlyApplied: Boolean = false
        private set

    @Volatile
    private var lastMeasuredSocTempC: Float = -1f

    @Volatile
    private var lastEngineActiveAtMs: Long = 0L

    @Volatile
    private var savedMinRefreshRate: String? = null

    @Volatile
    private var savedPeakRefreshRate: String? = null

    @Volatile
    private var refreshRateLockedByUs: Boolean = false

    @Volatile
    private var appliedRefreshHz: Float = 0f

    @Volatile
    var isWebViewRendererLocked: Boolean = false
        private set

    private val lastPrewarmAtMs = ConcurrentHashMap<String, Long>()

    fun thermalGuardShouldThrottle(
        socTempC: Float,
        batteryTempC: Float = -1f
    ): Boolean {
        val socHot = socTempC > 0f && socTempC >= THERMAL_THROTTLE_THRESHOLD_C
        val batHot = batteryTempC > 0f && batteryTempC >= BATTERY_THROTTLE_THRESHOLD_C
        return socHot || batHot
    }

    internal fun isCpuThermalZoneType(rawType: String): Boolean {
        val t = rawType.trim().lowercase()
        if (t.isEmpty()) return false
        if (CPU_ZONE_EXCLUDE_TOKENS.any { t.contains(it) }) return false
        return CPU_ZONE_INCLUDE_TOKENS.any { t.contains(it) }
    }

    internal fun normalizeThermalRaw(raw: Float?): Float? {
        if (raw == null || raw <= 0f) return null
        val c = when {
            raw >= 1000f -> raw / 1000f
            raw > 125f -> raw / 10f
            else -> raw
        }
        return if (c in 15f..105f) c else null
    }

    /**
     * Parses `type|temp` lines from thermal_zone sysfs entries, filters strictly to CPU/SoC zones,
     * and returns the median temperature to eliminate Snapdragon virtual/trip-point sentinel spikes (e.g. 95°C).
     */
    internal fun selectCpuThermalTempC(zoneTypeAndRawTemps: List<Pair<String, Float?>>): Float {
        val cpuReadings = zoneTypeAndRawTemps
            .asSequence()
            .filter { (type, _) -> isCpuThermalZoneType(type) }
            .mapNotNull { (_, raw) -> normalizeThermalRaw(raw) }
            .sorted()
            .toList()
        if (cpuReadings.isEmpty()) return -1f
        val mid = cpuReadings.size / 2
        return if (cpuReadings.size % 2 == 1) {
            cpuReadings[mid]
        } else {
            (cpuReadings[mid - 1] + cpuReadings[mid]) * 0.5f
        }
    }

    internal fun shouldRevertIdleEngineBoost(
        nowMs: Long,
        lastActiveMs: Long,
        holdMs: Long = ENGINE_BOOST_IDLE_HOLD_MS
    ): Boolean {
        if (lastActiveMs <= 0L) return true
        return (nowMs - lastActiveMs) >= holdMs
    }

    fun resolveMaxRefreshRateHz(display: Display?): Float {
        if (display == null) return 60f
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            display.supportedModes.maxOfOrNull { it.refreshRate } ?: display.refreshRate
        } else {
            display.refreshRate
        }
    }

    /**
     * Non-root Window refresh rate hint via Display.supportedModes + preferredRefreshRate.
     * Setting both preferredDisplayModeId and preferredRefreshRate improves 144Hz lock on ColorOS/OxygenOS panels.
     */
    fun applyWindowPreferredRefreshRate(window: Window?, display: Display?, enableMax: Boolean): Float {
        if (window == null || display == null) return 60f
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return display.refreshRate
        return try {
            val attrs = window.attributes
            if (enableMax) {
                val bestMode = display.supportedModes.maxByOrNull { it.refreshRate }
                if (bestMode != null) {
                    attrs.preferredDisplayModeId = bestMode.modeId
                    attrs.preferredRefreshRate = bestMode.refreshRate
                    window.attributes = attrs
                    appliedRefreshHz = bestMode.refreshRate
                    return bestMode.refreshRate
                }
            } else {
                attrs.preferredDisplayModeId = 0
                attrs.preferredRefreshRate = 0f
                window.attributes = attrs
                appliedRefreshHz = display.refreshRate
            }
            display.refreshRate
        } catch (e: Throwable) {
            Log.d(TAG, "preferredDisplayModeId skipped: ${e.message}")
            display.refreshRate
        }
    }

    fun readSelfOomScoreAdj(): Int {
        return try {
            File("/proc/self/oom_score_adj").readText().trim().toIntOrNull() ?: 0
        } catch (_: Exception) {
            0
        }
    }

    suspend fun checkRootAvailable(forceRecheck: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        if (!forceRecheck && isRootAvailable != null) return@withContext isRootAvailable == true
        val out = runSuCommand("id", timeoutMs = 1500L)
        val ok = out != null && out.contains("uid=0")
        isRootAvailable = ok
        Log.i(TAG, "Root check: available=$ok")
        ok
    }

    internal suspend fun readTelemetrySnapshot(
        batteryTempC: Float = -1f,
        maxSupportedHz: Float = 0f,
        currentAppliedHz: Float = appliedRefreshHz
    ): RootTelemetrySnapshot = withContext(Dispatchers.IO) {
        val rootOk = isRootAvailable ?: false
        var memTotalMb = 0
        var memAvailMb = 0
        try {
            File("/proc/meminfo").forEachLine { line ->
                when {
                    line.startsWith("MemTotal:") -> memTotalMb = extractKbToMb(line)
                    line.startsWith("MemAvailable:") -> memAvailMb = extractKbToMb(line)
                }
            }
        } catch (_: Exception) {
        }

        var rssMb = 0
        try {
            File("/proc/self/status").forEachLine { line ->
                if (line.startsWith("VmRSS:")) rssMb = extractKbToMb(line)
            }
        } catch (_: Exception) {
        }

        val oomAdj = readSelfOomScoreAdj()

        var maxCpuMhz = 0
        try {
            val cpus = Runtime.getRuntime().availableProcessors().coerceIn(1, 16)
            for (i in 0 until cpus) {
                val cur = File("/sys/devices/system/cpu/cpu$i/cpufreq/scaling_cur_freq")
                    .takeIf { it.canRead() }?.readText()?.trim()?.toIntOrNull()
                    ?: File("/sys/devices/system/cpu/cpu$i/cpufreq/cpuinfo_max_freq")
                        .takeIf { it.canRead() }?.readText()?.trim()?.toIntOrNull()
                    ?: 0
                val mhz = cur / 1000
                if (mhz > maxCpuMhz) maxCpuMhz = mhz
            }
        } catch (_: Exception) {
        }

        var socTempC = readThermalTempDirect()
        if (socTempC < 0f && rootOk) {
            val suOut = runSuCommand(
                "for z in /sys/class/thermal/thermal_zone*; do " +
                    "t=\$(cat \"\$z/type\" 2>/dev/null); " +
                    "v=\$(cat \"\$z/temp\" 2>/dev/null); " +
                    "[ -n \"\$t\" ] && [ -n \"\$v\" ] && echo \"\$t|\$v\"; " +
                    "done",
                timeoutMs = 1200L
            )
            if (suOut != null) {
                val pairs = suOut.lineSequence().mapNotNull { line ->
                    val sep = line.indexOf('|')
                    if (sep <= 0) null
                    else line.substring(0, sep).trim() to line.substring(sep + 1).trim().toFloatOrNull()
                }.toList()
                socTempC = selectCpuThermalTempC(pairs)
            }
        }
        if (socTempC > 0f) {
            lastMeasuredSocTempC = socTempC
        }
        val effectiveTemp = if (socTempC > 0f) socTempC else batteryTempC
        val thermalSource = if (socTempC > 0f) "SoC" else "Battery"
        val throttled = thermalGuardShouldThrottle(socTempC, batteryTempC)
        thermalGuardTripped = throttled

        val boostLabel = when {
            throttled -> {
                val hotStr = if (socTempC >= THERMAL_THROTTLE_THRESHOLD_C) {
                    "SoC ${socTempC.toInt()}°C"
                } else {
                    "Bat ${batteryTempC.toInt()}°C"
                }
                "Thermal Guard ($hotStr)"
            }
            isCpuBoostCurrentlyApplied -> "Prime TID Boost"
            else -> "Balanced"
        }

        RootTelemetrySnapshot(
            isRootAvailable = rootOk,
            deviceTempC = effectiveTemp,
            batteryTempC = batteryTempC,
            thermalSource = thermalSource,
            thermalThrottled = throttled,
            ramTotalMb = memTotalMb,
            ramAvailableMb = memAvailMb,
            appRssMb = rssMb,
            cpuMaxMhz = maxCpuMhz,
            oomScoreAdj = oomAdj,
            activeBoostLabel = boostLabel,
            maxSupportedHz = maxSupportedHz,
            currentAppliedHz = if (currentAppliedHz > 0f) currentAppliedHz else maxSupportedHz
        )
    }

    private fun readThermalTempDirect(): Float {
        return try {
            val dir = File("/sys/class/thermal")
            if (!dir.exists() || !dir.isDirectory) return -1f
            val zones = dir.listFiles { f -> f.name.startsWith("thermal_zone") } ?: return -1f
            val pairs = zones.mapNotNull { zone ->
                val typeFile = File(zone, "type")
                val tempFile = File(zone, "temp")
                if (typeFile.canRead() && tempFile.canRead()) {
                    val t = runCatching { typeFile.readText().trim() }.getOrNull() ?: return@mapNotNull null
                    val v = runCatching { tempFile.readText().trim().toFloatOrNull() }.getOrNull()
                    t to v
                } else {
                    null
                }
            }
            selectCpuThermalTempC(pairs)
        } catch (_: Exception) {
            -1f
        }
    }

    private fun extractKbToMb(line: String): Int {
        val num = line.substringAfter(':').trim().substringBefore(' ').toLongOrNull() ?: return 0
        return (num / 1024L).toInt().coerceAtLeast(0)
    }

    suspend fun applyAntiKillRamLock(enabled: Boolean): Boolean = withContext(Dispatchers.IO) {
        if (!checkRootAvailable()) return@withContext false
        val pid = Process.myPid()
        val score = if (enabled) -500 else 0
        val res = runSuCommand("echo $score > /proc/$pid/oom_score_adj && cat /proc/$pid/oom_score_adj")
        val verifiedScore = res?.trim()?.toIntOrNull() ?: readSelfOomScoreAdj()
        val ok = if (enabled) verifiedScore <= -400 else verifiedScore >= -100
        applyWebViewRendererLock(enabled)
        Log.i(TAG, "Anti-Kill RAM lock ($enabled, target=$score, actual=$verifiedScore): ok=$ok")
        ok
    }

    /**
     * TID-level boost over all task threads (`renice -n -12` + `taskset` perf cores + `ionice`),
     * gated by Dual Thermal Guard (SoC >= 82°C or Battery >= 45°C).
     */
    suspend fun applyCpuPerformanceBoost(
        enabled: Boolean,
        batteryTempC: Float = -1f
    ): Boolean = withContext(Dispatchers.IO) {
        if (!checkRootAvailable()) return@withContext false
        if (enabled && thermalGuardShouldThrottle(lastMeasuredSocTempC, batteryTempC)) {
            thermalGuardTripped = true
            if (isCpuBoostCurrentlyApplied) revertCpuBoostInternal()
            Log.w(
                TAG,
                "Thermal Guard active (SoC=${lastMeasuredSocTempC}°C/${THERMAL_THROTTLE_THRESHOLD_C}°C, " +
                    "Bat=${batteryTempC}°C/${BATTERY_THROTTLE_THRESHOLD_C}°C): skipping CPU boost"
            )
            return@withContext false
        }
        val pid = Process.myPid()
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(2)
        val allMask = ((1L shl cores.coerceAtMost(30)) - 1L).toString(16)
        val perfStart = (cores / 2).coerceAtLeast(1)
        var perfMaskVal = 0L
        for (c in perfStart until cores.coerceAtMost(30)) {
            perfMaskVal = perfMaskVal or (1L shl c)
        }
        val targetMask = if (enabled && perfMaskVal > 0L) perfMaskVal.toString(16) else allMask
        val niceVal = if (enabled) -12 else 0
        val ioArgs = if (enabled) "-c 1 -n 2" else "-c 0"
        val cmd = """
            for tid in /proc/$pid/task/*; do
              t=${'$'}{tid##*/}
              renice -n $niceVal -p "${'$'}t" 2>/dev/null
              taskset -p $targetMask "${'$'}t" 2>/dev/null
              ionice $ioArgs -p "${'$'}t" 2>/dev/null
            done
            renice -n $niceVal -p $pid 2>/dev/null
            taskset -ap $targetMask $pid 2>/dev/null
            echo ok
        """.trimIndent()
        val res = runSuCommand(cmd, timeoutMs = 2500L)
        val ok = res != null && res.contains("ok")
        isCpuBoostCurrentlyApplied = enabled && ok
        if (isCpuBoostCurrentlyApplied) {
            lastEngineActiveAtMs = System.currentTimeMillis()
        }
        Log.i(TAG, "TID CPU Boost ($enabled, mask=0x$targetMask, nice=$niceVal): ok=$ok")
        ok
    }

    private fun revertCpuBoostInternal(): Boolean {
        val pid = Process.myPid()
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(2)
        val allMask = ((1L shl cores.coerceAtMost(30)) - 1L).toString(16)
        val cmd = """
            for tid in /proc/$pid/task/*; do
              t=${'$'}{tid##*/}
              renice -n 0 -p "${'$'}t" 2>/dev/null
              taskset -p $allMask "${'$'}t" 2>/dev/null
              ionice -c 0 -p "${'$'}t" 2>/dev/null
            done
            echo ok
        """.trimIndent()
        val res = runSuCommand(cmd, timeoutMs = 2000L)
        isCpuBoostCurrentlyApplied = false
        return res != null && res.contains("ok")
    }

    /**
     * Engine-Active Profile: applies TID boost while engine is actively inferring if `engineOnlyMode == true`,
     * and holds the boost for 15s of idle before reverting so Bullet/Blitz moves never pay per-move su fork latency.
     */
    suspend fun applyEngineActiveProfile(
        isAnalyzing: Boolean,
        boostEnabled: Boolean,
        engineOnlyMode: Boolean,
        batteryTempC: Float = -1f
    ) {
        if (!boostEnabled || isRootAvailable != true) {
            if (isCpuBoostCurrentlyApplied) applyCpuPerformanceBoost(false)
            return
        }
        val nowMs = System.currentTimeMillis()
        if (isAnalyzing) {
            lastEngineActiveAtMs = nowMs
        }
        val shouldBoostNow = if (engineOnlyMode) {
            isAnalyzing || (isCpuBoostCurrentlyApplied && !shouldRevertIdleEngineBoost(nowMs, lastEngineActiveAtMs))
        } else {
            true
        }
        if (shouldBoostNow && !isCpuBoostCurrentlyApplied) {
            applyCpuPerformanceBoost(true, batteryTempC)
        } else if (!shouldBoostNow && isCpuBoostCurrentlyApplied) {
            applyCpuPerformanceBoost(false)
        }
    }

    suspend fun applyRefreshRate144Lock(
        enabled: Boolean,
        targetHz: Float = 144f,
        context: android.content.Context? = null
    ): Boolean = withContext(Dispatchers.IO) {
        if (!checkRootAvailable()) return@withContext false
        val sp = context?.applicationContext?.getSharedPreferences("maia_turbo_state", android.content.Context.MODE_PRIVATE)
        if (enabled) {
            val safeHz = targetHz.coerceIn(60f, 240f)
            // Integer Hz string (e.g. "144") is honored reliably by ColorOS/OxygenOS/OnePlus Pad panels.
            val hzIntStr = safeHz.roundToInt().toString()
            if (!refreshRateLockedByUs) {
                val prevPersistedLocked = sp?.getBoolean("refresh_locked_by_us", false) == true
                if (!prevPersistedLocked) {
                    savedMinRefreshRate = runSuCommand("settings get system min_refresh_rate")?.trim()
                    savedPeakRefreshRate = runSuCommand("settings get system peak_refresh_rate")?.trim()
                    sp?.edit()
                        ?.putString("saved_min_hz", savedMinRefreshRate ?: "")
                        ?.putString("saved_peak_hz", savedPeakRefreshRate ?: "")
                        ?.apply()
                } else {
                    savedMinRefreshRate = sp?.getString("saved_min_hz", null)?.takeIf { it.isNotEmpty() }
                    savedPeakRefreshRate = sp?.getString("saved_peak_hz", null)?.takeIf { it.isNotEmpty() }
                }
            }
            val res = runSuCommand(
                "settings put system peak_refresh_rate $hzIntStr && settings put system min_refresh_rate $hzIntStr && echo ok"
            )
            val ok = res != null && res.contains("ok")
            if (ok) {
                refreshRateLockedByUs = true
                appliedRefreshHz = safeHz
                sp?.edit()?.putBoolean("refresh_locked_by_us", true)?.apply()
            }
            Log.i(TAG, "Adaptive Refresh Lock ON ($hzIntStr Hz): ok=$ok (saved min=$savedMinRefreshRate, peak=$savedPeakRefreshRate)")
            ok
        } else {
            restoreRefreshRateIfLocked(context)
        }
    }

    suspend fun restoreRefreshRateIfLocked(context: android.content.Context? = null): Boolean = withContext(Dispatchers.IO) {
        val sp = context?.applicationContext?.getSharedPreferences("maia_turbo_state", android.content.Context.MODE_PRIVATE)
        val persistedLocked = sp?.getBoolean("refresh_locked_by_us", false) == true
        if (!refreshRateLockedByUs && !persistedLocked) return@withContext true
        if (isRootAvailable != true) return@withContext false
        if (savedMinRefreshRate == null && sp != null) {
            savedMinRefreshRate = sp.getString("saved_min_hz", null)?.takeIf { it.isNotEmpty() }
        }
        if (savedPeakRefreshRate == null && sp != null) {
            savedPeakRefreshRate = sp.getString("saved_peak_hz", null)?.takeIf { it.isNotEmpty() }
        }
        val restoreMin = savedMinRefreshRate?.takeIf { it.isNotBlank() && it != "null" }
        val restorePeak = savedPeakRefreshRate?.takeIf { it.isNotBlank() && it != "null" }
        val cmdParts = ArrayList<String>(3)
        if (restoreMin != null) {
            cmdParts.add("settings put system min_refresh_rate $restoreMin")
        } else {
            cmdParts.add("settings delete system min_refresh_rate")
        }
        if (restorePeak != null) {
            cmdParts.add("settings put system peak_refresh_rate $restorePeak")
        } else {
            cmdParts.add("settings delete system peak_refresh_rate")
        }
        cmdParts.add("echo ok")
        val res = runSuCommand(cmdParts.joinToString(" && "))
        refreshRateLockedByUs = false
        appliedRefreshHz = 0f
        sp?.edit()?.putBoolean("refresh_locked_by_us", false)?.apply()
        val ok = res != null && res.contains("ok")
        Log.i(TAG, "Adaptive Refresh Lock restored: ok=$ok")
        ok
    }

    /**
     * Root-boosts active Chromium/WebView renderer processes belonging to [appPackage]
     * (`oom_score_adj = -300`, `renice -6`) so chess site boards stay responsive without touching unrelated apps.
     */
    suspend fun applyWebViewRendererLock(
        enabled: Boolean,
        appPackage: String = "com.maiavision"
    ): Boolean = withContext(Dispatchers.IO) {
        if (!checkRootAvailable()) return@withContext false
        val selfPid = Process.myPid()
        val oomScore = if (enabled) -300 else 0
        val niceVal = if (enabled) -6 else 0
        val cmd = """
            for f in /proc/[0-9]*/cmdline; do
              c=${'$'}(tr '\0' ' ' < "${'$'}f" 2>/dev/null)
              case "${'$'}c" in
                *"$appPackage"*)
                  p=${'$'}{f#/proc/}; p=${'$'}{p%/cmdline}
                  if [ "${'$'}p" != "$selfPid" ]; then
                    renice -n $niceVal -p "${'$'}p" 2>/dev/null
                    echo "$oomScore" > "/proc/${'$'}p/oom_score_adj" 2>/dev/null
                  fi
                  ;;
              esac
            done
            echo ok
        """.trimIndent()
        val res = runSuCommand(cmd, timeoutMs = 2000L)
        val ok = res != null && res.contains("ok")
        isWebViewRendererLocked = enabled && ok
        Log.i(TAG, "WebView Renderer Root Lock ($enabled, oom=$oomScore, nice=$niceVal): ok=$ok")
        ok
    }

    internal fun shouldSkipPrewarm(
        lastTickMs: Long?,
        nowMs: Long,
        cooldownMs: Long = 60_000L
    ): Boolean = lastTickMs != null && (nowMs - lastTickMs) in 0L until cooldownMs

    /**
     * Streams up to [maxBytesToWarm] bytes sequentially with a single 1MB buffer so Linux page cache
     * holds the Maia-3 ONNX file blocks in RAM without heap spikes prior to OrtSession creation.
     */
    internal suspend fun prewarmModelFilePageCache(
        modelFile: File,
        maxBytesToWarm: Long = 128L * 1024L * 1024L,
        force: Boolean = false
    ): PrewarmStats = withContext(Dispatchers.IO) {
        if (!modelFile.exists() || modelFile.length() < 1024L) {
            return@withContext PrewarmStats(modelFile.name, 0L, 0L, skippedCooldown = false)
        }
        val path = modelFile.absolutePath
        val nowMs = System.currentTimeMillis()
        if (!force && shouldSkipPrewarm(lastPrewarmAtMs[path], nowMs)) {
            return@withContext PrewarmStats(modelFile.name, 0L, 0L, skippedCooldown = true)
        }
        val startMs = nowMs
        var totalRead = 0L
        val targetBytes = modelFile.length().coerceAtMost(maxBytesToWarm)
        val buf = ByteArray(1024 * 1024)
        try {
            FileInputStream(modelFile).use { fis ->
                while (totalRead < targetBytes) {
                    val toRead = (targetBytes - totalRead).coerceAtMost(buf.size.toLong()).toInt()
                    val n = fis.read(buf, 0, toRead)
                    if (n <= 0) break
                    totalRead += n
                }
            }
            lastPrewarmAtMs[path] = System.currentTimeMillis()
        } catch (e: Exception) {
            runCatching { Log.d(TAG, "ONNX prewarm skipped for ${modelFile.name}: ${e.message}") }
        }
        val dur = (System.currentTimeMillis() - startMs).coerceAtLeast(0L)
        runCatching { Log.i(TAG, "ONNX Page-Cache Prewarm (${modelFile.name}): ${totalRead / (1024L * 1024L)}MB in ${dur}ms") }
        PrewarmStats(modelFile.name, totalRead, dur, skippedCooldown = false)
    }

    suspend fun revertAllBoosts(context: android.content.Context? = null) = withContext(Dispatchers.IO) {
        if (isCpuBoostCurrentlyApplied && isRootAvailable == true) {
            revertCpuBoostInternal()
        }
        if (isWebViewRendererLocked && isRootAvailable == true) {
            applyWebViewRendererLock(false)
        }
        restoreRefreshRateIfLocked(context)
    }

    private fun runSuCommand(cmd: String, timeoutMs: Long = 2000L): String? {
        var proc: java.lang.Process? = null
        return try {
            proc = ProcessBuilder("su", "-c", cmd)
                .redirectErrorStream(true)
                .start()
            val outBuf = StringBuilder()
            val readerThread = Thread {
                runCatching {
                    proc.inputStream.bufferedReader().use { r ->
                        val ch = CharArray(1024)
                        var n = r.read(ch)
                        while (n >= 0 && outBuf.length < 32_768) {
                            outBuf.append(ch, 0, n)
                            n = r.read(ch)
                        }
                    }
                }
            }.apply { isDaemon = true; start() }
            val finished = proc.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
            if (!finished) {
                proc.destroyForcibly()
                readerThread.join(100L)
                return null
            }
            readerThread.join(200L)
            if (proc.exitValue() == 0) outBuf.toString() else null
        } catch (e: Exception) {
            Log.d(TAG, "su command skipped: ${e.message}")
            null
        } finally {
            try {
                proc?.destroy()
            } catch (_: Exception) {
            }
        }
    }
}
