package com.theralls.jumphour

import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotateRad
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.thelightphone.sdk.ui.LightThemeTokens
import java.time.ZonedDateTime
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private val ARC_SIZE_LADDER = floatArrayOf(0.064f, 0.077f, 0.090f, 0.101f, 0.107f)
private const val DIAL_ARC_MAX_SPAN = (PI * 5.0 / 3.0).toFloat()
private const val DATE_ARC_MAX_SPAN = (PI * 0.72).toFloat()
private const val DATE_ARC_RADIUS_FRACTION = 0.40f

@Composable
private fun rememberFaceTypefaces(
    numeralWeight: NumeralWeight,
): Pair<Typeface, Typeface> {
    val resolver = LocalFontFamilyResolver.current
    // Rounded stems read optically lighter than sharp neo-grotesque stems at the same nominal
    // weight, so Bold numerals use ExtraBold for crisp watch-dial presence.
    val weight = if (numeralWeight == NumeralWeight.BOLD) FontWeight.ExtraBold else FontWeight.Light

    val resolvedNumeral = remember(weight, resolver) {
        resolver.resolve(fontFamily = JumpHourRoundedFontFamily, fontWeight = weight)
    }
    val resolvedArc = remember(resolver) {
        resolver.resolve(fontFamily = JumpHourRoundedFontFamily, fontWeight = FontWeight.Medium)
    }

    val numeralTypeface = (resolvedNumeral.value as? Typeface)
        ?: if (numeralWeight == NumeralWeight.BOLD) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    val arcTypeface = (resolvedArc.value as? Typeface) ?: Typeface.DEFAULT
    return numeralTypeface to arcTypeface
}

/**
 * Classic jump hour dial: centered hour numeral, outer-half minute hand (or bead/dash), and
 * optional lowercase minutes-in-words curving along the opposite side of the dial.
 */
@Composable
fun JumpHourDialCanvas(
    now: ZonedDateTime,
    use24Hour: Boolean,
    handStyle: DialHand,
    showMinutesInWords: Boolean,
    numeralWeight: NumeralWeight,
    modifier: Modifier = Modifier,
) {
    val ink = LightThemeTokens.colors.content
    val (numeralTypeface, arcTypeface) = rememberFaceTypefaces(numeralWeight)
    val effectiveHand = handStyle.effectiveForWords(showMinutesInWords)
    val hourText = DialMath.hourText(now.hour, use24Hour)
    val minuteFraction = DialMath.minuteFraction(now.minute)
    val ringText = if (showMinutesInWords) TimeWords.minuteWords(now.minute) else null
    val description = TimeWords.words(now.hour, now.minute, use24Hour)

    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val bounds = remember { Rect() }

    Canvas(
        modifier = modifier.semantics { contentDescription = description },
    ) {
        clipRect {
            val side = min(size.width, size.height)
            if (side <= 0f) return@clipRect
            val center = Offset(size.width / 2f, size.height / 2f)

            val handWidth = side * effectiveHand.handWidthFraction
            val margin = max(side * 0.030f, handWidth * 0.45f)
            val tokens = DialMetrics.Dial.copy(tileInsetFraction = margin / side)

            val plan = DialComposer.plan(
                DialFace(
                    side = side,
                    hourText = hourText,
                    minuteFraction = minuteFraction,
                    frame = DialFrame.NONE,
                    hand = effectiveHand,
                    showsRing = false,
                    tokens = tokens,
                    beadRadiusFraction = 0.075f,
                    measure = { text, textSize, _ ->
                        measureNumeral(paint, bounds, numeralTypeface, text, textSize)
                    },
                ),
            )

            val blockMargin = side * tokens.blockMarginFraction
            val blockLeft = center.x - plan.numeralWidth / 2f - blockMargin
            val blockTop = center.y - plan.numeralCapHeight / 2f - blockMargin
            val blockRight = center.x + plan.numeralWidth / 2f + blockMargin
            val blockBottom = center.y + plan.numeralCapHeight / 2f + blockMargin

            val theta = DialMath.angle(minuteFraction)
            val dx = sin(theta)
            val dy = -cos(theta)

            // Clip the hand layer to the canvas minus the numeral's rounded block (EvenOdd) so
            // no hand segment ever leaks into digit counters or the gap between two digits.
            val handArea = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height))
                addRoundRect(
                    RoundRect(
                        left = blockLeft,
                        top = blockTop,
                        right = blockRight,
                        bottom = blockBottom,
                        cornerRadius = CornerRadius(blockMargin, blockMargin),
                    ),
                )
            }

            clipPath(handArea, clipOp = ClipOp.Intersect) {
                plan.hand?.let { hand ->
                    drawHand(hand, plan, center, dx, dy, ink)
                }
                plan.bead?.let { bead ->
                    drawBead(bead, center, dx, dy, ink)
                }
            }

            drawCenteredNumeral(
                paint = paint,
                bounds = bounds,
                typeface = numeralTypeface,
                text = hourText,
                textSize = plan.numeralSize,
                center = center,
                color = ink,
            )

            if (!ringText.isNullOrEmpty()) {
                drawArcText(
                    paint = paint,
                    bounds = bounds,
                    typeface = arcTypeface,
                    rawText = ringText,
                    center = center,
                    side = side,
                    radius = plan.reach.ringSlot,
                    centerAngle = theta + PI.toFloat(),
                    maxSpan = DIAL_ARC_MAX_SPAN,
                    color = ink,
                )
            }
        }
    }
}

