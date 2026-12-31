package com.maiavision

/** Pure geometry helper for keeping at least half of the floating dock reachable. */
internal object DockGeometry {
    fun clampOffset(
        dx: Float,
        dy: Float,
        containerWidthPx: Int,
        containerHeightPx: Int,
        dockWidthPx: Int,
        dockHeightPx: Int
    ): Pair<Float, Float> {
        if (containerWidthPx <= 0 || containerHeightPx <= 0 || dockWidthPx <= 0 || dockHeightPx <= 0) {
            return dx to dy
        }
        val minVisibleX = dockWidthPx * 0.5f
        val minVisibleY = minOf(dockHeightPx * 0.5f, containerHeightPx * 0.35f)
        val rawMinX = minVisibleX - containerWidthPx
        val rawMaxX = dockWidthPx - minVisibleX
        val rawMinY = minVisibleY - containerHeightPx
        val rawMaxY = dockHeightPx - minVisibleY
        val minX = minOf(rawMinX, rawMaxX)
        val maxX = maxOf(rawMinX, rawMaxX)
        val minY = minOf(rawMinY, rawMaxY)
        val maxY = maxOf(rawMinY, rawMaxY)
        return dx.coerceIn(minX, maxX) to dy.coerceIn(minY, maxY)
    }

    /**
     * Clamps the bottom-right-aligned floating panel strictly within the container viewport
     * without auto-jumping away from DOM clocks, so the user can place the panel anywhere.
     */
    fun clampFreeScreenOffset(
        dx: Float,
        dy: Float,
        containerW: Int,
        containerH: Int,
        dockW: Int,
        dockH: Int,
        edgeMarginPx: Float = 0f
    ): Pair<Float, Float> {
        if (containerW <= 0 || containerH <= 0 || dockW <= 0 || dockH <= 0) {
            return dx to dy
        }
        val minX = -(containerW - dockW - edgeMarginPx * 2f).coerceAtLeast(0f)
        val minY = -(containerH - dockH - edgeMarginPx * 2f).coerceAtLeast(0f)
        return dx.coerceIn(minX, 0f) to dy.coerceIn(minY, 0f)
    }

    /**
     * Strictly clamps the bottom-right-aligned floating panel within screen margins
     * (never allowing any edge off-screen) and nudges vertically away from DOM clocks.
     */
    fun clampStrictScreenAndClockOffset(
        dx: Float,
        dy: Float,
        containerW: Int,
        containerH: Int,
        dockW: Int,
        dockH: Int,
        ownClockRect: UiRectPx,
        oppClockRect: UiRectPx,
        edgeMarginPx: Float = 16f
    ): Pair<Float, Float> {
        if (containerW <= 0 || containerH <= 0 || dockW <= 0 || dockH <= 0) {
            return dx to dy
        }
        val minX = -(containerW - dockW - edgeMarginPx * 2f).coerceAtLeast(0f)
        val minY = -(containerH - dockH - edgeMarginPx * 2f).coerceAtLeast(0f)
        val cx = dx.coerceIn(minX, 0f)
        var cy = dy.coerceIn(minY, 0f)

        val clocks = listOf(ownClockRect, oppClockRect).filter { it.isValid }
        if (clocks.isEmpty()) return cx to cy

        val baseLeft = (containerW - edgeMarginPx - dockW).coerceAtLeast(edgeMarginPx)
        val baseTop = (containerH - edgeMarginPx - dockH).coerceAtLeast(edgeMarginPx)

        repeat(2) {
            val dockL = baseLeft + cx
            val dockT = baseTop + cy
            val dockR = dockL + dockW
            val dockB = dockT + dockH
            val hit = clocks.firstOrNull { clk ->
                BookBarGeometry.rectsOverlap(
                    dockL, dockT, dockR, dockB,
                    clk.left.toFloat(), clk.top.toFloat(), clk.right.toFloat(), clk.bottom.toFloat(),
                    padPx = 6f
                )
            } ?: return cx to cy

            val pushAboveDy = (hit.top - 8f - dockH) - baseTop
            val pushBelowDy = (hit.bottom + 8f) - baseTop
            cy = when {
                pushAboveDy in minY..0f -> pushAboveDy
                pushBelowDy in minY..0f -> pushBelowDy
                else -> cy
            }
        }
        return cx to cy.coerceIn(minY, 0f)
    }
}
