package com.footballiq.kids.ui.components

import com.footballiq.kids.domain.model.AnimElement

/**
 * Pure layout math for motion-diagram elements (audit fix P1).
 *
 * The animation JSON defines ZONE elements with relative `w`/`h`; the old model
 * dropped those fields, so zones collapsed to an invisible minimum. This object
 * computes the on-canvas rectangle with safe fallbacks:
 *  - size from relative w/h, else from the first path point, else a default;
 *  - a minimum visible size on every screen;
 *  - clamping so the zone never leaves the canvas.
 *
 * Kept free of Compose types so it is unit-testable on the JVM.
 */
object AnimLayout {

    data class RectF(val left: Float, val top: Float, val width: Float, val height: Float)

    /** Relative default when neither w/h nor a path point is defined. */
    const val DEFAULT_RELATIVE = 0.18f

    /** Minimum on-canvas size (fraction of the smaller canvas side) so a zone can never vanish. */
    const val MIN_VISIBLE_FRACTION = 0.08f

    private const val EDGE_MARGIN = 4f

    fun zoneRect(
        element: AnimElement,
        canvasWidth: Float,
        canvasHeight: Float,
    ): RectF {
        require(canvasWidth > 0f && canvasHeight > 0f) { "canvas must be larger than zero" }
        val x = element.x.coerceIn(0f, 1f)
        val y = element.y.coerceIn(0f, 1f)

        val relW = element.w.takeIf { it > 0f }
            ?: element.path.firstOrNull()?.getOrNull(0)?.let { first -> (first - x).let { if (it != 0f) it else DEFAULT_RELATIVE } }
            ?: DEFAULT_RELATIVE
        val relH = element.h.takeIf { it > 0f }
            ?: element.path.firstOrNull()?.getOrNull(1)?.let { first -> (first - y).let { if (it != 0f) it else DEFAULT_RELATIVE } }
            ?: DEFAULT_RELATIVE

        val minSize = MIN_VISIBLE_FRACTION * minOf(canvasWidth, canvasHeight)
        var width = (relW * canvasWidth).coerceAtLeast(minSize)
        var height = (relH * canvasHeight).coerceAtLeast(minSize)

        // Never exceed the canvas.
        width = width.coerceAtMost(canvasWidth - EDGE_MARGIN * 2)
        height = height.coerceAtMost(canvasHeight - EDGE_MARGIN * 2)

        val left = (x * canvasWidth).coerceIn(EDGE_MARGIN, (canvasWidth - width - EDGE_MARGIN).coerceAtLeast(EDGE_MARGIN))
        val top = (y * canvasHeight).coerceIn(EDGE_MARGIN, (canvasHeight - height - EDGE_MARGIN).coerceAtLeast(EDGE_MARGIN))
        return RectF(left, top, width, height)
    }
}