/**
 * Calendar date face in the same visual language as the minutes-in-words dial: bold day number in
 * the middle, static lowercase weekday at 12 o'clock, and static lowercase month at 6 o'clock.
 */
@Composable
fun CalendarDateCanvas(
    now: ZonedDateTime,
    numeralWeight: NumeralWeight,
    modifier: Modifier = Modifier,
) {
    val ink = LightThemeTokens.colors.content
    val (numeralTypeface, arcTypeface) = rememberFaceTypefaces(numeralWeight)
    val locale = Locale.getDefault()
    val dayText = DialMath.dayNumberText(now.dayOfMonth)
    val weekday = DialMath.weekdayWord(now.dayOfWeek, locale)
    val month = DialMath.monthWord(now.month, locale)
    val description = "$weekday, $month $dayText"

    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val bounds = remember { Rect() }

    Canvas(
        modifier = modifier.semantics { contentDescription = description },
    ) {
        clipRect {
            val side = min(size.width, size.height)
            if (side <= 0f) return@clipRect
            val center = Offset(size.width / 2f, size.height / 2f)

            val tokens = DialMetrics.Dial
            val twoDigit = dayText.length > 1
            val numeralSize = (if (twoDigit) tokens.numeralFontSizeTwoDigit else tokens.numeralFontSize) * side
            val arcRadius = side * DATE_ARC_RADIUS_FRACTION

            drawCenteredNumeral(
                paint = paint,
                bounds = bounds,
                typeface = numeralTypeface,
                text = dayText,
                textSize = numeralSize,
                center = center,
                color = ink,
            )

            drawArcText(
                paint = paint,
                bounds = bounds,
                typeface = arcTypeface,
                rawText = weekday,
                center = center,
                side = side,
                radius = arcRadius,
                centerAngle = 0f,
                maxSpan = DATE_ARC_MAX_SPAN,
                color = ink,
            )

            drawArcText(
                paint = paint,
                bounds = bounds,
                typeface = arcTypeface,
                rawText = month,
                center = center,
                side = side,
                radius = arcRadius,
                centerAngle = PI.toFloat(),
                maxSpan = DATE_ARC_MAX_SPAN,
                color = ink,
            )
        }
    }
}

