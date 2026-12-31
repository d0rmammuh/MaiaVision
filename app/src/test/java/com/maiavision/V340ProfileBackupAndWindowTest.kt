package com.maiavision

import com.maiavision.data.MaiaProfileBackupManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class V340ProfileBackupAndWindowTest {

    @Test
    fun reviewWindowSizeFromNameResolvesAllThreePresets() {
        assertEquals(ReviewWindowSize.COMPACT, ReviewWindowSize.fromName("COMPACT"))
        assertEquals(ReviewWindowSize.MEDIUM, ReviewWindowSize.fromName("medium"))
        assertEquals(ReviewWindowSize.FULL, ReviewWindowSize.fromName("FULL"))
        assertEquals(ReviewWindowSize.FULL, ReviewWindowSize.fromName(null))
        assertEquals(ReviewWindowSize.FULL, ReviewWindowSize.fromName("unknown"))
        assertEquals("S", ReviewWindowSize.COMPACT.shortLabel)
        assertEquals("M", ReviewWindowSize.MEDIUM.shortLabel)
        assertEquals("L", ReviewWindowSize.FULL.shortLabel)
    }

    @Test
    fun profileNameSanitizerCleansUnsafeCharacters() {
        assertEquals("Blitz_1500", MaiaProfileBackupManager.sanitizeProfileName("  Blitz_1500!!  "))
        assertEquals("Default", MaiaProfileBackupManager.sanitizeProfileName("   ///   "))
        assertEquals("My Study-1", MaiaProfileBackupManager.sanitizeProfileName("My Study-1"))
        assertTrue(MaiaProfileBackupManager.sanitizeProfileName("A".repeat(64)).length <= 32)
    }

    @Test
    fun sharedPrefsSerializerPreservesAllPrimitiveTypes() {
        val sample = mapOf(
            "flag" to true,
            "count" to 42,
            "ts" to 1700000000000L,
            "scale" to 0.85f,
            "label" to "Maia Vision",
            "tags" to setOf("italian", "sicilian")
        )
        val json = MaiaProfileBackupManager.serializeSharedPrefsMap(sample)
        assertEquals("B", json.getJSONObject("flag").getString("t"))
        assertEquals(true, json.getJSONObject("flag").getBoolean("v"))
        assertEquals("I", json.getJSONObject("count").getString("t"))
        assertEquals(42, json.getJSONObject("count").getInt("v"))
        assertEquals("L", json.getJSONObject("ts").getString("t"))
        assertEquals(1700000000000L, json.getJSONObject("ts").getLong("v"))
        assertEquals("F", json.getJSONObject("scale").getString("t"))
        assertEquals(0.85, json.getJSONObject("scale").getDouble("v"), 0.001)
        assertEquals("S", json.getJSONObject("label").getString("t"))
        assertEquals("Maia Vision", json.getJSONObject("label").getString("v"))
        assertEquals("SS", json.getJSONObject("tags").getString("t"))
        assertEquals(2, json.getJSONObject("tags").getJSONArray("v").length())
    }
}
