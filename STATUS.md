# Rattle: project status

_Last updated: 10 December 2026 · Current release: **3.8.0** (version code 115)_

Website: https://yeshwanthkumardomala.github.io/RattleApp/ · Latest APK: [Releases](https://github.com/yeshwanthkumardomala/RattleApp/releases/latest)

## Where things stand

Rattle 3 is a full rebuild in Kotlin and Jetpack Compose. It is distributed as an APK from GitHub Releases and updates itself from [`version.json`](version.json) on the `v3` branch. Every release uses the same app id (`com.dyk.rattle`) and signing key, so it installs over the previous one and keeps the user's data. `main` always mirrors `v3`.

## Release history (3.x)

| Version | Highlights |
|---|---|
| 3.0.0 | Rebuild from scratch: ledger, insights, plan, quick entry, shake, SMS detection, PDF, budgets, backup |
| 3.1.0 | PC app through Google Sheets, two-way sync, screen-off wake-up |
| 3.2.0 | Favourites, savings goals, recurring detection, 6-month trend |
| 3.2.1 | Lower battery use: batched screen-off shake, quieter wake word, hourly sync |
| 3.3.0 | Volume-key shortcut using an accessibility service. **Blocked by Play Protect, do not use** |
| 3.3.1 | Accessibility service removed |
| 3.4.0 | Together (shared ledger), automatic safety copy of the database after each update |
| 3.4.1 | Volume up + down twice, through a silent media session (no accessibility) |
| 3.4.2 | Ledger "Me / partner / Everyone" merged view |
| 3.4.3 | Update prompts on Home, in Settings and as a daily notification |
| 3.4.4 | Updater always installs the newest release (GitHub API, re-check before download) |
| 3.4.5 | Privacy Policy and Terms of Use, linked in the app |
| 3.5.0 | 10 PM nightly check-in: summary notification, sheet sync, encrypted automatic backups |
| 3.6.0 | Built-in calculator with history and "log as expense" |
| 3.7.0 | Intro tour, colour themes and app icons, reports for any dates (PDF with graphs, or CSV) |
| 3.8.0 | Encrypted nightly backups to Google Drive (through the user's own sheet script), Android automatic Google backup |

## Verified vs not yet verified

**Verified on the Android 16 emulator:** data kept across upgrades (database v3→v4), in-app update from an older version straight to the newest, Together screen and merged ledger, volume shortcut (screen on), Insights trend, screen-off shake (wake-lock fallback).

**Needs a real phone:**
- Battery drain after 3.2.1
- Wake word after the silence gate
- Batched screen-off shake (emulators have no wake-up sensor)
- 10 PM alarm and automatic backup files (3.5.0)
- Calculator, intro tour, themes, app-icon switch and date-range reports (3.6.0–3.7.0)
- Drive backups through the updated sheet script, and Android auto backup restore (3.8.0)
- Together between two phones through a real Google Sheet

## Pending work

- Hindi and Telugu translations
- Import of entries from the older v2.7 app (its database may still be on the phone)
- Custom "Hey Rattle" wake word to replace the pretrained "Hey Jarvis" model (needs GPU training; see Play notes below)
- Ideas list: UPI payback from splits, month-end forecast, hide amounts, merchant auto-categorisation, duplicate warning, wallet balances, tax helper, warranty locker

## Play Store readiness (not started)

The GitHub build cannot go to Play as it is. A separate `play` build flavour is needed:

1. **New upload key and Play App Signing.** Current releases use a debug certificate, which Play rejects.
2. **Remove the self-updater** and `REQUEST_INSTALL_PACKAGES`. Play forbids updating outside Play.
3. **Remove** `USE_FULL_SCREEN_INTENT` and the battery-optimisation exemption request.
4. **Bank SMS** (`RECEIVE_SMS`): needs a Permissions Declaration. Plan: launch without it and add it later.
5. **Wake word:** "Jarvis" is a third-party trademark and the bundled model is CC BY-NC-SA. Train "Hey Rattle" first, or leave the wake word out of the Play build.
6. **Declarations:** foreground service types (special use, microphone), exact alarm, data safety, financial features, content rating, target audience 18+, no ads.
7. **Build an `.aab`** with `./gradlew bundlePlayRelease`.
8. **Account:** $25 developer account. New personal accounts need a closed test with 12+ testers for 14 days.
9. **Listing:** name (for example "Rattle: Expense Tracker"), descriptions, 512×512 icon, 1024×500 feature graphic, 4–8 screenshots. Privacy policy URL is ready.
10. **Existing GitHub users** must back up, uninstall and restore, because the Play key differs.

## Release process (GitHub)

1. Bump `versionCode` and `versionName` in `app/build.gradle.kts`.
2. `./gradlew :core:test :app:assembleRelease`
3. Publish a GitHub release `vX.Y.Z` with `Rattle_vX.Y.Z.apk`.
4. Update `version.json` (version, download URL, SHA-256, notes) on `v3`, then bring `main` in line with `v3`.