/**
 * Exact monochrome port of jump hour's menu bar hero clock (`MenuHeroClock`): horizontally
 * condensed rounded numerals with tight negative tracking, per-slot tilts and nudges, luminous
 * overlap joins clipped to each front digit, and large staggered colon pearls drawn on top of the
 * overlapping seam.
 */
@Composable
fun DigitalHeroCanvas(
    now: ZonedDateTime,
    use24Hour: Boolean,
    numeralWeight: NumeralWeight,
    modifier: Modifier = Modifier,
) {
    val colors = LightThemeTokens.colors
    val isDark = colors.background.luminance() < 0.5f
    val primaryColor = if (isDark) Color.White else Color(0xFF0F0F14)
    val alternateColor = if (isDark) Color(0xFFC2C2C9) else Color(0xFF575761)
    val joinColor = if (isDark) {
        Color.White.copy(alpha = DigitalClockLayout.JOIN_ALPHA_DARK)
    } else {
        Color.Black.copy(alpha = DigitalClockLayout.JOIN_ALPHA_LIGHT)
    }
    val pearlColor = if (isDark) Color(0xFFF2F2F7) else Color(0xFF8F8F99)

    val (numeralTypeface, _) = rememberFaceTypefaces(numeralWeight)
    val hourText = DialMath.hourText(now.hour, use24Hour)
    val minuteText = DialMath.minuteText(now.minute)
    val description = TimeWords.words(now.hour, now.minute, use24Hour)

    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val strokePaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val orbPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val bounds = remember { Rect() }
    val pathBounds = remember { RectF() }

    Canvas(
        modifier = modifier.semantics { contentDescription = description },
    ) {
        clipRect {
            val width = size.width
            val height = size.height
            if (width <= 0f || height <= 0f) return@clipRect

            // Calibrate SN Pro's em size so its cap height equals HeroFont's 216 * 0.96 reference px,
            // condensed horizontally by widthScale = 0.9403.
            paint.typeface = numeralTypeface
            paint.textScaleX = 1f
            paint.textSize = 100f
            paint.textAlign = Paint.Align.LEFT
            paint.getTextBounds("H", 0, 1, bounds)
            val capAt100 = max(1f, bounds.height().toFloat())
            val fontSizeRef = (100f * DigitalClockLayout.CAP_HEIGHT / capAt100) * DigitalClockLayout.FONT_SCALE
            paint.textSize = fontSizeRef
            paint.textScaleX = DigitalClockLayout.WIDTH_SCALE

            data class GlyphGeometry(val path: AndroidPath, val bounds: RectF)

            val glyphCache = HashMap<Char, GlyphGeometry>(4)
            fun glyphOf(ch: Char): GlyphGeometry = glyphCache.getOrPut(ch) {
                val p = AndroidPath()
                val s = ch.toString()
                paint.getTextPath(s, 0, 1, 0f, 0f, p)
                val b = RectF()
                p.computeBounds(b, true)
                GlyphGeometry(p, b)
            }

            val plan = DigitalClockLayout.make(
                hour = hourText,
                minute = minuteText,
                width = { glyphOf(it).bounds.width() },
            )

            // Fit the 600 x 272 virtual canvas cleanly across the Light Phone III width.
            val padX = width * 0.03f
            val scale = min(
                (width - padX * 2f) / plan.designWidth,
                height / plan.designHeight,
            )
            val originX = (width - plan.designWidth * scale) / 2f
            val originY = (height - plan.designHeight * scale) / 2f
            val centreX = plan.designWidth / 2f
            val centreY = plan.designHeight / 2f

            val drawnPaths = HashMap<Int, AndroidPath>(plan.items.size)
            val neighbours = ArrayList<Pair<Int, Int>>(2)
            for (item in plan.items) {
                if (!item.isGroupStart && plan.items.any { it.index == item.index - 1 }) {
                    neighbours.add(item.index to (item.index - 1))
                }
            }

            paint.style = Paint.Style.FILL
            strokePaint.style = Paint.Style.STROKE
            strokePaint.strokeJoin = Paint.Join.ROUND
            strokePaint.strokeWidth = DigitalClockLayout.STROKE_WIDTH

            drawIntoCanvas { canvas ->
                val native = canvas.nativeCanvas
                native.save()
                native.translate(originX, originY)
                native.scale(scale, scale)

                // 1. Draw digits left-to-right (each digit sits in front of the one to its left).
                for (item in plan.items) {
                    val glyph = glyphOf(item.digit)
                    val gBounds = glyph.bounds
                    val inkW = gBounds.width()
                    val inkH = gBounds.height()
                    val top = plan.baseline - (inkH - DigitalClockLayout.overshoot(item.digit))
                    val placeX = plan.left + item.x + DigitalClockLayout.OFFSET_X + item.offsetX - gBounds.left
                    val placeY = top + DigitalClockLayout.OFFSET_Y + item.offsetY - gBounds.top

                    val matrix = Matrix()
                    matrix.postTranslate(placeX, placeY)
                    if (item.tiltDegrees != 0f) {
                        val pivotX = plan.left + item.x + DigitalClockLayout.OFFSET_X + item.offsetX + inkW / 2f
                        val pivotY = top + DigitalClockLayout.OFFSET_Y + item.offsetY + inkH / 2f
                        matrix.postRotate(item.tiltDegrees, pivotX, pivotY)
                    }
                    matrix.postScale(
                        DigitalClockLayout.GLOBAL_SCALE,
                        DigitalClockLayout.GLOBAL_SCALE,
                        centreX,
                        centreY,
                    )

                    val placedPath = AndroidPath(glyph.path)
                    placedPath.transform(matrix)
                    placedPath.fillType = AndroidPath.FillType.EVEN_ODD
                    placedPath.computeBounds(pathBounds, true)

                    val tone = if (item.isAlternateTone) alternateColor else primaryColor
                    paint.color = tone.toArgb()
                    strokePaint.color = tone.toArgb()
                    native.drawPath(placedPath, paint)
                    native.drawPath(placedPath, strokePaint)

                    drawnPaths[item.index] = placedPath
                }

                // 2. Soft overlap join: partner's ink shows subtly through the front digit.
                paint.style = Paint.Style.FILL
                paint.color = joinColor.toArgb()
                for ((frontIndex, partnerIndex) in neighbours) {
                    val frontPath = drawnPaths[frontIndex] ?: continue
                    val partnerPath = drawnPaths[partnerIndex] ?: continue
                    native.save()
                    native.clipPath(frontPath)
                    native.drawPath(partnerPath, paint)
                    native.restore()
                }

                // 3. Large staggered colon pearls drawn on top of the condensed seam.
                for (orb in plan.orbs) {
                    orbPaint.style = Paint.Style.FILL
                    orbPaint.shader = RadialGradient(
                        orb.x,
                        orb.y,
                        orb.radius,
                        intArrayOf(
                            pearlColor.copy(alpha = DigitalClockLayout.ORB_CORE_ALPHA).toArgb(),
                            pearlColor.copy(alpha = DigitalClockLayout.ORB_MID_ALPHA).toArgb(),
                            pearlColor.copy(alpha = DigitalClockLayout.ORB_RIM_ALPHA).toArgb(),
                            pearlColor.copy(alpha = 0f).toArgb(),
                        ),
                        floatArrayOf(0f, 0.6f, DigitalClockLayout.ORB_INNER_STOP, 1f),
                        Shader.TileMode.CLAMP,
                    )
                    native.drawCircle(orb.x, orb.y, orb.radius, orbPaint)
                    orbPaint.shader = null
                }

                native.restore()
            }
        }
    }
}

