# ChromaSpool

**Offline 3D Printer Filament Colorimeter for Android**

[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](https://github.com/rcj4747/ChromaSpool/blob/main/LICENSE)
[![Android API 24+](https://img.shields.io/badge/Android-7.0%2B%20(API%2024%2B)-3DDC84.svg)](https://developer.android.com)
[![Offline](https://img.shields.io/badge/Network-100%25%20Offline-006D77.svg)](https://rcj4747.github.io/ChromaSpool/privacy.html)

ChromaSpool helps 3D printing makers measure accurate filament colors in any ambient lighting. Snap a photo (or import an existing one) of your filament resting on a photographic white card, an 18% neutral gray card, or plain white printer paper—ChromaSpool neutralizes the lighting color cast on-device and gives you slicer-ready **HEX**, **RGB**, **HSL**, and **CMYK** color codes.

🌐 **Project Page:** https://rcj4747.github.io/ChromaSpool/  
🔒 **Privacy Policy:** https://rcj4747.github.io/ChromaSpool/privacy.html

---

## Features

- **Precision Reticles & 4× Optical Loupe** — Drag independent **W** (reference card) and **F** (filament) reticles with a floating 4× magnified loupe to dodge glossy filament glare and FDM layer lines.
- **Linear Bradford Chromatic Adaptation** — Converts sampled sRGB pixels into linear light, discards the brightest and darkest 10% outlier pixels (glare & shadow rejection), and applies ICC-standard Bradford chromatic adaptation to D65.
- **Three Reference Card Modes**
  - **White Card (92% Neutral)** — Standard studio photographic white balance card.
  - **Gray Card (18% Neutral)** — Standard 18% neutral gray card; ideal for smartphone cameras to avoid highlight clipping and HDR roll-off.
  - **Printer Paper (Close Enough)** — Tuned for everyday office copy paper (~85% reflectance with subtle optical-brightener compensation).
- **Live Original / Balanced Preview** — Toggle the photo canvas between raw and white-balanced views to visually confirm the lighting cast is neutralized.
- **Adjustable Sample Area** — Switch between **Small** (10 px), **Medium** (26 px), and **Large** (50 px) circular sampling radii (normalized to a 1080 px baseline) with 1:1 visual rings on both the reticles and the 4× loupe.
- **Calibration Diagnostics** — Automatically warns if the reference spot under **W** has clipped highlights, is too dark, or sits on an uneven surface, with tap-to-inspect details.
- **One-Tap Slicer-Ready Readouts** — Compact readout bar defaulting to **HEX** with instant clipboard copy and one-tap format cycling (**HEX → RGB → HSL → CMYK**).
- **Optically Neutral Studio UI** — Follows Android system Light or Dark mode using strictly achromatic neutral surfaces to prevent simultaneous-contrast illusions when evaluating color swatches, with adaptive layouts for phones, foldables, and tablets.

---

## Quick Usage Guide

1. **Frame the shot:** Place your filament spool or printed swatch on a white card, 18% gray card, or clean sheet of white printer paper under even, diffuse light.
2. **Select your reference card:** Pick **White Card**, **Gray Card**, or **Printer Paper**.
3. **Sample & copy:** Drag **W** onto a uniform, non-glare patch of the card and **F** onto a clean mid-tone area of the filament using the 4× loupe, then tap the copy icon to paste the color code into your slicer.

---

## Privacy & Permissions

ChromaSpool is **100% offline** and collects **zero user data**:

- **No network access:** The app does not declare the `INTERNET` permission and never connects to any server.
- **Zero runtime permissions:** Existing photos are opened via the zero-permission Android Photo Picker (`PickVisualMedia`), and new photos use the device's built-in camera app via temporary private cache files (`FileProvider`) that never leave the device.
- **No tracking or ads:** Contains only standard AndroidX Jetpack and Kotlin libraries—no analytics, crash-reporting, ad, or cloud SDKs.

See the full [Privacy Policy](https://rcj4747.github.io/ChromaSpool/privacy.html) for details.

---

## Building from Source

### Prerequisites

- **JDK 11** or newer (JDK 21 recommended)
- **Android SDK** with API 37 (37.2) installed (`ANDROID_SDK_ROOT` configured)
- Uses the bundled **Gradle Wrapper** (Gradle 9.9.4)

### Commands

```bash
# Build a debug APK
./gradlew :app:assembleDebug

# Run local JVM unit tests (color-science calibration tests)
./gradlew :app:testDebugUnitTest

# Run instrumented Compose UI tests (requires an unlocked emulator or device)
./gradlew :app:connectedDebugAndroidTest

# Build a release Android App Bundle (.aab) with R8 shrinking & obfuscation
./gradlew :app:bundleRelease
```

### Automated UI Tests

Instrumented Compose UI tests live under `app/src/androidTest/java/com/example/ui/` and can be run from Android Studio (right-click `app/src/androidTest` → **Run**) or with `./gradlew :app:connectedDebugAndroidTest`:

- **`LandingScreenTest`** — Hero card, primary photo actions, reference card selection, and compact vs. two-column adaptive layouts.
- **`ColorReadoutInspectorTest`** — Swatches, color format cycling (`HEX → RGB → HSL → CMYK`), clipboard formatting, sample radius & reference card callbacks, and calibration diagnostics dialog state restoration.
- **`ChromaSpoolAppEndToEndTest`** — Full app flows including the calibration tips sheet, photo load error handling, synthetic photo measurement workflow (reticles, Original/Balanced preview toggle, clipboard copy + snackbar), and highlight-clipping diagnostic warnings.

---

## Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose & Material Design 3
- **Architecture:** MVVM (`ViewModel` + `StateFlow`) with a pure Kotlin color-science engine (`ColorScienceEngine`)
- **Testing:** JUnit 4, Jetpack Compose UI Test (`androidx.compose.ui:ui-test-junit4`)

---

## Contributing

Contributions, bug reports, and feature ideas are welcome! Please review the [Code of Conduct](CODE_OF_CONDUCT.md) before opening an issue or pull request.

---

## License

ChromaSpool is free and open-source software licensed under the **GNU General Public License v3.0 (GPLv3)**. See [LICENSE](LICENSE) for the full license text.
