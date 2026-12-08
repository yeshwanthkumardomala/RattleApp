# Rattle: Audit & v2.6.1 Upgrade (2026-12-08)

## 1. Inventory (rattle.zip, 23 files)

| File | What it is | Version |
|---|---|---|
| `Rattle_v2.6.0.apk`, `Rattle_Latest.apk`, `Rattle_Release.apk`, `rattle/Rattle.apk`, `rattle/Rattle_v2.6.0.apk` | **Same file x5** (md5 bf8351…) | **2.6.0 (code 8): latest, main file** |
| `Rattle_Release.aab` | Play bundle, debug-signed | 2.5.0 (older than the APK) |
| `Rattle.apk`, `Rattle_v2.1.apk` | Same file x2 | 2.1.0 (code 3) |
| `Rattle_v2.0.apk` | | 2.0.0 (code 2) |
| `Rattle_v1.4.apk` | Mislabelled: manifest says | 1.0 (code 1) |
| `FRAMS.apk` | A different app (`com.frams.app`) | 1.0.0 |
| `Tenerife.dmg` | macOS disk image, unrelated to Rattle | n/a |
| `docs/`, `plans/`, `HISTORY_LOG.md` | Docs (stop at v2.1) | n/a |
| `scripts/google_sheets_code.js` | Google Sheets webhook (Apps Script) | n/a |

**No source code is in the zip.** All analysis was done by decompiling the APK (jadx + apktool).

## 2. Good

- Clean Room schema with real migrations (1→5), indexes on hot columns, FK `ON DELETE RESTRICT` on wallets.
- Network security config blocks cleartext HTTP; FileProvider is not exported.
- Duplicate-transaction protection (fingerprint + external txn id), confidence scoring for parsed SMS.
- Services are correctly declared non-exported; Android 14 FGS types declared.
- Notification-listener capture of UPI apps (no SMS needed) is a solid addition.
- Backup validator (`BackupValidator`) before restore.

## 3. Flaws (severity order)

| # | Severity | Flaw | Status in v2.6.1 |
|---|---|---|---|
| 1 | **Critical** | `MIGRATION_3_4` **DROPs `activities`, `projects`, `today_sessions`**, so updating from v2.1 silently deletes all DayZero, Trace and journal data | **Fixed** (tables kept) |
| 2 | **Critical** | Release APK and AAB are **signed with the Android *Debug* key**: Play Store rejects it, and the key is not secret | **Fixed** (new 4096-bit release key, v1+v2+v3) |
| 3 | High | `allowBackup="true"`: whole ledger DB and SMS text can be pulled with adb backup or go to cloud backup | **Fixed** |
| 4 | High | SMS parser **ignores the sender**: any SMS from a normal phone number saying "debited Rs 5000" becomes a pending transaction (spoofing or forwarded messages) | **Fixed** (personal phone-number senders ignored) |
| 5 | High | Sheets webhook is deployed as "Anyone" with **no secret**: anyone with the URL can write to your sheet | **Fixed** in script (`?key=` secret) |
| 6 | High | Sheets **formula injection**: a note like `=HYPERLINK(...)` or `=IMPORTXML(...)` runs as a formula | **Fixed** in script |
| 7 | Medium | `CryptoManager` (AES-GCM, Keystore) exists but is **never called**. README says "encrypted"; DB and CSV/JSON exports are plaintext | Not fixable without source; needs SQLCipher plus encrypted export |
| 8 | Medium | OTA updater installs any `downloadUrl` from `version.json` with **no SHA-256 check**; debug signing makes this worse | Partly mitigated by #2; add a hash check in source |
| 9 | Medium | `FLAG_SECURE` was set only after the first `onPause`, so the first screen could be screenshotted | **Fixed** (set in `onCreate`) |
| 10 | Medium | Docs and README advertise DayZero, Trace, Voice wake-word and Obsidian, but **v2.6 removed them** from the DB | Docs need rewrite |
| 11 | Low | Script: `lock.tryLock()` result ignored; `expenses` and `journal` in one payload drops the journal (`else if`); an invalid date crashes it | **Fixed** |
| 12 | Low | 5 duplicate APK copies (160 MB), `v1.4` file name is actually v1.0, AAB is older than the APK | Housekeeping |
| 13 | Low | Requests `READ_SMS` and `RECEIVE_SMS`: Play only allows this for default SMS apps. The notification listener is the Play-safe path | Product decision |
| 14 | Low | `minSdk 23` / `targetSdk 34`: Play now requires target 35+ | Needs rebuild from source |

## 4. What was produced

```
Rattle/
├── output/Rattle_v2.6.1.apk                 <- patched, release-signed, verified
├── output/scripts/google_sheets_code.js     <- hardened webhook (tested with mocks)
├── keystore/rattle-release.jks              <- NEW release key (BACK IT UP)
├── keystore/KEYSTORE_PASSWORD.txt           <- its password (keep private)
├── work/jadx_v260/                          <- decompiled Java of v2.6.0
├── work/patch_v261/                         <- apktool project (smali; patches marked RATTLE-PATCH)
├── extracted/rattle/                        <- original zip contents (untouched)
└── tools/                                   <- portable JDK 21, jadx 1.5.7, apktool 3.0.3, uber-apk-signer
```

### IMPORTANT: signing change
v2.6.1 uses a new key, so Android **will not install it over v2.6.0** (which was debug-signed). You must uninstall v2.6.0 first, which wipes app data. Export a JSON backup in the app first, then restore it after installing. Every future update signed with this key will install over v2.6.1 normally. **Lose the keystore and you can never update the app again.**

### Webhook upgrade steps
1. Paste `output/scripts/google_sheets_code.js` into Apps Script and set `RATTLE_SECRET` to a long random string.
2. Deploy a new version.
3. In Rattle, set the sync URL to `https://script.google.com/.../exec?key=YOUR_SECRET`.

## 5. Recommended next upgrades (need the Kotlin source)
1. Recover the source (the README points to the GitHub repo `RattleApp`), port the fixes, then target SDK 35.
2. SQLCipher for the DB, and wire `CryptoManager` into backup export.
3. SHA-256 and signature pinning in `version.json` for OTA.
4. A Room `@AutoMigration` / schema export test so a migration can never drop data again.
5. Either restore DayZero/Trace or update the docs to match v2.6.
