# jump hour for Light Phone III

A calm, pure-monochrome timepiece and calendar date tool built for the **Light Phone III** using the official [Light SDK](https://github.com/lightphone/light-sdk) (`v0.4.2`).

- **Package ID:** `com.theralls.jumphour`
- **Permissions:** none (`permissions = []`, `capabilities = []`)
- **Network / Analytics / Ads:** none — 100% local, offline, and open source under the MIT License

![jump hour Light Phone III — Minutes in Words (Dot & Dash), Calendar Date, and Full Digital](docs/images/preview-faces-1244.png)

## Faces & Controls

- **Dial** — Centered hour numeral with an outer-half minute indicator:
  - **Minutes in words (On):** lowercase curved minute words opposite the indicator, strictly paired with **Dot** or **Dash**.
  - **Minutes in words (Off):** classic hand-only dial with all five styles (**Tapered**, **Soft**, **Bar**, **Dot**, **Dash**).
- **Calendar Date** — Bold day-of-month numeral centered in the dial, static lowercase weekday along the 12 o'clock arc, and static lowercase month reading left-to-right along the 6 o'clock arc.
- **Digital** — Bold monochrome overlapping hero digits with subtle per-slot tilts and centered colon orbs.

### Interactions

- **Swipe left / right** anywhere on the clock to switch between Dial, Calendar Date, and Digital.
- **Tap anywhere on the clock** to hide/show the bottom Settings icon for an uninterrupted full-screen timepiece.
- **Settings** (bottom-left gear icon; LightOS back returns to the clock): Face, Hour format (`12-hour` / `24-hour`), Minutes in words (`On` / `Off`), Minute hand, Numeral weight (`Bold` / `Light` in rounded SN Pro), and Theme (`Dark` / `Light`).

## Light Phone Guidelines Compliance

Built strictly against Light's [Tool Library Guidelines](TOOL_GUIDELINES.md) and SDK rules:

- **Intentionality:** single-purpose timepiece with zero feeds, alerts, or distractions.
- **Privacy & Offline-First:** zero network calls, zero analytics, zero Android permissions.
- **SDK Compliant:** uses `:sdk:client`, `:sdk:ui` (`LightScreen`, `LightViewModel`, `LightTheme`, `LightThemeController`, `LightTopBar`, `LightBottomBar`, `LightScrollView`, `LightText`, `LightIcons`, `lightClickable`, `lightContext.dataStore`), and declares metadata in [`tool/lighttool.toml`](tool/lighttool.toml). Passes `:tool:lightSdkValidateDependencies`, `:tool:lintDebug`, `:tool:lintVitalRelease`, and `lightbuilder.extract`.
- **Open Source:** MIT-licensed public repository with all four Light build-server files (`gradle.properties`, `tool/lighttool.toml`, `tool/build.gradle.kts`, `tool/src/main/`).

## Building & Testing

Requires JDK 17 and Android SDK platform 36 (`compileSdk = 36`, `minSdk = 34`, `targetSdk = 34`).

```bash
./gradlew -DlightSdk.toolOnly=true :tool:testDebugUnitTest :tool:lintDebug :tool:assembleDebug :tool:assembleRelease
```

### Upload directly to a Light Phone III

```bash
./gradlew -DlightSdk.toolOnly=true :tool:uploadTool \
  -Pdevice.ip=<LIGHT_PHONE_IP> \
  -Pdevice.token=<HEX_SIGNING_KEY>
```

### Sideload via ADB

```bash
adb install -r tool/build/outputs/apk/debug/tool-debug.apk
```

## License

MIT — see [LICENSE](LICENSE). Built on [lightphone/light-sdk](https://github.com/lightphone/light-sdk). Bundled rounded typeface (**SN Pro**) is licensed under SIL OFL 1.1 — see [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md).
