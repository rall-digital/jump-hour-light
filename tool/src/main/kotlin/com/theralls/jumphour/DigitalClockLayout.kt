package com.theralls.jumphour

/**
 * Pure layout for the jump hour hero digital clock face (inspired by HeroLayout & HeroMetrics):
 * tight overlapping numerals within each hour/minute pair, subtle per-slot tilts, and two
 * monochrome colon orbs centered cleanly in the gap between hours and minutes.
 */
object DigitalClockLayout {
    data class PlacedDigit(
        val digit: Char,
        /** Left edge of the digit's ink in virtual design coordinates. */
        val x: Float,
        val width: Float,
        val index: Int,
        val slot: Int,
        val isGroupStart: Boolean,
        /** Subtle playful tilt in degrees, matching jump hour's MenuHeroClock. */
        val tiltDegrees: Float,
        val offsetX: Float,
        val offsetY: Float,
        /** Secondary monochrome tone on alternating digits for clear overlap separation. */
        val isAlternateTone: Boolean,
    )

    data class Plan(
        val items: List<PlacedDigit>,
        val inkWidth: Float,
        val designHeight: Float,
        val baseline: Float,
        val orbX: Float,
        val orbYs: List<Float>,
        val orbRadius: Float,
    )

    const val DESIGN_HEIGHT: Float = 272f
    const val CAP_HEIGHT: Float = 216f
    const val BASELINE: Float = 242f
    /** Tight negative tracking applied only between adjacent digits within the same pair. */
    const val PAIR_TRACKING: Float = -24f
    /** Visual gap between the hour group's right edge and the minute group's left edge. */
    const val COLON_GAP: Float = 94f
    const val ORB_RADIUS: Float = 24f

    private val orbYPositions = listOf(88f, 184f)
    private val slotTilts = floatArrayOf(-4.2f, 0.85f, 3.6f, 1.9f)
    private val slotOffsetX = floatArrayOf(1.8f, 2.2f, -2.6f, 0.1f)
    private val slotOffsetY = floatArrayOf(0.0f, -1.2f, 0.2f, 0.5f)

    private val referenceAdvances = mapOf(
        '0' to 208.9f,
        '1' to 153.1f,
        '2' to 190.9f,
        '3' to 198.1f,
        '4' to 202.4f,
        '5' to 199.2f,
        '6' to 204.5f,
        '7' to 181.2f,
        '8' to 208.9f,
        '9' to 204.5f,
    )

    fun advance(digit: Char): Float = referenceAdvances[digit] ?: 200f

    fun overshoot(digit: Char): Float = if (digit in "023689") 2f else 0f

    fun make(
        hour: String,
        minute: String,
        width: (Char) -> Float = ::advance,
    ): Plan {
        val hourDigits = hour.filter { it.isDigit() }
        val minuteDigits = minute.filter { it.isDigit() }
        val groups = listOf(hourDigits, minuteDigits)
        val items = ArrayList<PlacedDigit>(hourDigits.length + minuteDigits.length)

        var cursor = 0f
        var index = 0
        for ((groupIndex, digits) in groups.withIndex()) {
            if (groupIndex == 1 && items.isNotEmpty()) {
                cursor += COLON_GAP
            }
            val slotBase = if (groupIndex == 0) 0 else 2
            for ((posInGroup, digit) in digits.withIndex()) {
                val w = width(digit)
                val slot = (slotBase + posInGroup).coerceAtMost(slotTilts.lastIndex)
                items.add(
                    PlacedDigit(
                        digit = digit,
                        x = cursor,
                        width = w,
                        index = index,
                        slot = slot,
                        isGroupStart = posInGroup == 0,
                        tiltDegrees = slotTilts[slot],
                        offsetX = slotOffsetX[slot],
                        offsetY = slotOffsetY[slot],
                        isAlternateTone = posInGroup % 2 == 1,
                    ),
                )
                val isLastInGroup = posInGroup == digits.lastIndex
                cursor += if (isLastInGroup) w else (w + PAIR_TRACKING)
                index += 1
            }
        }

        val inkWidth = items.lastOrNull()?.let { it.x + it.width } ?: 0f
        val lastHour = items.firstOrNull { it.index == hourDigits.length - 1 }
        val firstMinute = items.firstOrNull { it.index == hourDigits.length }
        val orbX = if (lastHour != null && firstMinute != null) {
            (lastHour.x + lastHour.width + firstMinute.x) / 2f
        } else {
            inkWidth / 2f
        }

        return Plan(
            items = items,
            inkWidth = inkWidth,
            designHeight = DESIGN_HEIGHT,
            baseline = BASELINE,
            orbX = orbX,
            orbYs = orbYPositions,
            orbRadius = ORB_RADIUS,
        )
    }
}
