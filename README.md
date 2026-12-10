<a href="https://yeshwanthkumardomala.github.io/RattleApp/"><img src="docs/assets/cover.svg" alt="Rattle: log a spend in two seconds" width="100%"></a>

<div align="center">

# Rattle

**Fast, private expense tracking for Android: log a spend in two seconds, without opening the app.**

<a href="https://yeshwanthkumardomala.github.io/RattleApp/"><img src="https://img.shields.io/badge/%F0%9F%8C%90%20Visit%20the%20website%20%C2%B7%20try%20the%20live%20demo-10483B?style=for-the-badge" alt="Visit the Rattle website and try the live demo" height="44"></a>
&nbsp;
<a href="https://github.com/yeshwanthkumardomala/RattleApp/releases/latest"><img src="https://img.shields.io/badge/%E2%AC%87%20Download%20for%20Android-1F6B57?style=for-the-badge" alt="Download Rattle for Android" height="44"></a>

### 🌐 [yeshwanthkumardomala.github.io/RattleApp](https://yeshwanthkumardomala.github.io/RattleApp/)

[![Latest release](https://img.shields.io/github/v/release/yeshwanthkumardomala/RattleApp?label=download&color=10483B)](https://github.com/yeshwanthkumardomala/RattleApp/releases/latest)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)
![Offline first](https://img.shields.io/badge/data-on%20your%20phone-10483B)
![License](https://img.shields.io/badge/license-proprietary-b60205)

**[Website](https://yeshwanthkumardomala.github.io/RattleApp/)** · [Download the latest APK](https://github.com/yeshwanthkumardomala/RattleApp/releases/latest) · [What's new](https://github.com/yeshwanthkumardomala/RattleApp/releases) · [Build from source](#build-from-source)

</div>

---

## Why Rattle

Most expense apps fail at one moment: the second after you pay. Rattle is built around that moment. Flick your phone twice, press the volume keys, or tap a widget, and a small entry sheet opens over whatever you are doing. Type the amount, and you are done.

Everything stays on your phone. No account and no server. Sync is optional and goes to a Google Sheet that you own.

## Features

### Capture
- **Double-flick gesture.** Flick your wrist twice and Quick Entry opens over any app, and optionally with the screen off. Walking and running are filtered out.
- **Volume shortcut.** Press volume up and down together, twice (for phones without a motion sensor).
- **Offline wake word, bank SMS and UPI alerts** turned into entries automatically, with ATM withdrawals tracked as transfers rather than spending.
- **Receipts.** Share a bill photo or UPI screenshot to Rattle and the amount and merchant are read on the device.
- **Home-screen widget, Quick Settings tile, floating button and notification reply** ("120 lunch").

### Understand
- Monthly, daily and six-month trends, category breakdowns and month-over-month comparison.
- Budgets with 80 % and 100 % alerts, unusual-spend warnings and a safe daily allowance.
- Savings goals, recurring-payment detection, bill reminders with one-tap **Paid**, splits and trips.
- Monthly PDF report, plus Excel and CSV export.

### Share and sync
- **Together.** Two people share one ledger. Each phone logs under its own name. The Ledger has a *Me / Partner / Everyone* view: Everyone merges both people's entries by time, labels each one, and shows *You vs Others* totals. Partner entries never change your own budgets or reports.
- **Google Sheets and PC.** Two-way sync with your own Google Sheet, and a browser app for your PC, linked by a private Rattle ID.

### Safety
- **Updates keep your data.** Every release uses the same app id and signing key and upgrades the database in place. A safety copy is taken automatically after each update.
- **Encrypted backups** (password-protected file) and restore.
- **App lock** with fingerprint or screen lock. The ledger is hidden from screenshots and recent apps while the lock is on.

## Install

1. Download **`Rattle_vX.Y.Z.apk`** from the [latest release](https://github.com/yeshwanthkumardomala/RattleApp/releases/latest).
2. Open it and allow your browser to install apps when Android asks.
3. On Android 13 and later, permissions such as SMS, notification access and "display over other apps" may be greyed out for sideloaded apps. Open **App info → ⋮ → Allow restricted settings** once.

Each release installs over the previous one, and your entries stay as they are.

## Updates

Rattle checks for new versions by itself:

- **When you open the app** (at most once an hour) and **once a day in the background**.
- A card on Home, a line in **Settings → About & updates**, and a notification (once per version) tell you a new version is out.
- **Download and install** fetches the APK from this repository's releases and **verifies its SHA-256** against the published checksum before Android's installer opens. A damaged or swapped file is never installed.
- Nothing installs without your tap. Automatic checks can be turned off in **About & updates**.

The update channel is [`version.json`](version.json) on the `v3` branch.

## Privacy

| Data | Where it goes |
|---|---|
| Your entries, budgets, goals, receipts | Stored only on your phone |
| Bank SMS and payment notifications | Read on the phone to suggest entries; never uploaded |
| Wake word audio | Processed on the phone; never recorded or sent |
| Google Sheets sync (optional) | Your own sheet, through a script you deploy, protected by your Rattle ID |
| Update check | Reads `version.json` from GitHub; sends no personal data |

Rattle has no ads, no analytics and no account system. Full details: [Privacy Policy](https://yeshwanthkumardomala.github.io/RattleApp/privacy.html) · [Terms of Use](https://yeshwanthkumardomala.github.io/RattleApp/terms.html).

## Build from source

Requirements: JDK 21 and the Android SDK (compile SDK 36).

```bash
./gradlew :core:test            # unit tests for the pure Kotlin logic
./gradlew :app:assembleRelease  # release APK (arm64-v8a, armeabi-v7a)
./gradlew :app:assembleRelease -Pemu   # also includes x86_64 for emulators
```

Release builds are signed with the project's fixed key (`../keys/rattle-dyk.keystore`, not in this repository), so every release installs over the last one. Builds signed with any other key will not update an existing install.

## Project structure

```
core/   Pure Kotlin, no Android types: money, SMS and payment parsers, gesture and
        volume-chord detectors, shared-ledger rules, report tables, encryption. Unit-tested.
app/    The Android app (Jetpack Compose): screens, capture service, database,
        Google Sheets sync, widget, workers and the in-app updater.
version.json            In-app update channel.
google_sheets_code.js   Apps Script for Google Sheets and the PC app.
```

## Project status

Current version, release history, what still needs testing, pending work and Play Store readiness: see [STATUS.md](STATUS.md).

## Release process

1. Bump `versionCode` and `versionName` in `app/build.gradle.kts` (the version code always goes up).
2. Run the tests and build the release APK.
3. Publish a GitHub release `vX.Y.Z` with the APK attached.
4. Update `version.json` (version, download URL, SHA-256, notes) on the `v3` branch. Installed apps pick it up from there.

## License

**Proprietary. All rights reserved.** See [LICENSE](LICENSE).

- You may install and use the official app from [Releases](https://github.com/yeshwanthkumardomala/RattleApp/releases) for personal use.
- Copying, building, modifying, redistributing or any commercial use of the code, designs or assets requires **prior written permission**. Ask by opening an issue titled "Licence request" with your name, GitHub username and ID, contact e-mail and purpose.
- **Credit is always required**: "Based on Rattle by Yeshwanth Kumar Domala (DYK)", with a link to this repository.
- Forks and stars are recorded automatically with the account name and ID.

## Author

Designed and developed by **Yeshwanth Kumar Domala (DYK)**.

© 2026 Yeshwanth Kumar Domala. All rights reserved.
