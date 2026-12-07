package com.theralls.jumphour

/**
 * Every dimension of the jump hour dial is expressed as a fraction of its side length `S`, so the
 * composition stays identical across screen densities and orientations.
 */
data class DialMetrics(
    val ringRadius: Float = 0.460f,
    val ringWidth: Float = 0.072f,
    val numeralFontSize: Float = 0.615f,
    val numeralFontSizeTwoDigit: Float = 0.620f,
    val handInnerRadius: Float = 0.240f,
    val handOuterRadius: Float = 0.445f,
    val handWidth: Float = 0.111f,
    val tileCornerRadiusFraction: Float = 0.210f,
    val tileInsetFraction: Float = 0f,
    val tileHandGapFraction: Float = 0.020f,
    val blockMarginFraction: Float = 0f,
    val beadOrbitFraction: Float? = null,
    val beadRadiusFraction: Float = 0.105f,
    val handClearanceScale: Float = 0.5f,
    val numeralHaloEm: Float = 0.170f,
    val filledDiscRadius: Float = 0.478f,
    val numeralHandGap: Float = 0.013f,
) {
    companion object {
        val Standard = DialMetrics()

        /**
         * Large full-screen dial tokens mirrored from jump hour's widget face: generous clearance
         * around the numeral and a clean outer-half hand reaching the square plate's trim.
         */
        val Dial = DialMetrics(
            ringRadius = 0.470f,
            ringWidth = 0.050f,
            numeralFontSize = 0.460f,
            numeralFontSizeTwoDigit = 0.420f,
            handInnerRadius = 0.231f,
            handOuterRadius = 0.462f,
            handWidth = 0.075f,
            tileInsetFraction = 0.030f,
            tileCornerRadiusFraction = 0.160f,
            tileHandGapFraction = 0.006f,
            blockMarginFraction = 0.030f,
            beadOrbitFraction = 0.375f,
            beadRadiusFraction = 0.075f,
            numeralHaloEm = 0f,
            numeralHandGap = 0f,
        )

        /** Compact circular dial tokens. */
        val Accessory = Dial.copy(
            numeralFontSize = 0.380f,
            numeralFontSizeTwoDigit = 0.340f,
        )
    }
}

/** How the minute indicator is drawn. */
enum class DialHand(
    val storageKey: String,
    val displayLabel: String,
    val baseWidthScale: Float,
    val tipWidthScale: Float,
    val handWidthFraction: Float,
) {
    TAPER(
        storageKey = "tapered",
        displayLabel = "Tapered",
        baseWidthScale = 1.267f,
        tipWidthScale = 0.293f,
        handWidthFraction = 0.095f,
    ),
    SOFT_TAPER(
        storageKey = "soft_taper",
        displayLabel = "Soft",
        baseWidthScale = 1.133f,
        tipWidthScale = 0.560f,
        handWidthFraction = 0.085f,
    ),
    BAR(
        storageKey = "bar",
        displayLabel = "Bar",
        baseWidthScale = 1.0f,
        tipWidthScale = 1.0f,
        handWidthFraction = 0.075f,
    ),
    DOT(
        storageKey = "dot",
        displayLabel = "Dot",
        baseWidthScale = 0f,
        tipWidthScale = 0f,
        handWidthFraction = 0.050f,
    ),
    DASH(
        storageKey = "dash",
        displayLabel = "Dash",
        baseWidthScale = 0f,
        tipWidthScale = 0f,
        handWidthFraction = 0.050f,
    );

    val isBead: Boolean
        get() = this == DOT || this == DASH

    /**
     * Minutes-in-words dials strictly use Dot or Dash; classic dials without words allow all five
     * minute hand styles.
     */
    fun effectiveForWords(showMinutesInWords: Boolean): DialHand =
        if (!showMinutesInWords || isBead) this else DOT

    fun next(showMinutesInWords: Boolean = false): DialHand {
        if (showMinutesInWords) {
            return if (this == DOT) DASH else DOT
        }
        val values = entries
        return values[(ordinal + 1) % values.size]
    }

    companion object {
        fun fromStorageKey(key: String?, default: DialHand = DOT): DialHand =
            entries.firstOrNull { it.storageKey == key } ?: default
    }
}

/** What bounds the dial face. */
enum class DialFrame {
    NONE,
    CIRCLE,
    DISC,
}

/** The three switchable jump hour faces on Light Phone III. */
enum class DialFaceMode(
    val storageKey: String,
    val displayLabel: String,
) {
    DIAL(storageKey = "dial", displayLabel = "Dial"),
    DATE(storageKey = "date", displayLabel = "Calendar Date"),
    DIGITAL(storageKey = "digital", displayLabel = "Digital");

    fun next(): DialFaceMode {
        val values = entries
        return values[(ordinal + 1) % values.size]
    }

    fun previous(): DialFaceMode {
        val values = entries
        return values[(ordinal - 1 + values.size) % values.size]
    }

    companion object {
        fun fromStorageKey(key: String?): DialFaceMode =
            entries.firstOrNull { it.storageKey == key } ?: DIAL
    }
}

/** Weight for the rounded hero numerals: ExtraBold classic or airy Light. */
enum class NumeralWeight(
    val storageKey: String,
    val displayLabel: String,
) {
    BOLD(storageKey = "bold", displayLabel = "Bold"),
    LIGHT(storageKey = "light", displayLabel = "Light");

    fun toggle(): NumeralWeight = if (this == BOLD) LIGHT else BOLD

    companion object {
        fun fromStorageKey(key: String?): NumeralWeight =
            entries.firstOrNull { it.storageKey == key } ?: BOLD
    }
}
