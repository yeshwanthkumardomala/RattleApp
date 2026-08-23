# ⚡ Rattle — Native Offline Personal Expense Tracker

<div align="center">

```
  ____       _   _   _      
 |  _ \ __ _| |_| |_| | ___ 
 | |_) / _` | __| __| |/ _ \
 |  _ < (_| | |_| |_| |  __/
 |_| \_\__,_|\__|\__|_|\___|
```

**Ultra-Fast • 100% Offline-First • Multi-Trigger Instant Access • Zero Ads & 0 Trackers**

[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.0-blue.svg?logo=kotlin)](https://kotlinlang.org)
[![Android](https://img.shields.io/badge/Android-API%2026%20to%2034-green.svg?logo=android)](https://developer.android.com)
[![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4.svg?logo=jetpackcompose)](https://developer.android.com/jetpack/compose)
[![Room](https://img.shields.io/badge/Database-Room%202.6-orange.svg)](https://developer.android.com/training/data-storage/room)
[![License](https://img.shields.io/badge/License-Apache%202.0-yellow.svg)](LICENSE)

</div>

---

## 🧭 Overview

**Rattle** is a native, distraction-free Android personal expense tracking app designed with a vintage **Navy & Brass Gold** ledger aesthetic. Built from the ground up for instantaneous expense logging, Rattle eliminates the friction of traditional finance apps.

### 🌟 Core Design Tenets
* **⚡ 1-Second Logging**: Log expenses anywhere without unlocking or navigating complex menus.
* **🔒 100% Offline-First & Private**: Your financial data never touches third-party SaaS servers.
* **📊 Direct Google Sheets Sync**: Background sync directly from your phone to your personal Google Sheet via Google Apps Script.
* **🪶 Ultra-Lightweight**: 0.0% background battery draw with smart screen-state power pausing, and native ABI packaging filters.

---

## 🚀 6 Ways to Trigger Quick Add

Log transactions with zero latency through any of these 6 access methods:

```mermaid
graph TD
    T1[1. Wrist Double-Flick Gesture] --> QA[⚡ Quick Add Modal / Dialog]
    T2[2. Quick Settings Shade Tile] --> QA
    T3[3. Home Screen Widget] --> QA
    T4[4. App Launcher Shortcut] --> QA
    T5[5. Status Bar Action Button] --> QA
    T6[6. Floating Action Bubble] --> QA

    QA --> DB[(Local Room Database)]
    DB --> WM[WorkManager Background Sync]
    WM --> GS[Your Private Google Sheet]
```

1. **⚡ Wrist Double-Flick Gesture**:
   * Flick your wrist twice firmly (like checking your watch twice).
   * Direction-Reversal wave analysis filters out walking, running, or pocket motions.
2. **📲 Quick Settings Shade Tile**:
   * Pull down the Android notification shade from any screen/game and tap **"Quick Add"**.
3. **📌 Home Screen 1-Tap Widget**:
   * Place the vintage brass & navy gold widget on your home screen for immediate 1-tap entry.
4. **🚀 App Launcher Shortcut**:
   * Long-press the Rattle app icon on your home screen $\rightarrow$ tap **"+ Log Expense"** (or pin it to your desktop).
5. **🔔 Status Bar Quick Action**:
   * Swipe down your notification shade and tap **"+ Add Expense"** on the silent persistent notification.
6. **🔘 Floating Action Bubble**:
   * Enable the optional floating coin button that stays draggable over any active app.

---

## ✨ Features

### 🧮 1. Smart In-Line Math Evaluator
Type arithmetic expressions like `120+45*2` or `500-120` directly into the amount field. Rattle computes the exact total in real time with zero keystroke delay.

### 🎙️ 2. Voice-to-Expense Parser
Tap the microphone and say:
* *"Coffee 120 from HDFC"*
* *"Lunch 350 cash with friends"*
* *"Groceries 1200 credit card"*
Rattle intelligently extracts the amount, matching category, and target wallet.

### 📷 3. On-Device Receipt OCR Scanner
Snap a photo of any receipt. Rattle uses on-device Google ML Kit OCR to automatically detect and extract total amounts and merchant names with 0 cloud processing.

### 💼 4. Multi-Wallet & Account Tracking
Manage separate accounts (Cash, Bank, UPI, Credit Cards) with dedicated balances, custom color badges, and default account assignments.

### 🎯 5. Category Budgets & Smart Alerts
Set monthly limits per category or overall. Receive proactive notifications when reaching 80% and 100% of your budget limits.

### ☁️ 6. Private Google Sheets Sync
POSTs transaction records directly to your own Google Sheet using a lightweight Google Apps Script webhook. No middleware, no subscriptions, 100% user-owned.

### 💾 7. Export & Backup
* **CSV Export**: Standard spreadsheet format ready to share.
* **Full JSON Backup & Restore**: Complete atomic database export and import.

---

## 🛠️ Brand Setup & Battery Optimization

To ensure gesture detection works smoothly in deep sleep on various Android OEM skins:

| Phone Brand | Recommended Settings |
|---|---|
| **Samsung (OneUI)** | Settings $\rightarrow$ Battery $\rightarrow$ Background usage limits $\rightarrow$ Never sleeping apps $\rightarrow$ Add Rattle |
| **Xiaomi / Redmi / POCO** | App Info $\rightarrow$ Enable Autostart $\rightarrow$ Battery Saver: No Restrictions $\rightarrow$ Other Permissions: Display pop-up windows |
| **OnePlus / OPPO / Realme** | App Info $\rightarrow$ Battery Usage $\rightarrow$ Allow background activity & Allow auto-launch |
| **Vivo / iQOO** | Settings $\rightarrow$ Battery $\rightarrow$ High background power consumption $\rightarrow$ Allow Rattle |
| **Google Pixel / Motorola** | App Info $\rightarrow$ App Battery Usage $\rightarrow$ Select Unrestricted |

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

## 🏗️ Architecture & Tech Stack

* **Language**: Kotlin 2.0.0
* **UI**: Jetpack Compose + Material 3
* **Database**: Room Database 2.6 with Kotlin KSP
* **Async & State**: Kotlin Coroutines & StateFlow
* **Background Tasks**: Android WorkManager 2.9
* **Preferences**: Jetpack DataStore Preferences
* **OCR**: Google ML Kit Text Recognition (On-device)
* **Networking**: OkHttp 4.12
* **Architecture**: Clean MVVM + Repository Pattern

---

## 🔨 Building from Source

### Prerequisites
* JDK 17
* Android SDK 34 (Android 14)

### Clone & Build
```bash
git clone https://github.com/yeshwanthkumardomala/RattleApp.git
cd RattleApp

# Run unit tests
./gradlew test

# Build debug APK
./gradlew assembleDebug
```

---

## 📜 License

```
Copyright 2026 D.Y.K

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

    http://www.apache.org/licenses/LICENSE-2.0
```
