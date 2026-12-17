# C10ck — 3D IN-14 Nixie Tube Clock for Android

![Android API 26+](https://img.shields.io/badge/Android-8.0%2B%20(API%2026%2B)-3DDC84?style=flat-square&logo=android&logoColor=white)
![Kotlin 2.2.0](https://img.shields.io/badge/Kotlin-2.2.0-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-BOM%202025.05.00-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)
![Google Filament 1.57.1](https://img.shields.io/badge/Google%20Filament-1.57.1%20PBR-FF6F00?style=flat-square)
[![Latest Release](https://img.shields.io/github/v/release/Rifan214/C10ck?style=flat-square&color=orange&label=Release)](https://github.com/Rifan214/C10ck/releases/latest)

**C10ck** is a native Android **3D Nixie tube clock** app that brings the warm neon glow of an 8-tube vintage Soviet **IN-14** cold-cathode vacuum tube display to your phone or tablet in real time using **Google Filament** PBR 3D rendering and **Jetpack Compose**.

Designed for retro electronics enthusiasts and minimal desk setups, C10ck combines Clock, Date, Stopwatch, and Countdown Timer modes with an AMOLED-friendly dark interface and smooth cathode transition effects.

---

## Download APK

Grab the ready-to-install Android release directly from GitHub Releases:

- **Latest Release:** [C10ck v1.0](https://github.com/Rifan214/C10ck/releases/tag/v1.0)
- **Direct APK Download:** [`C10ck-v1.0.apk`](https://github.com/Rifan214/C10ck/releases/download/v1.0/C10ck-v1.0.apk)
- **Requirements:** Android 8.0+ (API 26+) · Package ID: `com.c10ck.app`

---

## Key Features

### Authentic Real-Time 3D IN-14 Nixie Tube Display
- **True Depth Cathode Stacking:** Inside every glass tube, all 10 digit cathodes are arranged in authentic physical IN-14 front-to-back depth order (`6 → 7 → 5 → 8 → 4 → 3 → 9 → 2 → 0 → 1`).
- **Dual-Layer Neon Glow Geometry:** Hairline unlit dark-metallic wire stacks paired with a glowing orange-amber neon plasma sheath (`emissiveStrength` HDR bloom + ACES tone mapping), so back digits remain clear through front unlit wires.
- **Detailed Tube & Hardware Assembly:** Fine front anode grid, translucent curved glass dome envelope with exhaust tip, ceramic wafer base, socket pins, and a brushed metal chassis lit by clustered dynamic neon point lights.

### Four Functional Modes (8 Tubes)
- **Clock:** `HH.MM.SS` with **24H / 12H** format toggle and **Steady** or **Pulsing** internal decimal dots.
- **Date:** Clean 8-digit `YYYYMMDD` calendar format.
- **Stopwatch:** Precision `MM.SS.CC` timing with scrollable lap history.
- **Timer:** `MM.SS.CC` countdown with quick presets, fine +/- adjustments, foreground service notification, alarm sound/vibration, and continuous reverse cathode shift animation upon completion.

### Interactive 3D & Bedside / Desk Clock Experience
- **Gyroscope & Touch 3D Parallax:** Subtle camera orbit driven by device tilt (`TYPE_GAME_ROTATION_VECTOR`) or touch-drag gestures.
- **Shake-to-Shift Gesture:** Shake your device to trigger continuous cathode cycling with smooth directional transitions when stopping.
- **Portrait & Fullscreen Landscape Desk Clock:** Compact control UI in portrait, and a distraction-free fullscreen bedside/desk clock view in landscape with Keep-Screen-On toggle and camera-level **AMOLED burn-in micro-drift**.
- **Adaptive Mobile Performance:** Native `1.0×` rendering in portrait for crisp thin-wire visibility, paired with adaptive Filament dynamic resolution scaling in fullscreen landscape.

---

## Tech Stack

| Component | Version / Detail |
| --- | --- |
| **Language** | Kotlin `2.2.0` (JVM 17) |
| **UI Framework** | Jetpack Compose (`2025.05.00` BOM) + Material 3 |
| **3D Engine** | Google Filament `1.57.1` (`filament-android`, `gltfio-android`, `filament-utils-android`) |
| **3D Assets** | Procedural glTF 2.0 (`.glb`) meshes generated with Python 3 |
| **Build System** | Android Gradle Plugin `8.13.0` (`minSdk 26`, `compileSdk 36`, `targetSdk 36`) |
| **Testing** | JUnit `4.13.2` (`NixieClockLogicTest`) |

---

## Project Structure

```text
C10ck/
├── app/
│   ├── build.gradle.kts
│   ├── proguard-rules.pro
│   └── src/
│       ├── main/
│       │   ├── assets/models/
│       │   │   ├── nixie_in14.glb            # 3D IN-14 Nixie tube mesh & materials
│       │   │   └── nixie_chassis.glb         # Brushed metal base & tube sockets
│       │   ├── java/com/c10ck/app/
│       │   │   ├── MainActivity.kt           # Edge-to-edge host & sensor wiring
│       │   │   ├── core/FeedbackManager.kt   # Tilt, shake, and haptic feedback
│       │   │   ├── engine/                   # StopwatchEngine & TimerEngine
│       │   │   ├── model/NixieModels.kt      # 8-tube state & time formatters
│       │   │   ├── service/                  # Foreground countdown timer service & store
│       │   │   └── ui/
│       │   │       ├── NixieClockScreen.kt   # Portrait & landscape desk clock UI
│       │   │       ├── NixieClockViewModel.kt# Mode transitions & cathode shift state
│       │   │       ├── nixie3d/Nixie3DRack.kt# Google Filament renderer & 3D scene
│       │   │       └── theme/Theme.kt        # Pure-black AMOLED & neon amber palette
│       │   └── res/                          # App icons, strings, and themes
│       └── test/java/com/c10ck/app/
│           └── NixieClockLogicTest.kt        # Formatter, stopwatch, and timer unit tests
└── tools/
    └── generate_nixie_glb.py                 # Standalone procedural .glb asset generator
```

---

## Build from Source

### Prerequisites
- Android Studio (with Android SDK Platform 36 & JDK 17)
- Python 3.x *(optional, only needed if modifying and regenerating `.glb` 3D assets)*

### Run Tests & Build APK

```bash
# Clone the repository
git clone https://github.com/Rifan214/C10ck.git
cd C10ck

# (Optional) Regenerate 3D IN-14 tube and chassis .glb assets
python tools/generate_nixie_glb.py

# Run unit tests
./gradlew testDebugUnitTest

# Build release APK
./gradlew assembleRelease
```

On Windows PowerShell, use `.\gradlew.bat testDebugUnitTest assembleRelease`.

The compiled release APK will be output to `app/build/outputs/apk/release/app-release.apk`.
