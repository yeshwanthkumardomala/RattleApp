# Rattle v2.7: where we paused (2026-12-08)

**Next step:** monthly PDF test on the emulator (Reports → PDF, pull `cache/plus/*.pdf`, render pages with `tools/pylibs` pypdfium2).

**Build:** `work/ext/build.sh` (Rattle+ dex) → `python -I work/integrate.py full --keep-x86` → `output/Rattle_v2.7.0_full_x86test.apk`
**Test helpers:** `work/testdata/ui.py` (dump/tap/start/log), `make_v21_db.py`, `check_migration.py` + `work/migration_fix.sql`
**Emulators:** `tools/avd` (rattle36 = Android 16, m14like33 = Android 13 with no gyro). adb root works; use MSYS_NO_PATHCONV=1.
**Pushed:** branch `v2.7` (first WIP commit). main untouched.

## Done & tested
Unit tests 30/30; v2.1→v2.7 DB upgrade (fixed 2 original v2.6.0 crash bugs); hub, History, all-months, ATM detection, edit + balance recalculation; developer credit.

## Remaining
1. Test: PDFs/Excel/CSV, reminders, backup/restore, widget, shortcuts, share, links, reply-to-log, shake (sensor injection), splits/income/trips/receipts, lock, AMOLED, Hindi/Telugu
2. Offline "Hey Rattle" (openWakeWord + LiteRT)
3. 16 KB OCR library swap
4. Play flavor build + AAB
5. Sheets script: handle `action` upsert/delete by ID
6. Privacy policy + data-safety docs
7. Size trim; old CSV exporter injection fix
8. M14-like + Android 8 emulator runs
9. Drive sync + web app test (needs user's Google Cloud OAuth IDs)
10. Release: version.json with sha256, GitHub Release, enable Pages (v2.7 /docs), push
