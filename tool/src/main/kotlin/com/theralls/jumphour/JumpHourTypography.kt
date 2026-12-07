package com.theralls.jumphour

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.thelightphone.sdk.ui.LightTypography

/**
 * Exclusive rounded typeface for jump hour on Light Phone III (SN Pro, SIL OFL 1.1).
 * Used across all clock faces, curved arc labels, and LightOS settings screens.
 */
val JumpHourRoundedFontFamily: FontFamily = FontFamily(
    Font(R.font.snpro_light, FontWeight.Light),
    Font(R.font.snpro_regular, FontWeight.Normal),
    Font(R.font.snpro_medium, FontWeight.Medium),
    Font(R.font.snpro_bold, FontWeight.Bold),
    Font(R.font.snpro_extrabold, FontWeight.ExtraBold),
)

fun LightTypography.withRoundedFont(): LightTypography = copy(
    title = title.copy(fontFamily = JumpHourRoundedFontFamily),
    subtitle = subtitle.copy(fontFamily = JumpHourRoundedFontFamily),
    heading = heading.copy(fontFamily = JumpHourRoundedFontFamily),
    subheading = subheading.copy(fontFamily = JumpHourRoundedFontFamily),
    copy = copy.copy(fontFamily = JumpHourRoundedFontFamily),
    button = button.copy(fontFamily = JumpHourRoundedFontFamily),
    paragraph = paragraph.copy(fontFamily = JumpHourRoundedFontFamily),
    paragraphWide = paragraphWide.copy(fontFamily = JumpHourRoundedFontFamily),
    detail = detail.copy(fontFamily = JumpHourRoundedFontFamily),
    fine = fine.copy(fontFamily = JumpHourRoundedFontFamily),
    superfine = superfine.copy(fontFamily = JumpHourRoundedFontFamily),
    micro = micro.copy(fontFamily = JumpHourRoundedFontFamily),
)
