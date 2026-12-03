# CalculatorCNC

Android app built with Kotlin and Jetpack Compose.

Open the repository root in Android Studio and sync Gradle. Use JDK 17 or 21
for Gradle and install Android SDK Platform 35.

Build the debug APK:

- Windows: `gradlew.bat assembleDebug`
- Linux or macOS: `./gradlew assembleDebug`

Run unit tests with the `testDebugUnitTest` Gradle task.

In GitHub Codespaces, the dev container installs the Android command-line
tools. Before the first build, run `sdkmanager --licenses` and install the
SDK packages with `sdkmanager "platform-tools" "platforms;android-35" "build-tools;34.0.0"`.
