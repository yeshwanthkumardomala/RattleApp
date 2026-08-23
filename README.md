# ⚡ Rattle — Private Memory, Activity Logger & Offline Ledger

<div align="center">

```
  ____       _   _   _      
 |  _ \ __ _| |_| |_| | ___ 
 | |_) / _` | __| __| |/ _ \
 |  _ < (_| | |_| |_| |  __/
 |_| \_\__,_|\__|\__|_|\___|
```

**«Capture effortlessly. Organize automatically. Keep everything on the phone.»**

[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.0-blue.svg?logo=kotlin)](https://kotlinlang.org)
[![Android](https://img.shields.io/badge/Android-API%2026%20to%2034-green.svg?logo=android)](https://developer.android.com)
[![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4.svg?logo=jetpackcompose)](https://developer.android.com/jetpack/compose)
[![Room](https://img.shields.io/badge/Database-Room%202.6-orange.svg)](https://developer.android.com/training/data-storage/room)
[![License](https://img.shields.io/badge/License-Apache%202.0-yellow.svg)](LICENSE)

</div>

---

## 🧭 Core Identity & Privacy First

**Rattle** is a private, local-first personal memory, project trace, and activity logger with a vintage **Navy & Brass Gold** aesthetic. 

### 🔒 Non-Negotiable Privacy Guarantees
* **100% On-Device**: Zero mandatory cloud accounts, zero third-party databases, zero tracking analytics, zero remote AI APIs.
* **Completely Usable Offline**: Functions fully with Wi-Fi and Cellular Data turned off.
* **Temporary Voice Processing**: Voice commands are processed locally and discarded immediately.
* **Explicit User Control**: Backups and sync are strictly opt-in and user-directed.

---

## 🏛️ Master System Architecture

```
RATTLE
│
├── 1. DAYZERO
│   ├── Clean Morning Slate ("Good morning. What are you working on?")
│   ├── Today Session (Live Project Timer: "XT Plotter ● Working 00:42:18")
│   ├── Universal Capture (Voice & Text local semantic classifier)
│   ├── Reverse To-Do ("What did you accomplish?")
│   └── Close Day (Evening review & workspace archive)
│
├── 2. TRACE
│   ├── Project Timelines (Milestones, stage progression & status)
│   └── Life Changelog ("Git commits for your real life")
│
├── 3. MEMORY
│   ├── Universal Local Search (Offline query across all history)
│   ├── Micro-Journal (Dated thoughts & checkable voice tasks)
│   ├── Offline Expense Ledger (Multi-wallets & budgets)
│   └── 1-Tap Markdown Export (.md notes backup)
│
└── 4. SETTINGS & TRIGGERS
    ├── Low-Power Voice Wake-Word ("Hey Rattle" with 0% idle CPU)
    ├── Daily 8:00 PM Sync Notification (1-tap "Accept & Sync")
    └── Multi-Channel Triggers (Widget, Quick Tile, Bubble, Shortcuts)
```

---

## 🚀 6 Multi-Channel Capture Triggers

1. **🎙️ Voice Wake-Word ("Hey Rattle")**:
   * Uses low-power acoustic energy gating (VAD) on native `AudioRecord` (16kHz PCM).
   * Conversational threshold activates on-device recognition with zero cloud footprint.
   * Single-shot (*"Hey Rattle, spent 250 on lunch"*) or two-step (*"Hey Rattle"* $\rightarrow$ haptic tick $\rightarrow$ *"Listening..."*).
2. **📲 Quick Settings Shade Tile**:
   * Pull down the Android notification shade from any app/screen $\rightarrow$ tap **"Quick Add"**.
3. **📌 Home Screen 1-Tap Widget**:
   * Vintage navy & brass gold home screen widget for 1-tap capture.
4. **🚀 App Launcher Shortcut**:
   * Long-press the Rattle app icon $\rightarrow$ tap **"+ Log Expense"** (or pin it to your home screen).
5. **🔔 Status Bar Quick Action**:
   * Persistent notification with 1-tap **"+ Add Expense"** action.
6. **🔘 Floating Action Bubble**:
   * Optional draggable coin overlay button over active apps.

---

## 🧠 Local Intelligence & Universal Capture

Rattle classifies spoken and typed natural language locally:

| Spoken / Typed Input | Classification | Result in Rattle |
|---|---|---|
| *"Finished motor calibration"* | `ACCOMPLISHMENT` | Recorded in Reverse To-Do under active project |
| *"Need to test the camera"* | `TASK` | Saved with interactive circular checkbox |
| *"New idea: automatic pen changing"* | `IDEA` | Stored in ideas stream |
| *"I'm working on the XT Plotter today"* | `START_SESSION` | Starts live project working timer |
| *"Bought new stepper motor for 450"* | `EXPENSE` | Logged into offline Expense Ledger |
| *"Today I finished my robot project"* | `JOURNAL` | Saved to dated Micro-Journal |
| *"Milestone: first drawing"* | `MILESTONE` | Added to project trace timeline |

---

## ⏰ Daily Evening 8:00 PM Sync & Google Sheets

* At **8:00 PM** daily, Rattle posts a notification: `Evening Ledger Sync • 8:00 PM ⚡`.
* Tapping **`[Accept & Sync]`** automatically updates both tabs in your private Google Sheet:
  * **`Rattle Expenses`** (Transactions ledger)
  * **`Rattle Journal`** (Accomplishments, thoughts, and tasks)

---

## 📊 Google Sheets Webhook Setup

1. Open [sheets.new](https://sheets.new) in your browser.
2. In the top menu: Click **Extensions** $\rightarrow$ **Apps Script**.
3. Copy and paste the entire script from [`google_sheets_code.js`](google_sheets_code.js).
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

# Run automated tests
./gradlew test

# Assemble release-ready debug APK
./gradlew assembleDebug
```

---

## 📜 License

```
Copyright 2026 Yeshwanth Kumar

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

    http://www.apache.org/licenses/LICENSE-2.0
```
