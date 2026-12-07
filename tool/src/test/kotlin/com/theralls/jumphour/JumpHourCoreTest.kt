package com.theralls.jumphour

import java.time.DayOfWeek
import java.time.Month
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class JumpHourCoreTest {

    private val stubMeasure: NumeralMeasure = { text, size, _ ->
        val perDigit = if (text.length > 1) 0.56f else 0.62f
        NumeralBounds(
            width = size * perDigit * text.length,
            capHeight = size * 0.72f,
        )
    }

    @Test
    fun hourTextHandles12And24HourBoundaries() {
        assertEquals("12", DialMath.hourText(0, use24Hour = false))
        assertEquals("1", DialMath.hourText(1, use24Hour = false))
        assertEquals("12", DialMath.hourText(12, use24Hour = false))
        assertEquals("1", DialMath.hourText(13, use24Hour = false))
        assertEquals("11", DialMath.hourText(23, use24Hour = false))

        assertEquals("00", DialMath.hourText(0, use24Hour = true))
        assertEquals("09", DialMath.hourText(9, use24Hour = true))
        assertEquals("13", DialMath.hourText(13, use24Hour = true))
        assertEquals("23", DialMath.hourText(23, use24Hour = true))
    }

    @Test
    fun minuteFractionAndMillisToNextMinuteAreExact() {
        assertEquals(0f, DialMath.minuteFraction(0))
        assertEquals(0.25f, DialMath.minuteFraction(15))
        assertEquals(0.5f, DialMath.minuteFraction(30))
        assertEquals(0.75f, DialMath.minuteFraction(45))
        assertEquals("07", DialMath.minuteText(7))
        assertEquals("00", DialMath.minuteText(60))

        assertEquals(60_000L, DialMath.millisToNextMinute(1_200_000L))
        assertEquals(1_000L, DialMath.millisToNextMinute(1_259_000L))
        assertEquals(1L, DialMath.millisToNextMinute(1_259_999L))
    }

    @Test
    fun dateWordsAreLowercase() {
        assertEquals("7", DialMath.dayNumberText(7))
        assertEquals("wednesday", DialMath.weekdayWord(DayOfWeek.WEDNESDAY, Locale.US))
        assertEquals("december", DialMath.monthWord(Month.DECEMBER, Locale.US))
    }

    @Test
    fun timeWordsCoverAllSpecialCases() {
        assertEquals("o'clock", TimeWords.minuteWords(0))
        assertEquals("oh-one", TimeWords.minuteWords(1))
        assertEquals("oh-nine", TimeWords.minuteWords(9))
        assertEquals("ten", TimeWords.minuteWords(10))
        assertEquals("seventeen", TimeWords.minuteWords(17))
        assertEquals("twenty", TimeWords.minuteWords(20))
        assertEquals("twenty-five", TimeWords.minuteWords(25))
        assertEquals("fifty-nine", TimeWords.minuteWords(59))

        assertEquals("twelve o'clock", TimeWords.words(0, 0, use24Hour = false))
        assertEquals("zero o'clock", TimeWords.words(0, 0, use24Hour = true))
        assertEquals("twenty-three forty-two", TimeWords.words(23, 42, use24Hour = true))
    }

    @Test
    fun arcTextLayoutCentersAndTruncatesCleanly() {
        val widths = listOf(10f, 10f, 10f, 10f)
        val placed = ArcTextLayout.place(
            widths = widths,
            radius = 100f,
            centerAngle = PI.toFloat(),
            maxSpan = 2f,
            ellipsisWidth = 10f,
        )
        assertFalse(placed.truncated)
        assertEquals(4, placed.characters)
        assertEquals(4, placed.angles.size)
        assertTrue(abs(placed.angles.average().toFloat() - PI.toFloat()) < 1e-4f)

        val tight = ArcTextLayout.place(
            widths = List(20) { 20f },
            radius = 100f,
            centerAngle = 0f,
            maxSpan = 1.0f,
            ellipsisWidth = 20f,
        )
        assertTrue(tight.truncated)
        assertTrue(tight.span <= 1.0001f)
        assertEquals(tight.characters + 1, tight.angles.size)
    }

    @Test
    fun dialComposerKeepsHandOutsideNumeralAndInsideTileForEveryMinute() {
        val side = 1000f
        for (hour in listOf("1", "8", "12", "08", "23")) {
            for (hand in listOf(DialHand.TAPER, DialHand.SOFT_TAPER, DialHand.BAR)) {
                for (minute in 0 until 60) {
                    val plan = DialComposer.plan(
                        DialFace(
                            side = side,
                            hourText = hour,
                            minuteFraction = DialMath.minuteFraction(minute),
                            frame = DialFrame.NONE,
                            hand = hand,
                            tokens = DialMetrics.Dial,
                            measure = stubMeasure,
                        ),
                    )
                    val handPlan = assertNotNull(plan.hand)
                    assertNull(plan.bead)
                    assertTrue(
                        handPlan.tip >= handPlan.base,
                        "tip (${handPlan.tip}) < base (${handPlan.base}) for $hour :$minute $hand",
                    )
                    val theta = DialMath.angle(DialMath.minuteFraction(minute))
                    val tileLimit = plan.reach.outer(theta) - plan.reach.gap
                    assertTrue(
                        handPlan.tip + handPlan.width / 2f <= tileLimit + 0.01f,
                        "hand tip exceeded tile edge for $hour :$minute $hand",
                    )
                }
            }
        }
    }

    @Test
    fun dialComposerPlacesBeadsOnRingSlot() {
        val side = 1000f
        for (style in listOf(DialHand.DOT, DialHand.DASH)) {
            val plan = DialComposer.plan(
                DialFace(
                    side = side,
                    hourText = "12",
                    minuteFraction = 0.25f,
                    frame = DialFrame.NONE,
                    hand = style,
                    tokens = DialMetrics.Dial,
                    measure = stubMeasure,
                ),
            )
            assertNull(plan.hand)
            val bead = assertNotNull(plan.bead)
            assertEquals(side * 0.375f, bead.orbit, 0.01f)
        }
    }

    @Test
    fun digitalClockLayoutMatchesMenuHeroClockOverlapAndPearls() {
        val plan = DigitalClockLayout.make(hour = "8", minute = "17")
        assertEquals(3, plan.items.size)
        val hourDigit = plan.items[0]
        val firstMinuteDigit = plan.items[1]
        val expectedOrbX = (hourDigit.x + hourDigit.width + firstMinuteDigit.x) / 2f
        assertEquals(expectedOrbX, plan.orbX, 0.01f)
        assertEquals(2, plan.orbs.size)
        // Condensed menu clock: pearls overlap the tight seam rather than floating in a wide gap.
        assertTrue(plan.orbs[0].radius == DigitalClockLayout.ORB_RADIUS)
        assertTrue(plan.orbs[0].x < plan.orbs[1].x) // authentic subtle stagger from MenuHeroClock

        val twoDigit = DigitalClockLayout.make(hour = "12", minute = "44")
        assertEquals(4, twoDigit.items.size)
        // Two-digit pairs overlap tightly via negative tracking (-70.1).
        assertTrue(twoDigit.items[1].x < twoDigit.items[0].x + twoDigit.items[0].width)
        assertTrue(twoDigit.items[3].x < twoDigit.items[2].x + twoDigit.items[2].width)
        assertFalse(twoDigit.items[0].isAlternateTone)
        assertTrue(twoDigit.items[1].isAlternateTone)
        assertFalse(twoDigit.items[2].isAlternateTone)
        assertTrue(twoDigit.items[3].isAlternateTone)
    }

    @Test
    fun minutesInWordsClockRestrictsHandsToDotAndDash() {
        assertEquals(DialHand.DOT, DialHand.TAPER.effectiveForWords(showMinutesInWords = true))
        assertEquals(DialHand.DOT, DialHand.SOFT_TAPER.effectiveForWords(showMinutesInWords = true))
        assertEquals(DialHand.DOT, DialHand.BAR.effectiveForWords(showMinutesInWords = true))
        assertEquals(DialHand.DOT, DialHand.DOT.effectiveForWords(showMinutesInWords = true))
        assertEquals(DialHand.DASH, DialHand.DASH.effectiveForWords(showMinutesInWords = true))

        // Cycling while words are on alternates strictly between Dot and Dash.
        assertEquals(DialHand.DASH, DialHand.DOT.next(showMinutesInWords = true))
        assertEquals(DialHand.DOT, DialHand.DASH.next(showMinutesInWords = true))

        // Classic dial without words preserves and cycles all five styles.
        assertEquals(DialHand.TAPER, DialHand.TAPER.effectiveForWords(showMinutesInWords = false))
        assertEquals(DialHand.SOFT_TAPER, DialHand.TAPER.next(showMinutesInWords = false))
        assertEquals(DialHand.BAR, DialHand.SOFT_TAPER.next(showMinutesInWords = false))
        assertEquals(DialHand.DOT, DialHand.BAR.next(showMinutesInWords = false))
        assertEquals(DialHand.DASH, DialHand.DOT.next(showMinutesInWords = false))
        assertEquals(DialHand.TAPER, DialHand.DASH.next(showMinutesInWords = false))
    }
}
