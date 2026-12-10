# Rattle 3

Personal expense tracker for Android (Kotlin + Jetpack Compose). Rebuilt from scratch in v3.

- `core/` – pure Kotlin logic (money, parsers, shake detector, reports tables, encryption). Reusable for a future PC version. `./gradlew :core:test`
- `app/` – the Android app. `./gradlew :app:assembleRelease` (add `-Pemu` to include x86_64 for emulators).
- `version.json` – in-app update channel. `google_sheets_code.js` – Apps Script for Google Sheets sync.

Signing uses the project's fixed key (`../keys/rattle-dyk.keystore`, not in git) so every release installs over the previous one.

Developed by Yeshwanth Kumar Domala (DYK). © 2026. All rights reserved.
