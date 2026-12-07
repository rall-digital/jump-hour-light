package com.theralls.jumphour

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Measured numeral box used by [DialComposer]. */
data class NumeralBounds(
    val width: Float,
    val capHeight: Float,
)

/** Axis-aligned rectangle in pure Kotlin coordinates (no Android graphics dependency). */
data class DialRect(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
)

typealias NumeralMeasure = (text: String, size: Float, twoDigit: Boolean) -> NumeralBounds

/** Inputs describing a single jump hour dial composition. */
data class DialFace(
    val side: Float,
    val hourText: String,
    val minuteFraction: Float,
    val frame: DialFrame,
    val hand: DialHand,
    val showsRing: Boolean = false,
    val tokens: DialMetrics = DialMetrics.Dial,
    val beadRadiusFraction: Float = 0.075f,
    val measure: NumeralMeasure,
)

/** Single source of truth for how far the dial face reaches along any ray angle. */
data class FrameReach(
    val side: Float,
    val frame: DialFrame,
    val showsRing: Boolean,
    val tokens: DialMetrics,
) {
    val ringRadius: Float get() = tokens.ringRadius * side
    val ringWidth: Float get() = tokens.ringWidth * side
    val discRadius: Float get() = tokens.filledDiscRadius * side
    val gap: Float get() = side * tokens.tileHandGapFraction

    fun tileEdge(theta: Float): Float {
        val inset = side * tokens.tileInsetFraction
        val half = side / 2f - inset
        val radius = max(0f, side * tokens.tileCornerRadiusFraction - inset)
        return roundedRectEdge(
            dirX = abs(sin(theta)),
            dirY = abs(cos(theta)),
            halfWidth = half,
            halfHeight = half,
            radius = radius,
        )
    }

    /** Radius where beads, dashes, and curved arc text ride. */
    val ringSlot: Float
        get() = when (frame) {
            DialFrame.CIRCLE -> ringRadius
            DialFrame.NONE, DialFrame.DISC -> side * 0.40f
        }

    fun inner(theta: Float): Float = when (frame) {
        DialFrame.NONE -> 0f
        DialFrame.CIRCLE -> if (showsRing) {
            ringRadius - ringWidth / 2f
        } else {
            side / 2f - side * tokens.tileInsetFraction
        }
        DialFrame.DISC -> if (showsRing) discRadius - ringWidth / 2f else discRadius
    }

    fun outer(theta: Float): Float = when (frame) {
        DialFrame.NONE -> tileEdge(theta)
        DialFrame.CIRCLE -> if (showsRing) ringRadius + ringWidth / 2f else side / 2f
        DialFrame.DISC -> discRadius
    }

    companion object {
        /**
         * Exact distance along a ray from the centre of a rounded rectangle to its boundary.
         * Intersects the corner circle only when the ray enters the corner quadrant.
         */
        fun roundedRectEdge(
            dirX: Float,
            dirY: Float,
            halfWidth: Float,
            halfHeight: Float,
            radius: Float,
        ): Float {
            val ax = abs(dirX)
            val ay = abs(dirY)
            val tx = if (ax > 0.0001f) halfWidth / ax else Float.MAX_VALUE
            val ty = if (ay > 0.0001f) halfHeight / ay else Float.MAX_VALUE
            val edge = min(tx, ty)
            val r = min(max(0f, radius), min(halfWidth, halfHeight))
            if (r <= 0f) return edge

            val cx = halfWidth - r
            val cy = halfHeight - r
            val hitX = edge * ax
            val hitY = edge * ay
            if (hitX <= cx || hitY <= cy) return edge

            val b = ax * cx + ay * cy
            val c = cx * cx + cy * cy - r * r
            val disc = b * b - c
            if (disc < 0f) return edge
            return b + sqrt(disc)
        }
    }
}

enum class HandStrategy {
    /** Hand starts outside the numeral's cleared block so nothing can slice its base. */
    STAND_OFF,
    /** Hand starts under the numeral and emerges past its knockout to the frame's rim. */
    EMERGE,
}

enum class HandFit {
    FITS,
    DEGENERATE,
}

data class HandPlan(
    val style: DialHand,
    val strategy: HandStrategy,
    val base: Float,
    val tip: Float,
    val width: Float,
    val tipWidth: Float,
    val fit: HandFit,
) {
    val band: Float get() = tip - base
}

data class BeadPlan(
    val style: DialHand,
    val orbit: Float,
    val radius: Float,
    val dashLength: Float,
)

data class DialPlan(
    val side: Float,
    val frame: DialFrame,
    val hourText: String,
    val minuteFraction: Float,
    val twoDigitHour: Boolean,
    val numeralSize: Float,
    val numeralWidth: Float,
    val numeralCapHeight: Float,
    val numeralRect: DialRect,
    val halo: Float,
    val minHandBand: Float,
    val reach: FrameReach,
    val hand: HandPlan?,
    val bead: BeadPlan?,
) {
    fun handReach(): Float {
        val h = hand ?: return bead?.let { it.orbit + it.radius } ?: 0f
        return when (h.style) {
            DialHand.DOT, DialHand.DASH -> bead?.let { it.orbit + it.radius } ?: 0f
            else -> h.tip + h.width / 2f
        }
    }
}

