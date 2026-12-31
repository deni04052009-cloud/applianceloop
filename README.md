# ApplianceLoop

> **Student Name:** `<Student Name>`  
> **Register Number:** `<Register Number>`  
> **Chest No:** `<Chest Number>`  
> **Platform:** Android (Flutter)  
> **Latest Release:** `v1.0.0` — `apk/applianceloop.apk`  
> **Status:** `Prototype`

---

## Student Details

- **Student Name:** `<Student Name>`
- **Register Number:** `<Register Number>`
- **Department / Class:** `<Department / Class>`
- **Chest Number:** `<Chest Number>`

---

## Problem Statement

Households often struggle to find appliance details quickly when an appliance stops working. Proof of purchase, warranty information, model and serial numbers, and service contact details may be stored across receipts, boxes, emails, or multiple service-provider websites.

This creates delay during an urgent failure. A user may need to search for a receipt, confirm the warranty period, identify the correct model, and then find a valid service contact while the appliance is unusable. ApplianceLoop provides one offline-first place to store appliance records and proof of purchase, so users can take the next service step without unnecessary searching.

---

## Purpose

The purpose of ApplianceLoop is to help users act quickly and confidently when a household appliance fails.

- **Find proof of purchase:** Keep receipts, invoices, and purchase documents linked to each appliance.
- **Check warranty details:** View purchase date, warranty duration, and coverage status at the point of need.
- **Identify the appliance:** Store brand, model, serial number, category, and purchase location.
- **Contact service quickly:** Display an authorized service number or nearby repair contact alongside the appliance.
- **Track service history:** Record faults, service visits, repairs, and follow-up dates for future reference.

---

## User Journey

1. **Add an appliance:** The user opens ApplianceLoop and adds an appliance name, brand, model, serial number, and category.
2. **Record purchase details:** The user enters the purchase date, price, seller, warranty period, and service contact.
3. **Attach proof of purchase:** The user adds or links a receipt, invoice, or purchase photo as proof for warranty claims.
4. **Receive or review reminders:** The app highlights an approaching warranty expiry or overdue appliance maintenance where relevant.
5. **Find the appliance after failure:** The user searches or opens the failed appliance from the dashboard and sees its important details immediately.
6. **Verify the claim:** The user reviews the purchase date, warranty status, serial/model number, and attached proof of purchase.
7. **Contact service:** The user taps the saved service phone or website to call or visit the service provider.
8. **Record the outcome:** The user logs the reported issue, service visit, repair cost, and next follow-up date for a complete service history.

This journey is designed to be completed with minimal steps, clear labels, and an accessible Material 3 interface. Appliance data and saved documents should remain available locally when a network connection is unavailable.

---

## Description

ApplianceLoop is a mobile appliance records and warranty companion for households that need to act quickly when a product fails. It helps users organize proof of purchase, warranty information, model details, service contacts, and repair history in one place. The core workflow lets a user add an appliance, save purchase evidence, open it during a failure, verify warranty and identity details, and contact service without searching through scattered files. ApplianceLoop is designed as an offline-first Flutter application with local persistence and a clear, accessible Material 3 interface. The prototype currently focuses on reliable on-device record management rather than a live multi-user backend.

---

## Outcome

- **User Impact:** Users can find purchase evidence and service details quickly instead of searching scattered records during an appliance failure.
- **Functional Deliverable:** A working Flutter prototype with appliance records, purchase details, service contacts, warranty tracking, and local persistence.
- **Quality & Reliability:** The application is verified with Flutter static analysis, widget tests, and device or emulator testing.

---

## Technology Used

| Category | Technology / Tool |
|---|---|
| **Framework & Language** | Flutter, Dart |
| **UI & Design** | Material 3 (`ThemeData`, light/dark themes, responsive layout) |
| **State Management** | `<e.g., Provider / Riverpod / ChangeNotifier>` |
| **Local Storage / DB** | `<e.g., SQLite (sqflite) / SharedPreferences / Hive>` |
| **Media & Device APIs** | `<e.g., image_picker, path_provider, notifications, location>` |
| **Testing & Quality** | `flutter_test`, `flutter analyze` |
| **Version Control** | Git, GitHub (`commit-progression-changelog-builder` workflow) |

