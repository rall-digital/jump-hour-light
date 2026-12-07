package com.theralls.jumphour

/**
 * Places a string along a circular arc, glyph by glyph. The string's centre lands on
 * [centerAngle], and each glyph turns tangent to the circle it rides.
 */
object ArcTextLayout {
    data class Placed(
        /** Mid-angle of each drawn glyph, in radians, measured clockwise from twelve o'clock. */
        val angles: List<Float>,
        /** How many source characters fit before truncation (rest dropped for an ellipsis). */
        val characters: Int,
        val truncated: Boolean,
        val span: Float,
    )

    /**
     * @param widths Each character's typographic advance width at the current font size.
     * @param radius The arc's centreline radius (must be > 0).
     * @param centerAngle The angle the string's centre should sit on, clockwise from 12 o'clock.
     * @param maxSpan The widest arc the string may use, in radians.
     * @param ellipsisWidth The advance width of "…", used when the string has to be truncated.
     */
    fun place(
        widths: List<Float>,
        radius: Float,
        centerAngle: Float,
        maxSpan: Float,
        ellipsisWidth: Float,
    ): Placed {
        require(radius > 0f) { "ArcTextLayout radius must be positive; got $radius" }
        if (widths.isEmpty()) {
            return Placed(angles = emptyList(), characters = 0, truncated = false, span = 0f)
        }

        val steps = FloatArray(widths.size)
        var span = 0f
        for (i in widths.indices) {
            val step = widths[i] / radius
            steps[i] = step
            span += step
        }

        if (span <= maxSpan) {
            var cursor = centerAngle - span / 2f
            val mids = ArrayList<Float>(steps.size)
            for (step in steps) {
                mids.add(cursor + step / 2f)
                cursor += step
            }
            return Placed(
                angles = mids,
                characters = widths.size,
                truncated = false,
                span = span,
            )
        }

        // Too wide: keep the longest prefix that fits together with an ellipsis.
        val ellipsisStep = ellipsisWidth / radius
        val budget = maxSpan - ellipsisStep
        var used = 0
        var usedSpan = 0f
        for (step in steps) {
            if (usedSpan + step > budget) break
            usedSpan += step
            used += 1
        }

        val spanTotal = usedSpan + ellipsisStep
        var cursor = centerAngle - spanTotal / 2f
        val mids = ArrayList<Float>(used + 1)
        for (i in 0 until used) {
            val step = steps[i]
            mids.add(cursor + step / 2f)
            cursor += step
        }
        mids.add(cursor + ellipsisStep / 2f)

        return Placed(
            angles = mids,
            characters = used,
            truncated = true,
            span = spanTotal,
        )
    }
}