/**
 * Single place where the classic jump hour dial face is composed. Backends supply a [DialFace]
 * and only paint the returned [DialPlan].
 */
object DialComposer {
    const val MIN_HAND_BAND_FRACTION: Float = 0.09f

    fun plan(face: DialFace): DialPlan {
        val twoDigit = face.hourText.length > 1
        val size = (if (twoDigit) face.tokens.numeralFontSizeTwoDigit else face.tokens.numeralFontSize) * face.side
        val reach = FrameReach(
            side = face.side,
            frame = face.frame,
            showsRing = face.showsRing,
            tokens = face.tokens,
        )
        val minBand = face.side * MIN_HAND_BAND_FRACTION
        val strategy = if (face.frame == DialFrame.NONE) HandStrategy.STAND_OFF else HandStrategy.EMERGE
        val gapToNumeral = face.tokens.numeralHandGap * face.side

        val measured = face.measure(face.hourText, size, twoDigit)
        val numeralRect = DialRect(
            left = (face.side - measured.width) / 2f,
            top = (face.side - measured.capHeight) / 2f,
            width = measured.width,
            height = measured.capHeight,
        )
        val halo = face.tokens.numeralHaloEm * size
        val hand = handPlan(
            face = face,
            measured = measured,
            halo = halo,
            reach = reach,
            minBand = minBand,
            gapToNumeral = gapToNumeral,
            strategy = strategy,
        )
        val bead = beadPlan(face = face, reach = reach)

        return DialPlan(
            side = face.side,
            frame = face.frame,
            hourText = face.hourText,
            minuteFraction = face.minuteFraction,
            twoDigitHour = twoDigit,
            numeralSize = size,
            numeralWidth = measured.width,
            numeralCapHeight = measured.capHeight,
            numeralRect = numeralRect,
            halo = halo,
            minHandBand = minBand,
            reach = reach,
            hand = hand,
            bead = bead,
        )
    }

    private fun handPlan(
        face: DialFace,
        measured: NumeralBounds,
        halo: Float,
        reach: FrameReach,
        minBand: Float,
        gapToNumeral: Float,
        strategy: HandStrategy,
    ): HandPlan? {
        if (face.hand.isBead) return null

        val theta = face.minuteFraction * (2.0 * PI).toFloat()
        val dirX = abs(sin(theta))
        val dirY = abs(cos(theta))
        val unit = face.tokens.handWidth * face.side
        val width = face.hand.baseWidthScale * unit
        val tipWidth = face.hand.tipWidthScale * unit
        val cap = width / 2f

        val base = when (strategy) {
            HandStrategy.STAND_OFF -> {
                val block = FrameReach.roundedRectEdge(
                    dirX = dirX,
                    dirY = dirY,
                    halfWidth = measured.width / 2f,
                    halfHeight = measured.capHeight / 2f,
                    radius = 0f,
                )
                val blockMargin = face.side * face.tokens.blockMarginFraction
                val clearance = (max(halo / 2f, blockMargin) + gapToNumeral) * face.tokens.handClearanceScale
                block + clearance + cap
            }
            HandStrategy.EMERGE -> face.tokens.handInnerRadius * face.side
        }

        val inner = reach.inner(theta)
        val rawTip = if (face.frame == DialFrame.DISC) {
            face.side * face.tokens.filledDiscRadius + cap
        } else if (inner > 0f) {
            inner - cap
        } else {
            reach.outer(theta) - reach.gap - cap
        }
        val tip = max(rawTip, base)

        val fit = when (strategy) {
            HandStrategy.STAND_OFF -> if (tip - base >= minBand) HandFit.FITS else HandFit.DEGENERATE
            HandStrategy.EMERGE -> HandFit.FITS
        }

        return HandPlan(
            style = face.hand,
            strategy = strategy,
            base = base,
            tip = tip,
            width = width,
            tipWidth = tipWidth,
            fit = fit,
        )
    }

    private fun beadPlan(face: DialFace, reach: FrameReach): BeadPlan? {
        if (!face.hand.isBead) return null
        val theta = face.minuteFraction * (2.0 * PI).toFloat()
        val rim = reach.outer(theta)

        fun orbit(radius: Float): Float {
            val pinned = face.tokens.beadOrbitFraction
            if (pinned != null) return face.side * pinned
            return max(0f, rim - radius - reach.gap)
        }

        return when (face.hand) {
            DialHand.DOT -> {
                val radius = face.beadRadiusFraction * face.side
                BeadPlan(
                    style = DialHand.DOT,
                    orbit = orbit(radius),
                    radius = radius,
                    dashLength = 0f,
                )
            }
            DialHand.DASH -> {
                val length = face.side * 0.135f
                val thickness = face.side * 0.075f
                val radius = thickness / 2f
                BeadPlan(
                    style = DialHand.DASH,
                    orbit = orbit(radius),
                    radius = radius,
                    dashLength = length,
                )
            }
            else -> null
        }
    }
}
