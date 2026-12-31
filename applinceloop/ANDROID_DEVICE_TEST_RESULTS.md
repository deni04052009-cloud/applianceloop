# Android Instrumentation Test Report

## Vivo V19 / Device Status

**UNAVAILABLE:** No Android SDK, ADB executable, Java runtime, or connected authorized Vivo V19 was found in this environment. The `adb devices` command could not run because `adb` is not available on `PATH` or in the standard local locations searched.

## Test Suite Added

File: `app/src/androidTest/kotlin/dev/denison/applianceloop/ApplianceInstrumentedTest.kt`

| Test | Status | Notes |
|---|---|---|
| Blank launch check | UNAVAILABLE ON DEVICE | Espresso expects `appHeaderTitle` and the no-appliance state to be visible. Static source check shows `MainActivity` sets `activity_main`, not a blank view. |
| Add and persistence | UNAVAILABLE ON DEVICE | Disposable record: add, save, search, recreate, edit, and delete. |
| Valid PNG photo selection | UNAVAILABLE ON DEVICE | Generates a PNG and stubs `ACTION_OPEN_DOCUMENT`. |
| Invalid photo selection | UNAVAILABLE ON DEVICE | Generates a text file and stubs `ACTION_OPEN_DOCUMENT`; `PhotoStorage` must reject it. |
| Restart persistence | UNAVAILABLE ON DEVICE | Inserts disposable SQLite data and reloads from `ApplianceDatabase`. |
| Case-insensitive search / filters | UNAVAILABLE ON DEVICE | Searches a disposable appliance and exercises no-results plus reset. |
| Edit | UNAVAILABLE ON DEVICE | Loads details, edits the name, and saves. |
| Dialer | UNAVAILABLE ON DEVICE | Opens details and verifies `ACTION_DIAL`, never `CALL_PHONE`. |
| Notification denial | UNAVAILABLE ON DEVICE on Android 13+ | Presses Back on the permission prompt and verifies the app remains usable. |
| Reminder scheduling | UNAVAILABLE ON DEVICE | Enables reminders and verifies scheduled alarm keys are stored. |
| Deletion | UNAVAILABLE ON DEVICE | Confirms deletion and verifies the no-record state. |
| Backup export/recovery | UNAVAILABLE ON DEVICE | Exports, deletes disposable SQLite data, imports, and verifies recovery. |

## Suggested Execution Commands

Run only after Android SDK/ADB/Java are installed and the Vivo V19 is authorized:

```powershell
cd applinceloop
.\gradlew connectedDebugAndroidTest
```

For a single test class:

```powershell
cd applinceloop
.\gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=dev.denison.applianceloop.ApplianceInstrumentedTest
```

Before testing:

```powershell
adb devices
adb shell pm clear dev.denison.applianceloop
```

The app data-clearing command uses a disposable test package environment and should not be used on personal data unless intended.
