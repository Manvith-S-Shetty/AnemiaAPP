<div align="center">

# 🩸 AnemiaAPP — Offline AI Anemia Detector

**An Android edge-AI application that analyzes eye-conjunctiva or fingernail images with an on-device TensorFlow Lite classifier, without requiring a network connection for inference.**

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android_7.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android" />
  <img src="https://img.shields.io/badge/Language-Kotlin_%7C_Java-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/AI-TensorFlow_Lite-FF6F00?style=for-the-badge&logo=tensorflow&logoColor=white" alt="TFLite" />
  <img src="https://img.shields.io/badge/UI-Jetpack_Compose-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Compose" />
  <img src="https://img.shields.io/badge/License-MIT-00599C?style=for-the-badge&logo=opensourceinitiative&logoColor=white" alt="License" />
</p>

[Features](#-features) • [Installation](#-getting-started) • [Architecture](#-architecture) • [Usage](#-usage-guide) • [Contributing](#-contributing)

</div>

---

## 📖 Overview

HemoCare is an **experimental edge-AI Android application** designed to support preliminary anemia screening through image classification. The TensorFlow Lite model runs locally on the device, so image inference does not require an internet connection. This on-device design reduces the need to transmit scan images to a remote inference service; it should not be interpreted as a guarantee of complete device or data privacy.

> ⚠️ **Clinical Disclaimer**: HemoCare is an experimental screening companion tool. It is **not** a substitute for clinical blood tests or professional medical diagnosis.

---

## ✨ Features

<details open>
<summary><b>📲 Tap to expand full feature list</b></summary>
<br>

- 🔐 **Local Authentication** — SQLite-backed user accounts with SHA-256 password hashing (a demonstration implementation, not production-grade password storage).
- 📸 **Live CameraX Pipeline** — High-performance real-time viewfinder with an AI-optimized bounding box.
- 🖼️ **Gallery Uploads** — URI-safe `ContentResolver` integration for analyzing existing photos.
- ✂️ **Deterministic Cropping** — Fixed 224×224 spatial mapping to guarantee model input integrity.
- 🤖 **On-Device Inference** — TensorFlow Lite `Interpreter` performs local image classification using a four-thread CPU configuration.
- 📊 **Prediction Results** — Displays Anemia / Non-Anemia class scores as percentages alongside explanatory guidance; these scores are not a laboratory hemoglobin measurement or a clinical diagnosis.
- 🎨 **'Clinical Sanctuary' UI** — A premium, calming, and highly accessible Material 3 Jetpack Compose design system.
- 👤 **Persistent State** — `SharedPreferences` session managers intelligently bypass redundant logins.

</details>

---

## 📱 Interface Preview

<div align="center">
  <table>
    <tr>
      <td align="center"><b>Secure Auth</b></td>
      <td align="center"><b>Health Dashboard</b></td>
      <td align="center"><b>Live Camera</b></td>
      <td align="center"><b>Result Analysis</b></td>
    </tr>
    <tr>
      <td><img src="docs/screenshots/login.png" width="220" alt="Login Design"/></td>
      <td><img src="docs/screenshots/dashboard.png" width="220" alt="Dashboard Workflow"/></td>
      <td><img src="docs/screenshots/camera.png" width="220" alt="Camera Capture"/></td>
      <td><img src="docs/screenshots/results.png" width="220" alt="Prediction Results"/></td>
    </tr>
  </table>
  <i>Screenshots highlight the "Clinical Sanctuary" visual language. (Add your screenshots to `docs/screenshots/`)</i>
</div>

---

## 🧠 Architecture

HemoCare uses an Android Activity-based flow that connects Jetpack Compose authentication and dashboard screens with CameraX capture, bitmap preprocessing, and a TensorFlow Lite inference component. 

```mermaid
graph TD
    A[Launch App] -->|Session Exists?| B{Check Auth}
    B -- No --> C[ComposeLoginActivity]
    C -->|SHA-256| DB[(SQLite Auth DB)]
    B -- Yes --> D[ComposeDashboardActivity]
    C -- Success --> D
    
    D -->|Request Camera| E[CaptureActivity]
    D -->|Request Gallery| F[MainActivity]
    
    E --> G[CropActivity]
    F --> G
    
    G -- 224x224 Bitmap --> H[TFLiteAnemiaClassifier]
    H -->|RGB Float/UInt8 Tensor| I(TensorFlow Lite Model)
    I -->|Float Array| J[ResultActivity]
    J --> D
```

---

## 🚀 Getting Started

### Prerequisites
- **Android Studio** Hedgehog (2023.1.1)+
- **JDK 11** or newer
- Android device or emulator running **API 24 (Nougat)** or higher
- `git` installed on your machine

### 1. Local Setup
Clone the repository and jump into the directory:
```bash
git clone https://github.com/Manvith-S-Shetty/AnemiaAPP.git
cd AnemiaAPP
```

### 2. Build via Android Studio
1. Launch **Android Studio** and select `File → Open`.
2. Select the `AnemiaAPP` directory.
3. Allow Gradle to synchronize (approx. 200MB of TFLite and Compose dependencies will be downloaded).
4. Click `<kbd>▶ Run</kbd>` or press `<kbd>Shift</kbd>` + `<kbd>F10</kbd>` to deploy to your emulator or physical device.

### 3. Headless Build (Terminal)
To generate an APK directly from your terminal:
```bash
# Windows
.\gradlew assembleDebug

# macOS / Linux
./gradlew assembleDebug
```
*Your debug APK will be generated at `app/build/outputs/apk/debug/app-debug.apk`.*

---

## 🗄️ Project Structure

<details>
<summary><b>Click to expand the directory tree</b></summary>

```text
AnemiaAPP/
├── app/src/main/
│   ├── assets/
│   │   └── model.tflite                # Core On-Device Model
│   ├── java/com/example/myapplication/
│   │   ├── ui/                         # Jetpack Compose UI & Theming
│   │   ├── data/                       # SQLite DB & Session Managers
│   │   ├── ComposeLoginActivity.kt     # Modern Auth Compose Host
│   │   ├── ComposeDashboardActivity.kt # Modern Dashboard Compose Host
│   │   ├── CaptureActivity.java        # CameraX integration
│   │   ├── ResultActivity.java         # AI reporting logic
│   │   ├── CropActivity.java           # 224x224 Matrix mathematics
│   │   └── TFLiteAnemiaClassifier.java # AI pre/post-processing engine
│   ├── res/                            # Android Drawable/XML resources
│   └── AndroidManifest.xml
├── gradle/
│   └── libs.versions.toml             # Standardized Version Catalog
└── build.gradle.kts                   # Root Build Configuration
```
</details>

---

## 🔬 How the AI Operates

1. **Image Preprocessing**: The selected image is cropped through the app's fixed-square crop workflow and resized to 224×224 pixels. The classifier prepares an RGB tensor with shape `[1, 224, 224, 3]`; `FLOAT32` inputs are scaled to `0.0–1.0`, while `UINT8` inputs retain the `0–255` channel range.
2. **Inference Runtime**: `TFLiteAnemiaClassifier` loads `model.tflite` from the app assets and configures the TensorFlow Lite `Interpreter` with four CPU threads. Although the GPU runtime dependency is declared, the active classifier code does not attach a GPU delegate.
3. **Score Interpretation**: The output tensor is read as two class scores (Anemia and Non-Anemia), converted to display percentages, and used to select the corresponding result-screen state. These percentages should be treated as model scores, not clinically validated probabilities.

---

## 🛠️ Tech Stack & Dependencies

<details>
<summary><b>Expand for full dependency details</b></summary>

View the canonical Version Catalog in [`gradle/libs.versions.toml`](gradle/libs.versions.toml).

* **UI Framework**: `androidx.compose:compose-bom:2024.02.00` (Material 3)
* **ML Runtime**: `org.tensorflow:tensorflow-lite:2.14.0` (TensorFlow Lite Interpreter)
* **ML Support / Metadata**: `org.tensorflow:tensorflow-lite-support:0.4.4`, `org.tensorflow:tensorflow-lite-metadata:0.4.4`
* **Camera Pipeline**: CameraX `1.3.1` (`camera-core`, `camera-camera2`, `camera-lifecycle`, `camera-view`)
* **Optional ML Runtime Dependency**: `org.tensorflow:tensorflow-lite-gpu:2.14.0` (declared dependency; GPU delegate is not currently wired into the active classifier)
* **Android Build Configuration**: Android Gradle Plugin `8.12.1`, `minSdk 24`, `targetSdk 36`, Java/Kotlin JVM target 11
* **Standard Android**: `androidx.appcompat`, `androidx.core-ktx`

</details>

---

## ⚠️ Known Limitations

| Component | Status | Details |
|---|---|---|
| **Data Persistence** | WIP | Dashboard scan history currently mocks data; Room DB migration pending. |
| **Inference Delegate** | CPU | The active `TFLiteAnemiaClassifier` configures four CPU threads. A GPU delegate is not currently attached to this inference path. |
| **Memory footprint** | Managed | Processing 12MP+ camera outputs via standard bitmap factories can trigger OOM errors on sub-3GB RAM hardware. Mitigated via down-sampling. |

---

## 🤝 Contributing

We love pull requests! Please read our [**Contributing Guidelines**](CONTRIBUTING.md) to get started. By participating, you are expected to uphold our [**Code of Conduct**](CODE_OF_CONDUCT.md).

> See the [CHANGELOG.md](CHANGELOG.md) for feature history and version tracking.

---

## 📜 License

HemoCare is open-source software distributed under the [MIT License](LICENSE).

---

<div align="center">
  <b>Developed by Manvith S Shetty</b><br>
  <a href="https://github.com/Manvith-S-Shetty">GitHub</a> • <a href="https://github.com/Manvith-S-Shetty/AnemiaAPP">Repository</a>
  <br><br>
  <i>Made with ❤️ and 🩸 science. If this app helped you, consider starring the repo! ⭐</i>
</div>