---

## Key Features

- **<Feature 1 Name>:** `<1–2 line explanation of what it does and why it matters.>`
- **<Feature 2 Name>:** `<1–2 line explanation.>`
- **<Feature 3 Name>:** `<1–2 line explanation.>`
- **<Feature 4 Name>:** `<1–2 line explanation.>`
- **<Feature 5 Name>:** `<1–2 line explanation.>`
- **<Feature 6 Name>:** `<1–2 line explanation.>`

---

## Screenshots

<!-- Replace or add screenshots saved inside assets/screenshots/ -->

| App Shell | `<Screen 2>` | `<Screen 3>` |
| :---: | :---: | :---: |
| ![App Shell](assets/screenshots/01-app-shell.png) | `<!-- assets/screenshots/02-...png -->` | `<!-- assets/screenshots/03-...png -->` |

---

## App Icon (Optional)

To set a custom Android app icon:
1. Upload a square PNG image to `assets/icon.png` (recommended `1024×1024`).
2. Run inside `Source-Code/`:
   ```bash
   flutter pub get
   dart run flutter_launcher_icons
   ```
3. Rebuild the app/APK.

> **No image?** Just leave it — if `assets/icon.png` isn't added, the default Flutter icon stays as-is and nothing breaks.

---

## Latest Release & APK

- **Version:** `v1.0.0`
- **Build Command:** `flutter build apk --release`
- **APK File:** [`apk/`](apk/) → `apk/<AppName>.apk`
- **Changelog Entry:** See the top section of [CHANGELOG.md](CHANGELOG.md) for the latest release notes and commit progression.

---

## Project Structure

```text
.
├── Source-Code/        # Flutter application (lib/, android/, web/, test/, pubspec.yaml)
├── apk/                # Compiled release APK build output
├── assets/
│   └── screenshots/    # App screenshots embedded in README & documentation
├── .agents/            # Commit progression changelog builder skill
├── setup/              # Setup scripts (setup.ps1, setup.sh) & workflow instructions
├── CHANGELOG.md        # Two-commit progression log & release history
└── README.md           # Project overview & latest release documentation
```

---

## Getting Started (How to Run)

### Prerequisites
- Flutter SDK (latest stable)
- Android Studio / Android SDK & JDK (for Android builds)
- Git

### Run Locally
```bash
# 1. Clone the repository
git clone <your-repo-url>
cd <repo-folder>

# 2. Install Flutter dependencies
cd Source-Code
flutter pub get

# 3. Run the app
flutter run
```

### Build Release APK
```bash
cd Source-Code
flutter build apk --release
```
Copy the generated APK from `Source-Code/build/app/outputs/flutter-apk/app-release.apk` into `apk/<AppName>.apk`.

---

## Testing & Verification

| Check | Command | Result |
|---|---|---|
| Static Analysis | `flutter analyze` | `<PASS / Notes>` |
| Unit & Widget Tests | `flutter test` | `<PASS / X tests passed>` |
| Release Build | `flutter build apk --release` | `<PASS / File size>` |
| Device / Emulator Test | `flutter run` | `<Device model & notes>` |

---

## Limitations & Future Scope

- **Current Limitations:** `<e.g., Local demo data only; no live cloud backend or push notifications yet.>`
- **Future Enhancements:** `<e.g., Cloud sync, authentication, real-time notifications, analytics.>`

---

## Changelog

Every milestone is tracked using a two-commit progression workflow.  
View the full history in [CHANGELOG.md](CHANGELOG.md).

---

## Number Algorithm

