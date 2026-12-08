# Rattle v2.7.0: Master List (base: v2.6.0 only)

**Build method:** patch the v2.6.0 APK; new features live in an injected Java module ("Rattle+") with its own database file, so the original data stays safe.
**Outputs:** Full APK (GitHub/sideload) + Play AAB/APK (Play-ready, not uploaded). Automatic debug signing (no keystore to manage).
**Target phones:** any Android 8–16, specifically tested for **Moto Edge** and **Samsung Galaxy M14** (One UI, Exynos 1330, likely no gyroscope).

## A. Security & fixes
1. ✅ Keep DayZero/Trace/Journal tables on upgrade (done in 2.6.1)
2. ✅ No phone/cloud backup leaks (allowBackup off), screenshot block from launch (done)
3. ✅ Ignore "bank" SMS from normal phone numbers, for incoming SMS and "scan recent SMS"
4. ✅ Safer updates: SHA-256 check before install; updates come from your repo (`v2.7` branch); fix the missing install permission that breaks the current updater
5. ✅ Notification reader only reads payment apps (GPay, PhonePe, Paytm, banks)
6. ✅ Remove Sheets server reply from system log; auto-clean old export files; CSV formula-injection safe
7. ✅ Floating bubble: clear permission explanation, works without it
8. ✅ Local crash log you can share
9. ✅ Hardened Google Sheets script (secret key, formula-safe; done)
10. ✅ Smaller app (drop unused languages/ABIs) ~31 MB → ~20–24 MB

## B. Google Play requirements (Play build)
11. ✅ Target Android 16 (SDK 36), Android 15/16 behaviour fixes (boot-start rules, edge-to-edge)
12. ✅ 16 KB page-size compliant OCR library (or Play build without bundled OCR if no compatible lib)
13. ✅ No SMS permissions (UPI notifications instead), no self-updater
14. ✅ Disclosure screen for notification access; privacy policy + Data-safety docs
15. ✅ AAB file (validated). A release key is needed only on the day you upload

## C. Shake & voice (any phone)
16. ✅ New shake detector: double wrist flick (default), works with screen on + lock screen
17. ✅ Accelerometer-only mode for phones without a gyroscope (**Samsung M14**)
18. ✅ Pocket guard, cooldown, vibration, lower battery use; Moto chop/twist kept with a Moto Actions clash warning
19. ✅ Shake test & tuning screen (live strength meter)
20. ✅ Edge-light glow + vibration when a gesture is caught
21. ✅ Offline **"Hey Rattle"** wake word (openWakeWord, ~1–2 MB model, trained on your GPU) → then "120 lunch" is logged. Modes: Screen on (default) / While charging / Always. Fallback: a pretrained phrase if custom training fails
22. ✅ Battery guides with one-tap links: Samsung, Xiaomi, Oppo, Vivo, Realme, OnePlus, Moto, Pixel

## D. Shortcuts (all phones)
23. ✅ Long-press icon: Quick add · Scan receipt · Voice add · Monthly report
24. ✅ Share to Rattle (text or payment screenshot → parsed)
25. ✅ `rattle://add` link (NFC sticker, Tasker, Samsung Routines, Moto/Google routines)
26. ✅ Reply-to-log from the notification ("120 lunch")
27. ✅ Optional: hold power button → Rattle (assistant app)
28. ✅ Existing kept: Quick tile, widget, bubble, notification

## E. Old data, reports & money tools ("Rattle+" screens)
29. ✅ History: any month, search & filters (amount, merchant, category, wallet, dates)
30. ✅ Edit or delete any past entry; wallet balances recalculated
31. ✅ Monthly PDF with graphs (category donut, daily bars, wallets, budget vs actual, full table, receipt thumbnails); light/dark PDF
32. ✅ Auto monthly PDF on the 1st + notification
33. ✅ Year-end PDF (12-month trend, top categories/merchants, biggest spends)
34. ✅ Exports: CSV + Excel (.xlsx)
35. ✅ Receipt photo attached to each expense
36. ✅ Bill & subscription reminders (1-tap Paid → log)
37. ✅ Recurring-payment detection → offer reminder
38. ✅ Smart alerts (80% budget used, unusual spend)
39. ✅ Income & savings (salary/refunds, net savings per month)
40. ✅ Split with friends (who owes you + WhatsApp message)
41. ✅ Trip/event tags + trip PDF
42. ✅ ATM withdrawal → Cash wallet transfer (not counted as spending)
43. ✅ Fingerprint lock for Rattle+ screens
44. ✅ AMOLED dark theme for new screens
45. ✅ Hindi & Telugu for new screens and PDFs
46. ✅ Legacy v2.1 journal/Trace data: view and export
47. ✅ Home widget: today / month / budget left + "+"

## F. Backup, sync, PC
48. ✅ Password-encrypted backup & restore (works on a new phone)
49. ✅ Weekly auto-backup to a chosen folder (keep last 4)
50. ✅ **Account login + multi-device sync** (Supabase free tier): phones and PC share one account's data
51. ✅ **PC version**: a web app on **GitHub Pages**, installable on Windows. Login, ledger, add/edit, charts, monthly PDF
52. ✅ Google Sheets: edits/deletes update the sheet row too

## G. Not in v2.7 (need the original source code; planned for a v3 rebuild)
- ⏸ Full database encryption (SQLCipher). Backups and sync are encrypted/secured instead
- ⏸ Full DayZero/Trace tabs back in the main app (old data is viewable via #46)
- ⏸ Redesign of the existing Ledger/Insights screens, and a dark mode for them
- ⏸ Sheet → app two-way sync (replaced by account sync #50)

## H. Testing
- Unit tests: shake detector (with and without gyro), parsers, encryption, PDF data
- Emulators: Android 8, 13 (M14-like, no gyro), 16. Install both builds; shake/voice injection; all shortcuts; PDF render check
- Upgrade test: v2.1 data → v2.7 (no data lost); sync test: 2 devices + web app on one account
- Play checks: permissions, 16 KB, bundletool validate
- Real phones via USB if connected (Moto Edge, Samsung M14)

## I. Delivery
- `Rattle\output`: Full APK, Play AAB + APK, checksums, changelog, test report
- GitHub: `v2.7` branch + Release with APK; `main` untouched; GitHub Pages site for the PC version
- Things you'll do once: create a free Supabase project (or let me log in via the Supabase connector), and `gh auth login` for the Release/Pages
- Existing phones: back up in the app → uninstall → install v2.7 → restore (the original signing key isn't on this PC)
