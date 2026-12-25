# TubeAtmos EQ for Android

![Build APK](https://github.com/shubhamvaddar-48/TubeAtmos-EQ-Android/actions/workflows/build-apk.yml/badge.svg)
![Kotlin](https://img.shields.io/badge/Kotlin-1.9.24-7F52FF?logo=kotlin&logoColor=white)
![Android](https://img.shields.io/badge/Android-9.0%2B%20(API%2028–34)-3DDC84?logo=android&logoColor=white)

A native Android 10-band parametric equalizer and spatial audio controller built in **Kotlin** using Android's **`DynamicsProcessing` DSP API**, **`BassBoost`**, and **`Virtualizer`**, with automated APK builds via **GitHub Actions CI/CD**.

## Features
- **10-Band Studio EQ (32 Hz – 16 kHz)** powered by `DynamicsProcessing` PreEq and a brickwall safety **Limiter** (`-1.0 dB` threshold) to prevent clipping.
- **Custom Smooth Frequency Curve (`EqCurveView`)** rendered with Android `Canvas`, cubic Bezier splines, and green-to-cyan gradients.
- **Spatial Surround Width (`Virtualizer`), Bass Punch (`BassBoost`), & Vocal Clarity** macros with level-matched **Atmos Cinema** tuning.
- **Custom User-Saved Presets** persisted locally via `SharedPreferences` + JSON (create, overwrite, delete).
- **Persistent Foreground Service (`mediaPlayback`)** with notification quick-off control so audio processing stays active in the background.
- **Automated CI/CD APK Builds:** Every push to `main` compiles and uploads `app-debug.apk` automatically through GitHub Actions.

## Architecture
- `MainActivity.kt` — Dark-mode Material 3 controller, 10-band EQ sliders, macro controls, and preset dialogs.
- `EqCurveView.kt` — Custom `View` drawing a real-time spline frequency response curve.
- `TubeAtmosEngine.kt` — Encapsulates `DynamicsProcessing`, `BassBoost`, and `Virtualizer` DSP lifecycle.
- `TubeAtmosService.kt` — Android 14-compatible `mediaPlayback` foreground service keeping DSP alive across apps.
- `PresetRepository.kt` — Built-in studio presets + JSON persistence for custom saved presets.

## Download & Install the APK (GitHub Actions)
1. Push this project to a GitHub repository.
2. Open the **Actions** tab → select **Build Android APK** → download **`TubeAtmos-EQ-Debug-APK`**.
3. Unzip it on your phone (e.g., **Redmi Note 13 5G**) and tap `app-debug.apk` to install.
4. On Xiaomi **HyperOS / MIUI**, open *Settings → Apps → TubeAtmos EQ → Battery saver* and choose **No restrictions** so the OS doesn't stop background audio.

## License
MIT License — free to use, modify, and showcase in your portfolio.
