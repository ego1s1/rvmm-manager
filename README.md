# RVMM Manager

RVMM Manager is an Android app for browsing, installing, and updating patched APKs from release sources. It organizes installed apps, checks signing certificates for updates, and helps you find compatible builds and MicroG.

## Download

Get the APK from [GitHub Releases](https://github.com/not-ayan/rvmm-manager/releases/latest). Requires Android 8.0 or newer.

## Build

Open the project in Android Studio with Android SDK 36, or run the Gradle wrapper from the project root:

- Windows: `.\gradlew.bat :app:assembleDebug`
- macOS or Linux: `./gradlew :app:assembleDebug`

The debug APK is generated in `app/build/outputs/apk/debug/`.
