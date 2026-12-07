package com.theralls.jumphour

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.viewModelScope
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.LightThemeController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.ZonedDateTime

sealed interface JumpHourScreenMode {
    data object Clock : JumpHourScreenMode
    data object Settings : JumpHourScreenMode
}

data class JumpHourUiState(
    val screenMode: JumpHourScreenMode = JumpHourScreenMode.Clock,
    val now: ZonedDateTime = ZonedDateTime.now(),
    val faceMode: DialFaceMode = DialFaceMode.DIAL,
    val use24Hour: Boolean = DialMath.localeUses24Hour(),
    val handStyle: DialHand = DialHand.DOT,
    val showMinutesInWords: Boolean = true,
    val numeralWeight: NumeralWeight = NumeralWeight.BOLD,
    val darkTheme: Boolean = true,
    val chromeVisible: Boolean = true,
) {
    val effectiveHandStyle: DialHand
        get() = handStyle.effectiveForWords(showMinutesInWords)
}

class JumpHourViewModel(
    private val dataStore: DataStore<Preferences>,
) : LightViewModel<Unit>() {

    private val _uiState = MutableStateFlow(JumpHourUiState())
    val uiState: StateFlow<JumpHourUiState> = _uiState.asStateFlow()

    private var tickerJob: Job? = null
    private var preferencesLoaded = false

    init {
        loadPreferences()
    }

    private fun loadPreferences() {
        viewModelScope.launch(Dispatchers.IO) {
            val prefs = runCatching { dataStore.data.first() }.getOrNull()
            if (prefs != null) {
                val faceMode = DialFaceMode.fromStorageKey(prefs[JumpHourPreferences.FACE_MODE])
                val use24Hour = prefs[JumpHourPreferences.USE_24_HOUR] ?: DialMath.localeUses24Hour()
                val showMinutesInWords = prefs[JumpHourPreferences.SHOW_MINUTES_IN_WORDS] ?: true
                val defaultHand = if (showMinutesInWords) DialHand.DOT else DialHand.TAPER
                val handStyle = DialHand.fromStorageKey(
                    key = prefs[JumpHourPreferences.HAND_STYLE],
                    default = defaultHand,
                ).effectiveForWords(showMinutesInWords)
                val numeralWeight = NumeralWeight.fromStorageKey(prefs[JumpHourPreferences.NUMERAL_WEIGHT])
                val darkTheme = prefs[JumpHourPreferences.DARK_THEME] ?: true

                applyTheme(darkTheme)
                _uiState.update {
                    it.copy(
                        faceMode = faceMode,
                        use24Hour = use24Hour,
                        handStyle = handStyle,
                        showMinutesInWords = showMinutesInWords,
                        numeralWeight = numeralWeight,
                        darkTheme = darkTheme,
                    )
                }
            } else {
                applyTheme(_uiState.value.darkTheme)
            }
            preferencesLoaded = true
        }
    }

    override fun onScreenShow(screen: SimpleLightScreen<Unit>) {
        super.onScreenShow(screen)
        if (preferencesLoaded) {
            applyTheme(_uiState.value.darkTheme)
        }
        startMinuteTicker()
    }

    override fun onScreenHide(screen: SimpleLightScreen<Unit>) {
        super.onScreenHide(screen)
        stopMinuteTicker()
    }

    override fun onAppPause() {
        super.onAppPause()
        stopMinuteTicker()
    }

    override fun onBackPressed(): Boolean {
        if (_uiState.value.screenMode is JumpHourScreenMode.Settings) {
            closeSettings()
            return true
        }
        return false
    }

    fun openSettings() {
        _uiState.update { it.copy(screenMode = JumpHourScreenMode.Settings) }
    }

    fun closeSettings() {
        _uiState.update { it.copy(screenMode = JumpHourScreenMode.Clock, now = ZonedDateTime.now()) }
    }

    fun toggleChrome() {
        _uiState.update { it.copy(chromeVisible = !it.chromeVisible) }
    }

    fun nextFace() {
        setFaceMode(_uiState.value.faceMode.next())
    }

    fun previousFace() {
        setFaceMode(_uiState.value.faceMode.previous())
    }

    fun setFaceMode(mode: DialFaceMode) {
        _uiState.update { it.copy(faceMode = mode) }
        persist { it[JumpHourPreferences.FACE_MODE] = mode.storageKey }
    }

    fun toggle24Hour() {
        val next = !_uiState.value.use24Hour
        _uiState.update { it.copy(use24Hour = next) }
        persist { it[JumpHourPreferences.USE_24_HOUR] = next }
    }

    fun cycleHandStyle() {
        val current = _uiState.value
        val next = current.effectiveHandStyle.next(showMinutesInWords = current.showMinutesInWords)
        _uiState.update { it.copy(handStyle = next) }
        persist { it[JumpHourPreferences.HAND_STYLE] = next.storageKey }
    }

    fun toggleMinutesInWords() {
        val current = _uiState.value
        val nextWords = !current.showMinutesInWords
        val nextHand = current.handStyle.effectiveForWords(nextWords)
        _uiState.update { it.copy(showMinutesInWords = nextWords, handStyle = nextHand) }
        persist {
            it[JumpHourPreferences.SHOW_MINUTES_IN_WORDS] = nextWords
            it[JumpHourPreferences.HAND_STYLE] = nextHand.storageKey
        }
    }

    fun toggleNumeralWeight() {
        val next = _uiState.value.numeralWeight.toggle()
        _uiState.update { it.copy(numeralWeight = next) }
        persist { it[JumpHourPreferences.NUMERAL_WEIGHT] = next.storageKey }
    }

    fun toggleTheme() {
        val next = !_uiState.value.darkTheme
        applyTheme(next)
        _uiState.update { it.copy(darkTheme = next) }
        persist { it[JumpHourPreferences.DARK_THEME] = next }
    }

    private fun applyTheme(dark: Boolean) {
        if (dark) {
            LightThemeController.setDarkTheme()
        } else {
            LightThemeController.setLightTheme()
        }
    }

    private fun startMinuteTicker() {
        tickerJob?.cancel()
        _uiState.update { it.copy(now = ZonedDateTime.now()) }
        tickerJob = viewModelScope.launch {
            while (isActive) {
                val waitMs = DialMath.millisToNextMinute(System.currentTimeMillis()) + 50L
                delay(waitMs)
                _uiState.update { it.copy(now = ZonedDateTime.now()) }
            }
        }
    }

    private fun stopMinuteTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    private fun persist(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { dataStore.edit(block) }
        }
    }

    override fun onCleared() {
        stopMinuteTicker()
        super.onCleared()
    }
}
