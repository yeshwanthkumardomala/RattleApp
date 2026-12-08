# Rattle v2.7: where we paused

## Branch `v2.7Ct` (2026-12-08, cloud session, no emulator)

Branched from `v2.7` at `36b6a2d`. `main` and `v2.7` untouched.

**Run every no-emulator test:** `bash tests/run_all.sh` (JDK 17+, Node 18+, Python 3 + `pip install openpyxl`). It downloads android.jar (API 34 and 26) into `tests/.cache` once. Last run: **ALL GREEN**.

| Suite | Result | What it proves |
|---|---|---|
| Rattle+ compiles against API 34 | ok | Whole module builds without the Windows toolchain |
| `rattle-plus/test/Tests.java` | 58/58 | Gesture detector, parsing, ATM, splits, crypto, reports, IST date ranges, Hindi/Telugu labels |
| `tests/check_exports.py` | 19/19 | CSV and Excel exports open in real readers; quoting, formula safety, numbers, Indian scripts, totals |
| `tests/sheets_script.test.js` | 14/14 | Sheets script: secret key, formula safety, **edit/delete by Transaction ID** |
| `tests/web_crypto_compat.test.js` | 5/5 | Phone files open in the PC web app and back (Unicode passwords, wrong-password errors) |
| `tests/web_merge.test.js` | 12/12 | PC web app sync rules: newest wins, deletes win, merge order does not matter |
| `tests/api_level_check.py` | 0 unguarded | Replaces the Android 8 emulator run: all 12 newer-API calls are behind `SDK_INT` checks |

**Code changes on this branch**
- `google_sheets_code.js`: handles `{action: upsert|delete, id}` from Rattle+ (was appending duplicates). **Users must redeploy the Apps Script (Deploy → Manage deployments → new version) to get it.**
- `Exporter.java`: CSV/XLSX writing moved into `writeCsv`/`writeXlsx` (same output, testable); added the "Normal" cell style.
- New: `docs/privacy.html` (Pages URL for Play), `v2.7-notes/PLAY_DATA_SAFETY.md`.

**Open decision:** the plan says sync uses Supabase; the code uses Google Drive (E2E encrypted). Branch keeps Drive.

## Still needs your PC (emulators / Android toolchain)

**Build:** `work/ext/build.sh` (Rattle+ dex) → `python -I work/integrate.py full --keep-x86` → `output/Rattle_v2.7.0_full_x86test.apk`
**Test helpers:** `work/testdata/ui.py` (dump/tap/start/log), `make_v21_db.py`, `check_migration.py` + `work/migration_fix.sql`
**Emulators:** `tools/avd` (rattle36 = Android 16, m14like33 = Android 13 with no gyro). adb root works; use MSYS_NO_PATHCONV=1.

1. Rebuild the APK from `v2.7Ct` (Exporter changed) and run the monthly PDF test on the emulator (Reports → PDF, pull `cache/plus/*.pdf`, render with pypdfium2)
2. On-device tests: reminders, backup/restore, widget, shortcuts, share, links, reply-to-log, shake (sensor injection), receipts, lock, AMOLED
3. Offline "Hey Rattle" (openWakeWord + LiteRT, needs GPU training)
4. 16 KB OCR library swap
5. Play flavor build + AAB (bundletool validate)
6. Size trim; old CSV exporter injection fix (inside the v2.6.0 base APK)
7. M14-like emulator run (Android 8 now covered by `api_level_check.py`; a real run is still nice to have)
8. Live Drive sync + web app sign-in test (needs your Google Cloud OAuth client IDs)
9. Release: version.json with sha256, GitHub Release, enable Pages, push

## Done earlier on `v2.7`
Unit tests 30/30; v2.1→v2.7 DB upgrade (fixed 2 original v2.6.0 crash bugs); hub, History, all-months, ATM detection, edit + balance recalculation; developer credit.
