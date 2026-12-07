package com.theralls.jumphour

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import com.thelightphone.sdk.InitialScreen
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightBottomBar
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightScrollView
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightTheme
import com.thelightphone.sdk.ui.LightThemeColors
import com.thelightphone.sdk.ui.LightThemeController
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.LightTopBar
import com.thelightphone.sdk.ui.LightTopBarCenter
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable
import com.thelightphone.sdk.ui.rememberLightTypography
import java.time.ZonedDateTime

@InitialScreen
class JumpHourHomeScreen(sealedActivity: SealedLightActivity) :
    LightScreen<Unit, JumpHourViewModel>(sealedActivity) {

    override val viewModelClass: Class<JumpHourViewModel>
        get() = JumpHourViewModel::class.java

    override fun createViewModel(): JumpHourViewModel = JumpHourViewModel(lightContext.dataStore)

    @Composable
    override fun Content() {
        val themeColors by LightThemeController.colors.collectAsState()
        val state by viewModel.uiState.collectAsState()
        val baseTypography = rememberLightTypography()
        val roundedTypography = remember(baseTypography) { baseTypography.withRoundedFont() }

        LightTheme(colors = themeColors, typography = roundedTypography) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LightThemeTokens.colors.background),
            ) {
                when (state.screenMode) {
                    JumpHourScreenMode.Clock -> ClockContent(
                        state = state,
                        onToggleChrome = viewModel::toggleChrome,
                        onNextFace = viewModel::nextFace,
                        onPreviousFace = viewModel::previousFace,
                        onOpenSettings = viewModel::openSettings,
                    )

                    JumpHourScreenMode.Settings -> SettingsContent(
                        state = state,
                        onBack = viewModel::closeSettings,
                        onCycleFace = viewModel::nextFace,
                        onToggle24Hour = viewModel::toggle24Hour,
                        onCycleHandStyle = viewModel::cycleHandStyle,
                        onToggleMinutesInWords = viewModel::toggleMinutesInWords,
                        onToggleNumeralWeight = viewModel::toggleNumeralWeight,
                        onToggleTheme = viewModel::toggleTheme,
                    )
                }
            }
        }
    }
}

@Composable
private fun ClockContent(
    state: JumpHourUiState,
    onToggleChrome: () -> Unit,
    onNextFace: () -> Unit,
    onPreviousFace: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val swipeThresholdPx = with(LocalDensity.current) { 3f.gridUnitsAsDp().toPx() }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(Unit) {
                    var totalDrag = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { totalDrag = 0f },
                        onDragEnd = {
                            when {
                                totalDrag <= -swipeThresholdPx -> onNextFace()
                                totalDrag >= swipeThresholdPx -> onPreviousFace()
                            }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            totalDrag += dragAmount
                            change.consume()
                        },
                    )
                }
                .lightClickable(hapticsEnabled = false, onClick = onToggleChrome)
                .padding(horizontal = 0.5f.gridUnitsAsDp()),
            contentAlignment = Alignment.Center,
        ) {
            when (state.faceMode) {
                DialFaceMode.DIAL -> JumpHourDialCanvas(
                    now = state.now,
                    use24Hour = state.use24Hour,
                    handStyle = state.effectiveHandStyle,
                    showMinutesInWords = state.showMinutesInWords,
                    numeralWeight = state.numeralWeight,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f),
                )

                DialFaceMode.DATE -> CalendarDateCanvas(
                    now = state.now,
                    numeralWeight = state.numeralWeight,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f),
                )

                DialFaceMode.DIGITAL -> DigitalHeroCanvas(
                    now = state.now,
                    use24Hour = state.use24Hour,
                    numeralWeight = state.numeralWeight,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f),
                )
            }
        }

        if (state.chromeVisible) {
            LightBottomBar(
                items = listOf(
                    LightBarButton.LightIcon(
                        icon = LightIcons.SETTINGS,
                        onClick = onOpenSettings,
                        contentDescription = "Settings",
                    ),
                    null,
                ),
            )
        }
    }
}

