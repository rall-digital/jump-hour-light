package com.theralls.jumphour

/**
 * Exact 1:1 port of jump hour's menu bar hero clock (`HeroLayout`, `HeroMetrics`, and
 * `MenuHeroClock.Tuning`): horizontally condensed rounded numerals with tight negative tracking,
 * subtle per-slot tilts and nudges, translucent overlap joins, and large staggered colon pearls
 * overlapping the seam on top of the digits.
 */
object DigitalClockLayout {
    data class PlacedDigit(
        val digit: Char,
        /** Left edge of the digit's ink in virtual design coordinates (before centring). */
        val x: Float,
        val width: Float,
        /** Global position index across the time string (0..3). */
        val index: Int,
        /** Calibrated slot index (0..3) controlling tilt and nudge. */
        val slot: Int,
        /** True for the first digit of the hour group or the minute group. */
        val isGroupStart: Boolean,
        /** Rotation in degrees around the glyph's ink centre. */
        val tiltDegrees: Float,
        val offsetX: Float,
        val offsetY: Float,
        /** Alternating tone by slot index (`index % 2 == 1`). */
        val isAlternateTone: Boolean,
    )

    data class OrbPlacement(
        val x: Float,
        val y: Float,
        val radius: Float,
    )

    data class Plan(
        val items: List<PlacedDigit>,
        val inkWidth: Float,
        val designWidth: Float,
        val designHeight: Float,
        val baseline: Float,
        /** Horizontal centring offset `(designWidth - inkWidth) / 2`. */
        val left: Float,
        /** Midpoint between last hour digit's right edge and first minute digit's left edge. */
        val orbX: Float,
        /** Final calibrated colon pearl positions in virtual 600 x 272 design coordinates. */
        val orbs: List<OrbPlacement>,
    )

    // Calibrated constants mirrored verbatim from MenuHeroClock.Tuning & HeroMetrics.
    const val DESIGN_WIDTH: Float = 600f
    const val DESIGN_HEIGHT: Float = 272f
    const val BASELINE: Float = 242f
    const val CAP_HEIGHT: Float = 216f

    const val OFFSET_X: Float = -1.1218f
    const val OFFSET_Y: Float = -0.5803f
    const val GLOBAL_SCALE: Float = 1.0023f
    const val FONT_SCALE: Float = 0.96f
    const val WIDTH_SCALE: Float = 0.9403f
    const val STROKE_WIDTH: Float = 1.4581f
    const val TRACKING: Float = -70.1f
    const val COLON_GAP: Float = 47.2f

    const val ORB_RADIUS: Float = 27.7227f
    const val ORB_CORE_ALPHA: Float = 0.92f
    const val ORB_MID_ALPHA: Float = 0.90f
    const val ORB_RIM_ALPHA: Float = 0.88f
    const val ORB_INNER_STOP: Float = 0.9483f
    const val HIGHLIGHT_DX: Float = -7f
    const val HIGHLIGHT_DY: Float = -7f
    const val HIGHLIGHT_ALPHA: Float = 0.0184f
    const val HIGHLIGHT_RADIUS_SCALE: Float = 0.7693f

    const val JOIN_BLUR_RADIUS: Float = 0.9475f
    const val JOIN_ALPHA_DARK: Float = 0.45f
    const val JOIN_ALPHA_LIGHT: Float = 0.24f

    private val orbBaseX = floatArrayOf(269f, 259f)
    private val orbBaseY = floatArrayOf(86f, 181f)
    private val orbOffsetX = floatArrayOf(-3.0926f, 12.5272f)
    private val orbOffsetY = floatArrayOf(-0.5279f, 4.9519f)

    private val positionTilts = floatArrayOf(-4.614f, 0.85f, 3.835f, 2f)
    private val positionOffsetX = floatArrayOf(1.854f, 2.371f, -2.967f, 0.072f)
    private val positionOffsetY = floatArrayOf(0.046f, -1.286f, 0.193f, 0.5f)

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

    /** Round-bottomed digits overshoot the baseline slightly, matching MenuHeroClock. */
    fun overshoot(digit: Char): Float = if (digit in "023689") 2f else 0f

    fun make(
        hour: String,
        minute: String,
        width: (Char) -> Float = { advance(it) * WIDTH_SCALE },
    ): Plan {
        val hourDigits = hour.filter { it.isDigit() }
        val minuteDigits = minute.filter { it.isDigit() }
        val groups = listOf(hourDigits, minuteDigits)
        val items = ArrayList<PlacedDigit>(hourDigits.length + minuteDigits.length)

        var x = 0f
        var index = 0
        for ((groupIndex, digits) in groups.withIndex()) {
            if (groupIndex == 1) x += COLON_GAP
            for ((posInGroup, digit) in digits.withIndex()) {
                val digitWidth = width(digit)
                val slot = index.coerceIn(0, positionTilts.lastIndex)
                items.add(
                    PlacedDigit(
                        digit = digit,
                        x = x,
                        width = digitWidth,
                        index = index,
                        slot = slot,
                        isGroupStart = posInGroup == 0,
                        tiltDegrees = positionTilts[slot],
                        offsetX = positionOffsetX[slot],
                        offsetY = positionOffsetY[slot],
                        isAlternateTone = index % 2 == 1,
                    ),
                )
                x += advance(digit) + TRACKING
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

        val left = (DESIGN_WIDTH - inkWidth) / 2f
        val orbs = List(2) { i ->
            val cx = left + orbX + (orbBaseX[i] - 269f) + OFFSET_X + orbOffsetX[i]
            val cy = orbBaseY[i] + OFFSET_Y + orbOffsetY[i]
            OrbPlacement(x = cx, y = cy, radius = ORB_RADIUS)
        }

        return Plan(
            items = items,
            inkWidth = inkWidth,
            designWidth = DESIGN_WIDTH,
            designHeight = DESIGN_HEIGHT,
            baseline = BASELINE,
            left = left,
            orbX = orbX,
            orbs = orbs,
        )
    }
}
