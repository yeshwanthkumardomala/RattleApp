# ⚡ Rattle — Private Memory, Expense Ledger & Activity Operating System

<div align="center">

```
  ____       _   _   _      
 |  _ \ __ _| |_| |_| | ___ 
 | |_) / _` | __| __| |/ _ \
 |  _ < (_| | |_| |_| |  __/
 |_| \_\__,_|\__|\__|_|\___|
```

**«Capture effortlessly. Organize automatically. Keep everything on the phone.»**

[![Version](https://img.shields.io/badge/Version-2.1.0-gold.svg)](https://github.com/yeshwanthkumardomala/RattleApp/releases/tag/v2.1.0)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.0-blue.svg?logo=kotlin)](https://kotlinlang.org)
[![Android](https://img.shields.io/badge/Android-API%2026%20to%2034-green.svg?logo=android)](https://developer.android.com)
[![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4.svg?logo=jetpackcompose)](https://developer.android.com/jetpack/compose)
[![Room](https://img.shields.io/badge/Database-Room%202.6-orange.svg)](https://developer.android.com/training/data-storage/room)
[![License](https://img.shields.io/badge/License-Apache%202.0-yellow.svg)](LICENSE)

[**Download Latest APK (v2.1.0)**](https://raw.githubusercontent.com/yeshwanthkumardomala/RattleApp/main/Rattle.apk) • [**Release Notes**](https://github.com/yeshwanthkumardomala/RattleApp/releases/tag/v2.1.0) • [**User Guide**](docs/RATTLE_USER_GUIDE.md)

</div>

---

## 🧭 Core Identity & Privacy First

**Rattle** is a 100% private, local-first personal ledger, project focus operating system, and second-brain memory vault with a signature **Vintage Navy & Brass Gold** aesthetic. Designed by **Yeshwanth Kumar**.

### 🔒 Non-Negotiable Privacy Guarantees
* **100% On-Device**: Zero mandatory cloud accounts, zero third-party databases, zero tracking analytics, zero remote AI APIs.
* **100% Offline Usable**: Full functionality with Wi-Fi and Mobile Data completely turned off.
* **Local Memory Processing**: Spoken commands and bank transaction SMS messages are parsed in-memory with strict regex heuristics and never transmitted externally.
* **Encrypted Biometric Gate**: Local hardware biometric lock (Fingerprint / Face / PIN) guards private ledger and memories.

---

## 🏛️ Master System Architecture

```mermaid
graph TB
    subgraph Triggers["⚡ Ambient Capture & Triggers"]
        Wrist["Direction-Reversal Wrist Flick"]
        Voice["Voice Wake-Word ('Hey Rattle')"]
        MultiVoice["Compound Voice Parser"]
        SMS["Bank & UPI SMS Autopilot"]
        OCR["Offline OCR Receipt Scanner"]
        Widget["1-Tap Home Widget & Shade Tile"]
    end

    subgraph Core["🧠 Core Engine & Local Database"]
        Ledger["1. Expense & Wallet Ledger"]
        DayZero["2. DayZero Focus & Streak Matrix"]
        Memory["3. Memory & Second Brain"]
        Trace["4. Project Trace & Milestones"]
    end

    subgraph SyncSecurity["🔒 Privacy, Sync & Distribution"]
        Bio["Hardware Biometric Lock (Fingerprint/PIN)"]
        Sheets["Google Sheets Webhook Sync"]
        Obsidian["Automated Obsidian Vault Sync"]
        OTA["In-App 1-Tap OTA Updates (GitHub)"]
    end

    Triggers --> Core
    Core --> SyncSecurity
```

---

## ✨ Features Breakdown

### 1. 💳 Financial Ledger & Visual Analytics (Page 1)
* **Multi-Wallet Accounts**: Create distinct wallets (*HDFC, SBI, Cash, Paytm, Savings*) with bespoke vintage color accents.
* **14-Day Spend Velocity Curve**: Embedded interactive spending chart displaying daily burn rates, weekly averages, and spend velocity.
* **Monthly Budget Pacing Meters**:
  * Real-time circular pacing gauge (spending pace vs. month progress).
  * Category budget limit bars with real-time breach alerts.
* **Offline OCR Receipt Scanner**:
  * On-device Google ML Kit receipt scanning via camera or gallery.
  * Extracts total amounts, merchant names, and dates with zero cloud dependencies.
* **Data Portability**: Full CSV and encrypted JSON local export and restore.
* **Dual-Tab Google Sheets Cloud Sync**:
  * Opt-in personal Google Apps Script webhook integration.
  * Automatically populates `Expenses` and `DayZero` tabs with a daily 8:00 PM sync reminder.

---

### 2. ⚡ Bank & UPI SMS Transaction Autopilot *(New in v2.1)*
* **100% On-Device NLP Engine (`BankSmsParser.kt`)**:
  * Parses debit & credit SMS from **HDFC, SBI, ICICI, Axis, Kotak, PNB, Canara, Bank of Baroda, IndusInd, IDFC FIRST, Google Pay, PhonePe, Paytm, CRED**, etc.
  * Automatically maps merchants to categories (Swiggy ➔ `FOOD`, Uber/Fuel ➔ `TRANSPORT`, Amazon ➔ `SHOPPING`, Airtel/Electricity ➔ `BILLS`).
* **1-Tap Notification Shade Logging (`BankNotificationHelper.kt`)**:
  * Actionable notification appears immediately after payment:
    ```
    🔔 ₹450 Paid at Swiggy (Food)
    HDFC Bank • A/c **4821 • Tap 'Log' to record
    [ ✓ Log Expense ]   [ ✏️ Edit ]   [ ✕ Dismiss ]
    ```
  * Tapping **`[ ✓ Log Expense ]`** saves the entry and matches the wallet without opening the app.
* **Detected Payments Review Inbox (`PendingTransactionsCard.kt`)**:
  * Vintage Brass Gold review banner at the top of the Transactions tab with 1-tap **`[ Log All ]`** batch approval.
* **48-Hour Historical Scanner**:
  * On-demand inbox scanner (`Settings ➔ SCAN RECENT SMS`) to import previously unlogged transactions.
* **Spam & OTP Guard**: Automatically rejects OTPs, 2FA codes, and marketing messages.

---

### 3. 🎯 DayZero — Intentions & Focus Matrix
* **Morning Intention Slate**: Begin each day with a clean slate to set your primary focus project and goal.
* **Live Focus Session Timer**: Deep-work stopwatch linked to specific projects.
* **7-Day Focus Streak & Velocity**:
  * Visual streak tracker matrix showing active building streaks.
  * Weekly velocity metric tracking total hours logged.
* **Reverse To-Do List (Accomplishment Log)**:
  * Record tasks as you complete them throughout the day with precise timestamps.
* **Evening Day-Close Routine**:
  * End-of-day review archiving completed tasks and exporting daily notes.

---

### 4. 🧠 Memory & Second Brain (Page 2)
* **Chronological Micro-Journaling**:
  * Capture dated thoughts, reflections, milestones, and voice tasks in a clean stream.
* **Automated Obsidian & Logseq Vault Sync (`ObsidianVaultExporter.kt`)**:
  * Connect your phone's Obsidian vault folder via Android Storage Access Framework (SAF).
  * Automatically generates structured daily notes at `/Daily/YYYY-MM-DD.md` with:
    * YAML Frontmatter (`date`, `streak`, `focus_hours`, `total_spend`)
    * Project wikilinks (e.g. `[[XT Plotter]]`)
    * Markdown expense tables
    * Chronological task logs
* **Universal Semantic Intent Classifier (`UniversalClassifier.kt`)**:
  * Categorizes spoken and typed input locally:

| Spoken / Typed Input | Classification | Result in Rattle |
|---|---|---|
| *"Finished motor calibration"* | `ACCOMPLISHMENT` | Recorded in Reverse To-Do under active project |
| *"Need to test the camera"* | `TASK` | Saved with interactive circular checkbox |
| *"New idea: automatic pen changing"* | `IDEA` | Stored in ideas stream |
| *"I'm working on the XT Plotter today"* | `START_SESSION` | Starts live project working timer |
| *"Spent 250 on lunch and 450 on fuel"* | `EXPENSE` | Compound parser splits into 2 distinct ledger expenses |
| *"Today I finished my robot project"* | `JOURNAL` | Saved to dated Micro-Journal |
| *"Milestone: first drawing"* | `MILESTONE` | Added to project trace timeline |

---

### 5. 🔬 Trace — Project Lifecycle & Engineering Changelog
* **Project Management**: Create hardware and software projects with status tags (*Active, In-Progress, Completed, Paused*).
* **Milestones & Time Auditing**: Track milestones and aggregate total hours spent per project.
* **Life Changelog (Commits)**: A chronological engineering commit timeline of your accomplishments.

---

### 6. 🎙️ Ambient Capture & Hardware Gestures
* **Moto Edge 50 Double Chop & Twist (`ShakeDetector.kt`)**:
  * **Moto Double Chop (Chop Twice)**: Two quick downward/forward karate-chop motions (just like Motorola Edge 50 Fusion).
  * **Moto Quick Twist**: Two rapid wrist twists to trigger quick capture.
  * **Simple Quick Shake**: Fast single-handed shake tuned for large displays like OnePlus 13.
  * **O-Haptics Feedback**: High-fidelity tactile feedback utilizing modern linear vibration motors.
  * Linear acceleration + Gyroscope sensor fusion with high-pass filtering eliminates false positives from walking or typing.
* **Low-Power Voice Wake-Word ("Hey Rattle") (`WakeWordDetector.kt`)**:
  * Background acoustic energy VAD listener triggering instant speech recording.
* **Compound Multi-Action Voice Engine (`VoiceExpenseParser.kt`)**:
  * Natural language parser supporting conjunctions: *"Spent 150 on lunch and 450 on groceries"* logs 2 distinct expenses atomically.
* **1-Tap Home Screen Widget (`RattleWidgetProvider.kt`)**: Vintage Brass Gold widget for instant capture.
* **Quick Settings Notification Shade Tile (`QuickAddTileService.kt`)**: Quick access tile from the Android status bar.
* **Floating Screen Bubble & Persistent Action Notification**: Optional always-available screen overlays.

---

### 7. 🔒 Privacy, Security & Over-The-Air Updates
* **Hardware Biometric Shield (`BiometricHelper.kt`)**:
  * Native Fingerprint and Face Unlock with device PIN fallback and customizable inactivity auto-lock timeout.
* **In-App Over-The-Air (OTA) Auto-Updater (`AppUpdateManager.kt`)**:
  * Direct GitHub manifest querying and streaming APK downloader.
  * 1-tap update installation inside the app with live download progress — zero cables or file-sharing apps needed.
* **OEM Battery Optimization Guides (`HelpGuideScreen.kt`)**:
  * Built-in configuration guide with 1-tap system shortcuts for Xiaomi, OnePlus, Samsung, Realme, Oppo, and Vivo.

---

## 📊 Google Sheets Webhook Setup

1. Open [sheets.new](https://sheets.new) in your browser.
2. Go to **Extensions** $\rightarrow$ **Apps Script**.
3. Paste the contents of [`scripts/google_sheets_code.js`](scripts/google_sheets_code.js).
4. Click **Deploy** $\rightarrow$ **New deployment** $\rightarrow$ select **Web app**.
5. Set:
   * **Execute as**: `Me`
   * **Who has access**: `Anyone`
6. Copy the **Web app URL** and paste it into Rattle: **Settings** $\rightarrow$ **Google Sheets Sync**.

---

## 🔨 Building & Testing from Source

```bash
git clone https://github.com/yeshwanthkumardomala/RattleApp.git
cd RattleApp

# Run unit tests
./gradlew test

# Assemble release-ready debug APK
./gradlew assembleDebug
```

---

## 📜 License & Developer

Developed with ❤️ by **Yeshwanth Kumar** ([@yeshwanthkumardomala](https://github.com/yeshwanthkumardomala)).

```
Copyright 2026 Yeshwanth Kumar

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

    http://www.apache.org/licenses/LICENSE-2.0
```