@Composable
private fun SettingsContent(
    state: JumpHourUiState,
    onBack: () -> Unit,
    onCycleFace: () -> Unit,
    onToggle24Hour: () -> Unit,
    onCycleHandStyle: () -> Unit,
    onToggleMinutesInWords: () -> Unit,
    onToggleNumeralWeight: () -> Unit,
    onToggleTheme: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        LightTopBar(
            leftButton = LightBarButton.LightIcon(
                icon = LightIcons.BACK,
                onClick = onBack,
                contentDescription = "Back",
            ),
            center = LightTopBarCenter.Text("Settings"),
            modifier = Modifier.padding(bottom = 0.5f.gridUnitsAsDp()),
        )

        LightScrollView(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(start = 1f.gridUnitsAsDp()),
        ) {
            SelectSettingRow(
                label = "Face",
                value = state.faceMode.displayLabel,
                onClick = onCycleFace,
            )
            SelectSettingRow(
                label = "Hour format",
                value = if (state.use24Hour) "24-hour" else "12-hour",
                onClick = onToggle24Hour,
            )
            SelectSettingRow(
                label = "Minutes in words",
                value = if (state.showMinutesInWords) "On" else "Off",
                onClick = onToggleMinutesInWords,
            )
            SelectSettingRow(
                label = "Minute hand",
                value = state.effectiveHandStyle.displayLabel,
                onClick = onCycleHandStyle,
            )
            SelectSettingRow(
                label = "Numeral weight",
                value = state.numeralWeight.displayLabel,
                onClick = onToggleNumeralWeight,
            )
            SelectSettingRow(
                label = "Theme",
                value = if (state.darkTheme) "Dark" else "Light",
                onClick = onToggleTheme,
            )

            LightText(
                text = "jump hour · v1.0.0\nTap clock to hide controls · Swipe to switch face",
                variant = LightTextVariant.Superfine,
                lighten = true,
                align = TextAlign.Start,
                modifier = Modifier.padding(top = 1.5f.gridUnitsAsDp(), bottom = 1.5f.gridUnitsAsDp()),
            )
        }
    }
}

@Composable
private fun SelectSettingRow(
    label: String,
    value: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .lightClickable(onClick = onClick)
            .padding(vertical = 0.75f.gridUnitsAsDp()),
    ) {
        LightText(
            text = label,
            variant = LightTextVariant.Detail,
            lighten = true,
        )
        LightText(
            text = value,
            variant = LightTextVariant.Heading,
        )
    }
}

@Preview(widthDp = 1080 / 3, heightDp = 1240 / 3, showBackground = true)
@Composable
private fun PreviewDialDark() {
    val rounded = rememberLightTypography().withRoundedFont()
    LightTheme(colors = LightThemeColors.Dark, typography = rounded) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(LightThemeTokens.colors.background),
        ) {
            ClockContent(
                state = JumpHourUiState(
                    now = ZonedDateTime.parse("2026-12-07T08:17:00-05:00"),
                    faceMode = DialFaceMode.DIAL,
                    use24Hour = false,
                ),
                onToggleChrome = {},
                onNextFace = {},
                onPreviousFace = {},
                onOpenSettings = {},
            )
        }
    }
}

@Preview(widthDp = 1080 / 3, heightDp = 1240 / 3, showBackground = true)
@Composable
private fun PreviewDateDark() {
    val rounded = rememberLightTypography().withRoundedFont()
    LightTheme(colors = LightThemeColors.Dark, typography = rounded) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(LightThemeTokens.colors.background),
        ) {
            ClockContent(
                state = JumpHourUiState(
                    now = ZonedDateTime.parse("2026-12-07T08:17:00-05:00"),
                    faceMode = DialFaceMode.DATE,
                ),
                onToggleChrome = {},
                onNextFace = {},
                onPreviousFace = {},
                onOpenSettings = {},
            )
        }
    }
}

@Preview(widthDp = 1080 / 3, heightDp = 1240 / 3, showBackground = true)
@Composable
private fun PreviewDigitalDark() {
    val rounded = rememberLightTypography().withRoundedFont()
    LightTheme(colors = LightThemeColors.Dark, typography = rounded) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(LightThemeTokens.colors.background),
        ) {
            ClockContent(
                state = JumpHourUiState(
                    now = ZonedDateTime.parse("2026-12-07T08:17:00-05:00"),
                    faceMode = DialFaceMode.DIGITAL,
                    use24Hour = false,
                ),
                onToggleChrome = {},
                onNextFace = {},
                onPreviousFace = {},
                onOpenSettings = {},
            )
        }
    }
}
