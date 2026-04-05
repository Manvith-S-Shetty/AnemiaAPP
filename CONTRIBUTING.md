# Contributing to HemoCare 🩸

First off — thank you for taking the time to contribute! Every improvement, bug report, and pull request makes HemoCare better for everyone.

---

## 📋 Table of Contents

- [Code of Conduct](#code-of-conduct)
- [Ways to Contribute](#ways-to-contribute)
- [Development Setup](#development-setup)
- [Branch Strategy](#branch-strategy)
- [Coding Guidelines](#coding-guidelines)
- [Pull Request Process](#pull-request-process)
- [Issue Reporting](#issue-reporting)

---

## Code of Conduct

This project adheres to the [Code of Conduct](CODE_OF_CONDUCT.md). By participating, you are expected to uphold it.

---

## Ways to Contribute

- 🐛 **Report bugs** — open an Issue with the `bug` label
- 💡 **Suggest features** — open an Issue with the `enhancement` label
- 📝 **Improve documentation** — fix typos, clarify instructions
- 🤖 **Improve the AI model** — contribute a better-trained `.tflite` model
- 💻 **Fix bugs / implement features** — submit a Pull Request

---

## Development Setup

1. **Fork** the repository on GitHub
2. **Clone** your fork:
   ```bash
   git clone https://github.com/YOUR_USERNAME/hemocare-anemia-detector.git
   ```
3. Open the project in **Android Studio Hedgehog+**
4. Wait for Gradle sync to complete
5. Run on a device or emulator with **API 24+**

---

## Branch Strategy

| Branch | Purpose |
|---|---|
| `main` | Stable production releases only |
| `develop` | Active integration branch |
| `feature/your-feature` | New feature branches (branch from `develop`) |
| `fix/bug-description` | Bug fix branches |
| `docs/update-name` | Documentation-only changes |

**Always branch from `develop`, never from `main` directly.**

```bash
git checkout develop
git pull origin develop
git checkout -b feature/your-feature-name
```

---

## Coding Guidelines

### Java (Legacy Activities)
- Follow [Google Java Style Guide](https://google.github.io/styleguide/javaguide.html)
- All `Activity` lifecycle methods must have null-checks
- Wrap IO and TFLite operations in `try-catch` blocks
- Log meaningful messages with a `TAG` constant:
  ```java
  private static final String TAG = "CaptureActivity";
  Log.d(TAG, "Camera started successfully");
  ```

### Kotlin (Compose Screens & Data Layer)
- Follow [Kotlin Coding Conventions](https://kotlinlang.org/docs/coding-conventions.html)
- Prefer `val` over `var` wherever possible
- Use `object` for singletons (e.g., `SessionManager`)
- Composables should be **stateless** where possible — lift state to the calling Activity

### Jetpack Compose
- One `@Composable` function per file for top-level screens
- Use `MaterialTheme` tokens — avoid hardcoded colour values
- Animations should use `AnimatedContent` / `animateFloatAsState` (no raw `Thread.sleep`)

### AI / TFLite
- Never hardcode prediction results
- Always check `probabilities.length >= 2` before reading
- Handle `IOException` on model load — surface a useful error message to the user

### Commit Messages
Use [Conventional Commits](https://www.conventionalcommits.org/):

```
feat: add Room database for scan history
fix: resolve NPE in CaptureActivity when camera unavailable
docs: update README installation steps
refactor: extract brightness helper to utils class
test: add TFLite classifier unit tests
```

---

## Pull Request Process

1. Ensure your branch is up-to-date with `develop`
2. Make sure the app **builds successfully**:
   ```bash
   ./gradlew assembleDebug
   ```
3. Test on **at least one physical device** (emulators can't test the camera)
4. Write/update relevant documentation
5. Open a Pull Request against `develop` with:
   - A clear title following Conventional Commits format
   - Description of **what** changed and **why**
   - Screenshots or screen recordings for UI changes
   - Reference to any related Issues: `Closes #123`
6. Request a review from a maintainer
7. Address all review comments before merging

---

## Issue Reporting

When filing a bug report, please include:

- **Device**: Manufacturer, model, Android version
- **Steps to reproduce**: Numbered list
- **Expected behaviour**: What should have happened
- **Actual behaviour**: What actually happened
- **Logcat output**: Filter by tag `TFLiteAnemiaClassifier`, `CaptureActivity`, etc.
- **Screenshots**: If applicable

---

Thank you for contributing to HemoCare! 🙏
