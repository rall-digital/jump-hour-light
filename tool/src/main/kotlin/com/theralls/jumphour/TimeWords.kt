package com.theralls.jumphour

/**
 * The time written out in lowercase words for the curved dial arc:
 * "eleven forty-nine", "twelve o'clock", "oh-five".
 */
object TimeWords {
    private val ones = arrayOf(
        "zero", "one", "two", "three", "four", "five", "six", "seven",
        "eight", "nine", "ten", "eleven", "twelve", "thirteen", "fourteen",
        "fifteen", "sixteen", "seventeen", "eighteen", "nineteen",
    )
    private val tens = arrayOf("", "", "twenty", "thirty", "forty", "fifty")

    fun words(hour: Int, minute: Int, use24Hour: Boolean): String =
        "${hourWords(hour, use24Hour)} ${minuteWords(minute)}"

    fun hourWords(hour: Int, use24Hour: Boolean): String {
        val normalized = ((hour % 24) + 24) % 24
        if (!use24Hour) {
            val twelve = if (normalized % 12 == 0) 12 else normalized % 12
            return ones[twelve]
        }
        if (normalized < 20) return ones[normalized]
        val tensPart = tens[normalized / 10]
        val unit = normalized % 10
        return if (unit == 0) tensPart else "$tensPart-${ones[unit]}"
    }

    fun minuteWords(minute: Int): String {
        val normalized = ((minute % 60) + 60) % 60
        if (normalized == 0) return "o'clock"
        if (normalized < 10) return "oh-${ones[normalized]}"
        if (normalized < 20) return ones[normalized]
        val tensPart = tens[normalized / 10]
        val unit = normalized % 10
        return if (unit == 0) tensPart else "$tensPart-${ones[unit]}"
    }
}
