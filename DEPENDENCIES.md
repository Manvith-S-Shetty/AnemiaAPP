# HemoCare — Dependencies Reference

This file documents all runtime and build-time dependencies.
The canonical source of truth is [`gradle/libs.versions.toml`](gradle/libs.versions.toml)
and [`app/build.gradle.kts`](app/build.gradle.kts).

---

## Android / AndroidX

| Artifact | Version | Purpose |
|---|---|---|
| `androidx.core:core-ktx` | 1.10.1 | Kotlin extensions for Android core APIs |
| `androidx.appcompat:appcompat` | 1.6.1 | Backwards-compatible Activity / Fragment / Theme support |
| `com.google.android.material:material` | 1.11.0 | Material Design 2 components (used in XML layouts) |
| `androidx.constraintlayout:constraintlayout` | 2.1.4 | Flexible XML layout engine |

---

## TensorFlow Lite (AI / ML)

| Artifact | Version | Purpose |
|---|---|---|
| `org.tensorflow:tensorflow-lite` | 2.14.0 | Core TFLite interpreter runtime |
| `org.tensorflow:tensorflow-lite-support` | 0.4.4 | Image/tensor pre-processing utilities (`TensorImage`, `ImageProcessor`) |
| `org.tensorflow:tensorflow-lite-metadata` | 0.4.4 | Model metadata extraction |
| `org.tensorflow:tensorflow-lite-gpu` | 2.14.0 | GPU acceleration delegate (falls back to CPU if unavailable) |

---

## CameraX

| Artifact | Version | Purpose |
|---|---|---|
| `androidx.camera:camera-core` | 1.3.1 | Core CameraX abstractions |
| `androidx.camera:camera-camera2` | 1.3.1 | Camera2 implementation |
| `androidx.camera:camera-lifecycle` | 1.3.1 | Lifecycle-aware camera binding |
| `androidx.camera:camera-view` | 1.3.1 | `PreviewView` for displaying the camera feed |

---

## Jetpack Compose

All Compose libraries are managed via the **BOM** `androidx.compose:compose-bom:2024.02.00`,
which locks all Compose library versions to a compatible set.

| Artifact | Purpose |
|---|---|
| `androidx.compose.ui:ui` | Core Compose UI toolkit |
| `androidx.compose.ui:ui-graphics` | Drawing and graphics primitives |
| `androidx.compose.ui:ui-tooling-preview` | `@Preview` support in Android Studio |
| `androidx.compose.material3:material3` | Material 3 components (Card, Button, TextField, etc.) |
| `androidx.compose.material:material-icons-extended` | Full Material icon set (Visibility, ExitToApp, etc.) |
| `androidx.activity:activity-compose` | `setContent {}` and `ComponentActivity` integration |
| `androidx.lifecycle:lifecycle-runtime-ktx` | `lifecycleScope`, `LaunchedEffect` coroutine support |

---

## Testing

| Artifact | Version | Purpose |
|---|---|---|
| `junit:junit` | 4.13.2 | JUnit 4 unit testing |
| `androidx.test.ext:junit` | 1.1.5 | AndroidX JUnit runner extensions |
| `androidx.test.espresso:espresso-core` | 3.5.1 | UI instrumentation testing |

---

## Build Toolchain

| Tool | Version |
|---|---|
| Android Gradle Plugin (AGP) | 8.12.1 |
| Kotlin | (as configured by AGP compatible version) |
| Kotlin Compose Compiler Extension | 1.5.10 |
| Java Source / Target Compatibility | VERSION_11 |
| `compileSdk` | 36 (Android 16) |
| `targetSdk` | 36 |
| `minSdk` | 24 (Android 7.0) |
