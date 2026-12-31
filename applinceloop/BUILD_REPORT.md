# ApplianceLoop Build Report

## Status

**NOT RUN TO COMPLETION:** Android build verification could not start because the environment initially lacked Java, Gradle, Android SDK, ADB, and a Gradle wrapper JAR.

A JDK 21 was downloaded to `C:\Tools\applianceloop-jdk21\jdk-21.0.13.1+2`. Android SDK and Gradle downloads were started but were not confirmed complete, so no build task was executed successfully.

## Required Gradle Tasks

These tasks have not been claimed as passed:

- `./gradlew clean testDebugUnitTest`
- `./gradlew lintDebug`
- `./gradlew assembleDebug`
- `apksigner verify --verbose --print-certs <APK>`

## Debug APK

No debug APK was produced or signed through a completed build. Exact APK path: **UNAVAILABLE**.

## Installation

After a successful build on a machine with Android SDK and JDK:

```powershell
adb devices
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

## Technology Verification

- Kotlin source files: present
- Android XML layouts/resources: present
- SQLite: `SQLiteOpenHelper` implementation present
- No Flutter, web view, HTML, JavaScript, or remote web backend implementation in the native project

## Device Verification

No Vivo or Android device test was run because no ADB executable or authorized device was available.