private fun measureNumeral(
    paint: Paint,
    bounds: Rect,
    typeface: Typeface,
    text: String,
    textSize: Float,
): NumeralBounds {
    paint.typeface = typeface
    paint.textSize = textSize
    paint.textAlign = Paint.Align.LEFT
    paint.getTextBounds(text, 0, text.length, bounds)
    val w = bounds.width().toFloat()
    val h = bounds.height().toFloat()
    return if (w > 0f && h > 0f) {
        NumeralBounds(width = w, capHeight = h)
    } else {
        NumeralBounds(width = textSize * 0.6f, capHeight = textSize * 0.72f)
    }
}

private fun DrawScope.drawCenteredNumeral(
    paint: Paint,
    bounds: Rect,
    typeface: Typeface,
    text: String,
    textSize: Float,
    center: Offset,
    color: Color,
) {
    paint.typeface = typeface
    paint.textSize = textSize
    paint.textAlign = Paint.Align.LEFT
    paint.style = Paint.Style.FILL
    paint.color = color.toArgb()
    paint.getTextBounds(text, 0, text.length, bounds)

    val drawX = center.x - bounds.exactCenterX()
    val drawY = center.y - bounds.exactCenterY()
    drawIntoCanvas { canvas ->
        canvas.nativeCanvas.drawText(text, drawX, drawY, paint)
    }
}

