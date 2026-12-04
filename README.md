# justaruler

A minimal, true-black OLED screen ruler for Android to measure small objects directly on your phone screen.

## Features

- **Automatic scaling**: Detects physical display DPI and screen size automatically.
- **Units (`cm` / `in`)**: Defaults to centimeters (`mm` / `0.5 cm` / `1 cm`) and switches to inches (`1/16` in subdivisions).
- **Measurement guide line**: Drag vertically anywhere on screen for a live readout (`cm`/`mm` or decimal/fractional `in`).
- **Touch lock**: Tap **Lock** to block accidental screen touches while keeping the screen awake. Hold **Hold to unlock** (1.2 s) to unlock, with a finger-release latch and 1 s cooldown to prevent accidental re-locking.
- **True-black OLED UI**: `#000000` edge-to-edge background with a semi-transparent ruler strip.
- **Zero permissions**: Requests no Android permissions.

## Build

Requires **Android 8.0+ (API 26+)** to run, and **JDK 17–21** + **Android SDK 35** to build.

```bash
# Run unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug

# Build signed, minified release APK
# (Provide RULER_STORE_FILE, RULER_STORE_PASSWORD, RULER_KEY_ALIAS, RULER_KEY_PASSWORD
#  or ~/.config/ruler-signing/keystore.properties)
./gradlew assembleRelease
```