1. Launch the app and open the appliance dashboard.
2. Load all locally saved appliances and their latest expiry status.
3. Search for an appliance by name, brand, model, category, or serial number; if no match is found, show an empty-state message.
4. Select **Add Appliance** to create a record or open an existing appliance to edit it.
5. Enter appliance details, purchase date, warranty duration, proof of purchase, and service contact information.
6. Validate the entered fields. If a required field is missing or a date, number, phone number, or document reference is invalid, show the specific error and return to the affected field.
7. When validation succeeds, calculate the warranty expiry date from the purchase date and warranty duration.
8. Determine the expiry status: **Active** when the expiry date is in the future, **Expiring Soon** within the configured reminder period, or **Expired** when the expiry date has passed.
9. Save the appliance record and proof document reference in local storage.
10. Update the dashboard, search index, and reminder list with the saved appliance.
11. On app launch or dashboard refresh, repeat expiry calculations and show relevant warranty reminders.
12. Open an appliance record to retrieve and verify its proof of purchase, model, serial number, warranty status, and service contact.
13. Tap the service phone number to launch the device call app, or use the saved service website if no phone number is available.
14. Record the service visit, fault, repair cost, and follow-up date if the user chooses to update service history.
15. To remove an appliance, request confirmation, delete the record and its unshared document reference, and return to the dashboard.

## Plain-Text Flowchart

```text
[App Launch]
     |
     v
[Load Local Appliance Records]
     |
     v
[Calculate and Refresh Warranty Status]
     |
     v
[Show Dashboard + Reminders]
     |
     +----------------------+----------------------+
     v                      v                      v
[Search Appliance]       [Add Appliance]       [Select Appliance]
     |                      |                      |
     v                      v                      v
[Match Found?]--------> [Enter/Edit Details] <--------|
     |                      |
     | No                   v
     v                 [Validate Fields]
[Show Empty State]            |
     |                   Valid? ----No---->
     |                    |                 [Show Error]
     |                    |                    |
     |                   Yes                   |
     |                    v                    |
     |       [Calculate Warranty Expiry]        |
     |                    |                    |
     |                    v                    |
     |       [Determine: Active /             |
     |        Expiring Soon / Expired]         |
     |                    |                    |
     |                    v                    |
     |             [Save Appliance]            |
     |                    |                    |
     |                    v                    |
     |       [Update Dashboard & Reminders] <--+
     |
     v
[Open Appliance]
     |
     v
[Retrieve Proof of Purchase + Warranty Details]
     |
     v
[Service Action]
     |
     +------------------+------------------+
     v                  v                  v
[Call Service]     [Open Website]     [Edit / Delete]
     |                  |                  |
     v                  v                  v
[Log Service Visit] [Log Service Visit] [Delete Only After Confirmation]
     |                  |
     +--------+---------+
              |
              v
     [Save History / Return to Dashboard]
```

---

## Native Technology & Demo Script

ApplianceLoop is a native Android application implemented in Kotlin and XML layouts. It uses app-local SQLite storage for appliance records and private app storage for bill and warranty-card images. It does not use web code, web views, HTML, JavaScript, or a remote web backend.

### Debug APK

- **Exact file:** `C:\Users\KPRCAS.DESKTOP-JO8VU8U\Downloads\applicanloop\greatest\apk\applianceloop.apk`
- **Repository link:** [`apk/applianceloop.apk`](apk/applianceloop.apk)
- **Size:** 960,442 bytes
- **Signature:** Verified with `apksigner`; APK Signature Scheme v2 confirmed; this is a debug-signed APK.
- **Build status:** `assembleDebug` completed successfully.

### Installation

1. Copy `applianceloop.apk` to the Android phone or keep it in the repository.
2. Enable **Install unknown apps** for the file browser or browser used to open the APK.
3. Open `applianceloop.apk` and tap **Install**.
4. If ADB is available:
   ```powershell
   adb install -r "C:\Users\KPRCAS.DESKTOP-JO8VU8U\Downloads\applicanloop\greatest\apk\applianceloop.apk"
   ```