private fun DrawScope.drawHand(
    hand: HandPlan,
    plan: DialPlan,
    center: Offset,
    dx: Float,
    dy: Float,
    ink: Color,
) {
    if (hand.fit == HandFit.DEGENERATE) {
        val theta = atan2(dx, -dy)
        val outer = plan.reach.outer(theta) - plan.reach.gap
        val inner = max(0f, outer - plan.side * 0.14f)
        drawLine(
            color = ink,
            start = Offset(center.x + dx * inner, center.y + dy * inner),
            end = Offset(center.x + dx * outer, center.y + dy * outer),
            strokeWidth = hand.width,
            cap = StrokeCap.Round,
        )
        return
    }
    drawHandSegment(
        style = hand.style,
        baseDist = hand.base,
        tipDist = hand.tip,
        width = hand.width,
        tipWidth = hand.tipWidth,
        center = center,
        dx = dx,
        dy = dy,
        ink = ink,
    )
}

private fun DrawScope.drawHandSegment(
    style: DialHand,
    baseDist: Float,
    tipDist: Float,
    width: Float,
    tipWidth: Float,
    center: Offset,
    dx: Float,
    dy: Float,
    ink: Color,
) {
    val base = Offset(center.x + dx * baseDist, center.y + dy * baseDist)
    val tip = Offset(center.x + dx * tipDist, center.y + dy * tipDist)
    val px = -dy
    val py = dx

    when (style) {
        DialHand.TAPER, DialHand.SOFT_TAPER -> {
            val baseHalf = width / 2f
            val tipHalf = max(0.01f, tipWidth / 2f)
            val body = Path().apply {
                moveTo(base.x + px * baseHalf, base.y + py * baseHalf)
                lineTo(tip.x + px * tipHalf, tip.y + py * tipHalf)
                lineTo(tip.x - px * tipHalf, tip.y - py * tipHalf)
                lineTo(base.x - px * baseHalf, base.y - py * baseHalf)
                close()
            }
            drawPath(path = body, color = ink)
            drawCircle(color = ink, radius = baseHalf, center = base)
            drawCircle(color = ink, radius = tipHalf, center = tip)
        }
        DialHand.BAR -> {
            drawLine(
                color = ink,
                start = base,
                end = tip,
                strokeWidth = width,
                cap = StrokeCap.Round,
            )
        }
        DialHand.DOT, DialHand.DASH -> Unit
    }
}

