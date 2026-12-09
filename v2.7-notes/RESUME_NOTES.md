# Rattle v2.7: where we paused (2026-12-09 ~12:35)

**Phone APK (install this):** `output/Rattle_v2.7.0_full.apk` (31.8 MB, arm64 + armv7, Android 6+, debug-signed)
sha256 in `output/SHA256SUMS.txt`; `output/version.json` ready for the in-app updater (upload APK to GitHub Release v2.7.0 + push version.json to the `v2.7` branch).

**Build:** `bash work/ext/build.sh` → `python -I work/integrate.py full` (phone) / `full --keep-x86 [--x86-32]` (emulator test build)
- `--ocr16` swaps in ML Kit OCR 17.0.0 native lib: **do not use**, it SIGSEGVs in NativePipelineImpl_close with the app's 16.0.0 Java layer (needs source rebuild).
- Wake word: LiteRT 1.4.0 (`work/ext/libs/*.jar`, `work/wake/jni`) + openWakeWord models (`work/wake/*.tflite`). Bundled phrase: **"Hey Jarvis"** (pretrained, CC BY-NC-SA). Custom model can be dropped at `files/wakeword/wakeword.tflite`. Self-test: put a 16 kHz WAV at `files/waketest.wav`, open `rattle://waketest`, read logcat tag RattleWake.
**Emulators:** `tools/avd` rattle36 (Android 16, can run arm64), m14like33 (Android 13), oreo26 (Android 8, x86 32-bit). adb root works; MSYS_NO_PATHCONV=1. A real Redmi 9A is sometimes on USB: always use `-s emulator-XXXX`.
**Test helpers:** `work/testdata/ui.py`; scratch helpers tapn.py / fill.py / pickfirst.py / render.py (session scratchpad). Disable Gboard stylus tutorial: `settings put secure stylus_handwriting_enabled 0`.

## Done & tested 2026-12-09
Unit tests 35/35. Android 16 (real arm64 code), 13 and 8: install, all Rattle+ screens, shake → Quick Add.
Monthly/year/trip/dark PDF, Excel/CSV, links, assistant, share, shortcuts, reminders + Paid, backup/restore (+wrong password, +receipts inside), weekly auto-backup keep-4, splits, trips, income, receipts, Telugu, AMOLED, OCR, wake word (0.999 vs near-miss 0.49–0.65, threshold 0.8).
Fixes today: ATM not counted as spending (reports/widget/hub/alerts/History), PDF layout/axis/KPIs, export names, Paid idempotent, backup error text, receipt dialog lost fields, receipt preview OOM, **fingerprint lock lock-out when phone has no screen lock**, mic-permission retry, build.sh silent compile failure.

## Remaining
1. Real-phone checks: reply-to-log, widget placement, wake word with a real voice, battery.
2. Custom "Hey Rattle" model training (GPU) to replace "Hey Jarvis".
3. OCR 16 KB: needs v3 source rebuild (current lib works on all shipping phones).
4. Play flavor + AAB (paused by user), privacy policy/data-safety.
5. Sheets script upsert/delete by ID; old CSV exporter injection fix; size trim.
6. Drive sync + web app (needs Google OAuth IDs); GitHub Release (needs gh + auth).
7. v2.6.2 base APK not re-tested (needs uninstall on emulator).
