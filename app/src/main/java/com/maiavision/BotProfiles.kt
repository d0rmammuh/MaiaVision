package com.maiavision

import android.content.SharedPreferences
import com.maiavision.data.BotEngineStyle
import com.maiavision.data.BotPlayMode
import org.json.JSONArray
import org.json.JSONObject

internal data class BotProfileSpec(
    val id: String,
    val title: String,
    val playMode: BotPlayMode = BotPlayMode.MY_SIDE,
    val engineStyle: BotEngineStyle = BotEngineStyle.MAIA_BALANCED,
    val moveDelayMs: Int = 300,
    val blunderGuard: Boolean = true,
    val humanVariation: Boolean = true,
    val bulletTurbo: Boolean = false,
    val humanEnhance: Boolean = true,
    val instantAnim: Boolean = false,
    val openingBook: Boolean = true,
    val openingVariety: Boolean = true,
    val humanTimeManagement: Boolean = true,
    val humanAccuracyGovernor: Boolean = true,
    val eloScaledBookDepth: Boolean = true,
    val humanTouchPhysics: Boolean = true,
    val isCustom: Boolean = false
)

internal object BotProfiles {
    val builtIns: List<BotProfileSpec> = listOf(
        BotProfileSpec(
            id = "bullet_human",
            title = "Bullet Human",
            engineStyle = BotEngineStyle.MAIA_HUMAN,
            moveDelayMs = 150,
            blunderGuard = true,
            humanVariation = true,
            bulletTurbo = false,
            humanEnhance = true,
            instantAnim = true,
            openingBook = true,
            humanTimeManagement = true
        ),
        BotProfileSpec(
            id = "bullet_turbo",
            title = "Bullet Turbo",
            engineStyle = BotEngineStyle.MAIA_BALANCED,
            moveDelayMs = 90,
            blunderGuard = true,
            humanVariation = true,
            bulletTurbo = true,
            humanEnhance = true,
            instantAnim = true,
            openingBook = true,
            humanTimeManagement = true
        ),
        BotProfileSpec(
            id = "blitz_safe",
            title = "Blitz Safe",
            engineStyle = BotEngineStyle.MAIA_BALANCED,
            moveDelayMs = 700,
            blunderGuard = true,
            humanVariation = false,
            bulletTurbo = false,
            humanEnhance = true,
            instantAnim = false,
            openingBook = true,
            humanTimeManagement = true
        ),
        BotProfileSpec(
            id = "maia_pure",
            title = "Maia Pure",
            engineStyle = BotEngineStyle.MAIA_HUMAN,
            moveDelayMs = 320,
            blunderGuard = false,
            humanVariation = true,
            bulletTurbo = false,
            humanEnhance = false,
            instantAnim = true,
            openingBook = true,
            humanTimeManagement = true,
            humanAccuracyGovernor = false,
            eloScaledBookDepth = false
        )
    )

    private const val CUSTOM_KEY = "custom_bot_profiles_json"

    fun loadCustom(sp: SharedPreferences): List<BotProfileSpec> {
        val raw = sp.getString(CUSTOM_KEY, null) ?: return emptyList()
        return decode(raw).take(8)
    }

    fun saveCustom(sp: SharedPreferences, profiles: List<BotProfileSpec>) {
        sp.edit().putString(CUSTOM_KEY, encode(profiles.take(8))).apply()
    }

    internal fun encode(profiles: List<BotProfileSpec>): String {
        val arr = JSONArray()
        profiles.filter { it.isCustom }.take(8).forEach { p ->
            arr.put(
                JSONObject()
                    .put("id", p.id)
                    .put("title", p.title.take(28))
                    .put("playMode", p.playMode.name)
                    .put("engineStyle", p.engineStyle.name)
                    .put("moveDelayMs", p.moveDelayMs.coerceIn(50, 5000))
                    .put("blunderGuard", p.blunderGuard)
                    .put("humanVariation", p.humanVariation)
                    .put("bulletTurbo", p.bulletTurbo)
                    .put("humanEnhance", p.humanEnhance)
                    .put("instantAnim", p.instantAnim)
                    .put("openingBook", p.openingBook)
                    .put("openingVariety", p.openingVariety)
                    .put("humanTimeManagement", p.humanTimeManagement)
                    .put("humanAccuracyGovernor", p.humanAccuracyGovernor)
                    .put("eloScaledBookDepth", p.eloScaledBookDepth)
                    .put("humanTouchPhysics", p.humanTouchPhysics)
            )
        }
        return arr.toString()
    }

    internal fun decode(raw: String): List<BotProfileSpec> = runCatching {
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until minOf(arr.length(), 8)) {
                val o = arr.optJSONObject(i) ?: continue
                val title = o.optString("title", "").trim().take(28)
                if (title.isEmpty()) continue
                add(
                    BotProfileSpec(
                        id = o.optString("id", "custom_$i").take(48),
                        title = title,
                        playMode = BotPlayMode.fromString(o.optString("playMode")),
                        engineStyle = BotEngineStyle.fromString(o.optString("engineStyle")),
                        moveDelayMs = o.optInt("moveDelayMs", 300).coerceIn(50, 5000),
                        blunderGuard = o.optBoolean("blunderGuard", true),
                        humanVariation = o.optBoolean("humanVariation", true),
                        bulletTurbo = o.optBoolean("bulletTurbo", false),
                        humanEnhance = o.optBoolean("humanEnhance", true),
                        instantAnim = o.optBoolean("instantAnim", false),
                        openingBook = o.optBoolean("openingBook", true),
                        openingVariety = o.optBoolean("openingVariety", true),
                        humanTimeManagement = o.optBoolean("humanTimeManagement", true),
                        humanAccuracyGovernor = o.optBoolean("humanAccuracyGovernor", true),
                        eloScaledBookDepth = o.optBoolean("eloScaledBookDepth", true),
                        humanTouchPhysics = o.optBoolean("humanTouchPhysics", true),
                        isCustom = true
                    )
                )
            }
        }
    }.getOrDefault(emptyList())
}