private fun DrawScope.drawBead(
    bead: BeadPlan,
    center: Offset,
    dx: Float,
    dy: Float,
    ink: Color,
) {
    val spot = Offset(center.x + dx * bead.orbit, center.y + dy * bead.orbit)
    when (bead.style) {
        DialHand.DOT -> {
            drawCircle(color = ink, radius = bead.radius, center = spot)
        }
        DialHand.DASH -> {
            translate(left = spot.x, top = spot.y) {
                rotateRad(radians = atan2(dy, dx), pivot = Offset.Zero) {
                    drawRoundRect(
                        color = ink,
                        topLeft = Offset(-bead.dashLength / 2f, -bead.radius),
                        size = Size(bead.dashLength, bead.radius * 2f),
                        cornerRadius = CornerRadius(bead.radius, bead.radius),
                    )
                }
            }
        }
        else -> Unit
    }
}

private fun DrawScope.drawArcText(
    paint: Paint,
    bounds: Rect,
    typeface: Typeface,
    rawText: String,
    center: Offset,
    side: Float,
    radius: Float,
    centerAngle: Float,
    maxSpan: Float,
    color: Color,
) {
    val text = rawText.removeSuffix(".")
    if (text.isEmpty() || radius <= 0f) return

    val flipped = cos(centerAngle) < 0f
    var chosenSize = 0f
    var chosenPlaced: ArcTextLayout.Placed? = null

    for (fraction in ARC_SIZE_LADDER) {
        val candidateSize = side * fraction
        val advances = measureRingAdvances(paint, typeface, text, candidateSize)
        val ellipsisWidth = measureSingleAdvance(paint, typeface, "\u2026", candidateSize)
        val widths = if (flipped) advances.asReversed() else advances
        val placed = ArcTextLayout.place(
            widths = widths,
            radius = radius,
            centerAngle = centerAngle,
            maxSpan = maxSpan,
            ellipsisWidth = ellipsisWidth,
        )
        if (placed.truncated && chosenPlaced != null) break
        chosenSize = candidateSize
        chosenPlaced = placed
        if (placed.truncated) break
    }

    val placed = chosenPlaced ?: return
    paint.typeface = typeface
    paint.textSize = chosenSize
    paint.textAlign = Paint.Align.LEFT
    paint.style = Paint.Style.FILL
    paint.color = color.toArgb()

    // Lock vertical baseline across all glyphs in the arc using x-height ("x") so ascenders and
    // descenders ride cleanly on one shared circle without bobbing up and down.
    paint.getTextBounds("x", 0, 1, bounds)
    val sharedCenterY = bounds.exactCenterY()

    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas
        val count = placed.angles.size
        for (i in 0 until count) {
            val mid = if (flipped) placed.angles[count - 1 - i] else placed.angles[i]
            val glyph = if (i < placed.characters) text[i].toString() else "\u2026"
            if (glyph == " ") continue

            val glyphAdvance = paint.measureText(glyph)
            val rotationDeg = Math.toDegrees((mid + if (flipped) PI else 0.0)).toFloat()
            val yOnCircle = if (flipped) radius else -radius

            native.save()
            native.translate(center.x, center.y)
            native.rotate(rotationDeg)
            native.drawText(glyph, -glyphAdvance / 2f, yOnCircle - sharedCenterY, paint)
            native.restore()
        }
    }
}

private fun measureRingAdvances(
    paint: Paint,
    typeface: Typeface,
    text: String,
    textSize: Float,
): List<Float> {
    paint.typeface = typeface
    paint.textSize = textSize
    val raw = FloatArray(text.length)
    val count = paint.getTextWidths(text, raw)
    val result = ArrayList<Float>(text.length)
    val tracking = 1.04f
    for (i in text.indices) {
        val base = if (i < count && raw[i] > 0f) raw[i] else textSize * 0.5f
        var advance = base * tracking
        if (text[i] == ' ') {
            advance *= 1.28f
            if (i > 0 && text[i - 1] == ',') advance *= 1.5f
        }
        result.add(advance)
    }
    return result
}

private fun measureSingleAdvance(
    paint: Paint,
    typeface: Typeface,
    glyph: String,
    textSize: Float,
): Float {
    paint.typeface = typeface
    paint.textSize = textSize
    return max(1f, paint.measureText(glyph))
}
