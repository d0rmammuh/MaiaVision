package com.maiavision

import com.maiavision.chess.ChessBoard
import com.maiavision.data.OverlayPreferences
import com.maiavision.engine.EngineCoordinator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UnifiedStudioV245Test {

    @Test
    fun openingBookModes_controlMaxPliesAccurately() {
        val off = HumanRealismEngine.calibrateAccuracyGovernor(
            targetElo = 1500,
            liveAccuracyPct = 80,
            ownReviewedMoves = 1,
            complexityScore = 30,
            plyCount = 2,
            ownClockMs = 60_000L,
            enabled = true,
            openingBookMode = "OFF"
        )
        val short = HumanRealismEngine.calibrateAccuracyGovernor(
            targetElo = 2100,
            liveAccuracyPct = 90,
            ownReviewedMoves = 1,
            complexityScore = 30,
            plyCount = 2,
            ownClockMs = 60_000L,
            enabled = true,
            openingBookMode = "SHORT"
        )
        val scaled = HumanRealismEngine.calibrateAccuracyGovernor(
            targetElo = 1300,
            liveAccuracyPct = 78,
            ownReviewedMoves = 1,
            complexityScore = 30,
            plyCount = 2,
            ownClockMs = 60_000L,
            enabled = true,
            openingBookMode = "ELO_SCALED"
        )
        val standard = HumanRealismEngine.calibrateAccuracyGovernor(
            targetElo = 1300,
            liveAccuracyPct = 78,
            ownReviewedMoves = 1,
            complexityScore = 30,
            plyCount = 2,
            ownClockMs = 60_000L,
            enabled = true,
            openingBookMode = "STANDARD"
        )

        assertEquals(0, off.openingBookMaxPlies)
        assertEquals(4, short.openingBookMaxPlies)
        assertEquals(7, scaled.openingBookMaxPlies)
        assertEquals(12, standard.openingBookMaxPlies)
        assertTrue("Early moves should show Early Active instead of passive Calibrating", scaled.statusLabel.startsWith("Early Active"))
    }

    @Test
    fun engineCacheKey_adaptsToRealismAccuracyBiasAndDualEloConsensus() {
        val fen = ChessBoard.startingPosition().toFen()
        val base = OverlayPreferences(
            maiaElo1 = 1500,
            maiaElo2 = 2100,
            dualEloConsensusEnabled = false,
            humanAccuracyBiasPct = 0,
            humanRealismIntensityPct = 100
        )
        val diffElo2WhileOff = base.copy(maiaElo2 = 2400, dualEloConsensusEnabled = false)
        val dualOn = base.copy(dualEloConsensusEnabled = true)
        val shiftedBias = base.copy(humanAccuracyBiasPct = -5)
        val shiftedRealism = base.copy(humanRealismIntensityPct = 135)

        val kBase = EngineCoordinator.computePositionCacheKey(fen, "balanced", false, base, 1500, false, emptyList())
        val kDiffElo2Off = EngineCoordinator.computePositionCacheKey(fen, "balanced", false, diffElo2WhileOff, 1500, false, emptyList())
        val kDualOn = EngineCoordinator.computePositionCacheKey(fen, "balanced", false, dualOn, 1500, false, emptyList())
        val kBias = EngineCoordinator.computePositionCacheKey(fen, "balanced", false, shiftedBias, 1500, false, emptyList())
        val kRealism = EngineCoordinator.computePositionCacheKey(fen, "balanced", false, shiftedRealism, 1500, false, emptyList())

        assertEquals("Secondary ELO should not split cache when Dual-ELO Consensus is OFF", kBase, kDiffElo2Off)
        assertNotEquals("Dual-ELO Consensus toggle must invalidate engine cache", kBase, kDualOn)
        assertNotEquals("Accuracy Offset change must invalidate engine cache", kBase, kBias)
        assertNotEquals("Realism Intensity change must invalidate engine cache", kBase, kRealism)
    }

    @Test
    fun typographyUsesIbmPlexSansAndHindiBengaliFallback() {
        val enPhone = createMvTypography(isBn = false, isTablet = false)
        val bnTablet = createMvTypography(isBn = true, isTablet = true)
        assertEquals(IbmPlexSansFontFamily, enPhone.uiFont)
        assertEquals(ManropeFontFamily, enPhone.headlineFont)
        assertEquals(HindSiliguriFontFamily, bnTablet.uiFont)
        assertEquals(HindSiliguriFontFamily, enPhone.forText(enPhone.body, "বাংলা টেক্সট").fontFamily)
        assertEquals(IbmPlexSansFontFamily, enPhone.forText(enPhone.body, "English UI").fontFamily)
    }
}
