# Changelog

All notable changes to HemoCare will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

---

## [1.0.0] — 2025-04-05

### Added
- **Login / Signup screen** with Jetpack Compose Material 3 UI
  - Segmented Login / Sign Up tab control
  - Password show/hide toggle
  - Inline validation with animated error messages
  - `"Your data stays on your device 🔒"` privacy footer
- **SessionManager** — SharedPreferences-backed login persistence; users stay logged in between app launches
- **Personalized Dashboard** — reads actual username from session; greets user as `"Hello, [Name] 👋"`
- **Animated hemoglobin ring** on Dashboard with entry animation via `animateFloatAsState`
- **Stat cards row** on Dashboard showing Last Scan date, Total Scans, and Trend indicator
- **Logout flow** — clears session and returns to Login with `FLAG_ACTIVITY_CLEAR_TASK`
- **CameraX live capture** in `CaptureActivity` with AI brightness / subject-size guidance overlay
- **Gallery image upload** in `MainActivity` with URI-safe `ContentResolver` loading
- **Smart crop tool** (`CropActivity`) for fixed 224×224 region matching TFLite model input
- **TFLite inference** via `TFLiteAnemiaClassifier` with automatic FLOAT32 / UINT8 input detection
- **Result screen** showing Anemia / Non-Anemia classification, confidence %, and clinical suggestions
- **SQLite auth** via `UserDatabaseHelper` with SHA-256 password hashing
- **FileProvider** setup for camera-captured image URIs (Android 10+ scoped storage)
- `model.tflite` served from `assets/` directory for reliable runtime loading
- `HemoCare Vitality` design system (Clinical Sanctuary theme): crimson `#B71C1C`, warm white, Inter font
- Extended Material Icons dependency for Visibility / VisibilityOff icons
- Professional `README.md`, `LICENSE`, `CONTRIBUTING.md`, `CODE_OF_CONDUCT.md`
- Comprehensive Android `.gitignore`

### Fixed
- **Critical crash on launch** — model was only present in `src/main/ml/`, not in `assets/`; copied to correct location
- **Hardcoded "Julian" username** — replaced with dynamic display name derived from logged-in email
- **Build error** — `Icons.Default.VisibilityOff` unresolved; added `material-icons-extended` dependency
- Removed unused `outlineVariant` token warning in `Theme.kt` by adding it to `lightColorScheme`

### Security
- Passwords stored as SHA-256 hashes in local SQLite — never stored in plaintext
- No network calls — all data remains on-device

---

## [Unreleased]

### Planned
- Room database for persisting real scan results with timestamps
- Dark mode support
- Result screen rewrite in Jetpack Compose
- Hemoglobin regression model (continuous value output)
- PDF scan report export
