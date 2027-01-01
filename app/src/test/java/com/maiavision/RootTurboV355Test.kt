package com.maiavision

import com.maiavision.engine.RootTurboManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RootTurboV355Test {

    @Test
    fun `selectCpuThermalTempC ignores Snapdragon virtual trip 95C zones and takes CPU median`() {
        val zones = listOf(
            "pm8550_tz" to 38000f,
            "skin-msm-therm" to 35000f,
            "virtual-trip-max" to 95000f,
            "step-limit-max" to 95000f,
            "cpu-0-0" to 42000f,
            "cpu-0-1" to 44000f,
            "tsens_tz_sensor4" to 46000f,
            "battery" to 340f
        )
        val temp = RootTurboManager.selectCpuThermalTempC(zones)
        assertEquals(44.0f, temp, 0.05f)
    }

    @Test
    fun `normalizeThermalRaw handles millidegree decidegree and celsius`() {
        assertEquals(42.5f, RootTurboManager.normalizeThermalRaw(42500f)!!, 0.01f)
        assertEquals(38.5f, RootTurboManager.normalizeThermalRaw(385f)!!, 0.01f)
        assertEquals(41.0f, RootTurboManager.normalizeThermalRaw(41f)!!, 0.01f)
        assertNull(RootTurboManager.normalizeThermalRaw(-1000f))
        assertNull(RootTurboManager.normalizeThermalRaw(0f))
        assertNull(RootTurboManager.normalizeThermalRaw(150000f))
    }

    @Test
    fun `dual thermal guard triggers at SoC 82C or Battery 45C`() {
        assertFalse(RootTurboManager.thermalGuardShouldThrottle(socTempC = 75.0f, batteryTempC = 38.0f))
        assertFalse(RootTurboManager.thermalGuardShouldThrottle(socTempC = 81.9f, batteryTempC = 44.9f))
        assertTrue(RootTurboManager.thermalGuardShouldThrottle(socTempC = 82.0f, batteryTempC = 35.0f))
        assertTrue(RootTurboManager.thermalGuardShouldThrottle(socTempC = 50.0f, batteryTempC = 45.0f))
        assertTrue(RootTurboManager.thermalGuardShouldThrottle(socTempC = -1f, batteryTempC = 46.2f))
    }

    @Test
    fun `engine active idle hold prevents per-move su fork jitter for 15 seconds`() {
        assertFalse(RootTurboManager.shouldRevertIdleEngineBoost(nowMs = 10_000L, lastActiveMs = 5_000L))
        assertFalse(RootTurboManager.shouldRevertIdleEngineBoost(nowMs = 19_999L, lastActiveMs = 5_000L))
        assertTrue(RootTurboManager.shouldRevertIdleEngineBoost(nowMs = 20_000L, lastActiveMs = 5_000L))
        assertTrue(RootTurboManager.shouldRevertIdleEngineBoost(nowMs = 25_000L, lastActiveMs = 0L))
    }
}
