# ⚡ Rattle — User Onboarding & Setup Guide

Welcome to **Rattle**, an ultra-fast, native, offline-first personal expense tracker designed with a vintage **Navy & Brass Gold** aesthetic.

---

## 🌟 6 Ways to Trigger Quick Entry (Log Expense in 1 Second)

You don't need to navigate through menus to record expenses. Choose the trigger method that fits your workflow:

1. **⚡ Wrist Double-Flick Gesture (Default)**:
   * Hold your phone naturally and flick your wrist twice firmly (like double-checking your watch).
   * Direction-Reversal wave detection engine filters out walking, running, or pocket motions.
2. **📲 Quick Settings Shade Tile**:
   * Swipe down twice from the top of your screen to open Android Quick Settings.
   * Tap the **"Quick Add"** tile to pop up the transaction entry card over whatever app is active.
3. **📌 Home Screen Widget (1-Tap Entry)**:
   * Long-press an empty space on your home screen $\rightarrow$ **Widgets** $\rightarrow$ **Rattle**.
   * Drag the vintage brass gold widget to your home screen for instant 1-tap logging.
4. **🚀 App Launcher Shortcut**:
   * Long-press the Rattle app icon on your home screen or app drawer $\rightarrow$ tap **"+ Log Expense"**.
   * Drag this shortcut directly to your home screen to create a dedicated button.
5. **🔔 Status Bar Quick Action**:
   * Swipe down your notification shade and tap **"+ Add Expense"** on the silent Rattle notification.
6. **🔘 Floating Action Bubble (Omnipresent)**:
   * In Rattle Settings, turn on **"Floating Quick Button"**.
   * A draggable coin emblem will float over games, browsers, and social apps for immediate 1-tap entry.

---

## 🛠️ Phone Brand Setup Guide (Fix Aggressive Battery Killers)

Modern Android phones (especially Samsung, Xiaomi, OnePlus, Vivo) aggressively kill background services to save battery. To ensure wrist flick gestures and background sync work 100% reliably in deep sleep:

### 📱 Samsung (OneUI)
1. Open **Settings** $\rightarrow$ **Battery & Device Care** $\rightarrow$ **Battery**.
2. Tap **Background usage limits** $\rightarrow$ **Never sleeping apps**.
3. Tap **+** at top right and select **Rattle**.
4. *(Optional)* Long-press Rattle icon $\rightarrow$ **(i) App Info** $\rightarrow$ **Battery** $\rightarrow$ select **Unrestricted**.

### 📱 Xiaomi / Redmi / POCO (MIUI / HyperOS)
1. Long-press the Rattle app icon $\rightarrow$ tap **(i) App Info**.
2. Enable the **Autostart** toggle.
3. Scroll to **Battery Saver** $\rightarrow$ select **No Restrictions**.
4. Tap **Other Permissions** $\rightarrow$ allow **Display pop-up windows while running in the background**.

### 📱 OnePlus / OPPO / Realme (OxygenOS / ColorOS)
1. Long-press the Rattle app icon $\rightarrow$ tap **(i) App Info**.
2. Tap **Battery Usage** $\rightarrow$ enable **Allow background activity** and **Allow auto-launch**.
3. In recent apps overview, lock Rattle (padlock icon) to keep it in memory.

### 📱 Vivo / iQOO (FuntouchOS)
1. Open **Settings** $\rightarrow$ **Battery** $\rightarrow$ **Background power consumption management**.
2. Locate **Rattle** $\rightarrow$ select **Allow high background power consumption**.
3. Go to **Settings** $\rightarrow$ **More Settings** $\rightarrow$ **Applications** $\rightarrow$ **Autostart** $\rightarrow$ allow **Rattle**.

### 📱 Google Pixel & Motorola (Stock Android)
1. Long-press Rattle icon $\rightarrow$ **(i) App Info** $\rightarrow$ **App battery usage**.
2. Change from *Optimized* to **Unrestricted**.

---

## 📊 Google Sheets Sync Setup (100% Private, 0 External Servers)

Rattle syncs directly from your phone to your private Google Sheet via Google Apps Script:

### 1. Create Spreadsheet
* Go to [sheets.new](https://sheets.new) in your browser.
* Name it **"Personal Finances - Rattle"**.

### 2. Open Apps Script Editor
* In the top menu: Click **Extensions** $\rightarrow$ **Apps Script**.

### 3. Paste Webhook Script
* Delete everything in the script editor and paste the code from [`google_sheets_code.js`](google_sheets_code.js) (or tap **"1-Tap Copy Apps Script Code"** in the in-app Help Guide).

### 4. Deploy as Web App
1. Click **Deploy** (top right) $\rightarrow$ **New deployment**.
2. Click the gear icon next to *Select type* $\rightarrow$ select **Web app**.
3. Set:
   * **Description**: `Rattle Expense Webhook`
   * **Execute as**: `Me (your email)`
   * **Who has access**: `Anyone` *(Crucial for phone webhook delivery)*
4. Click **Deploy** and authorize permissions with your Google account.
5. Copy the **Web app URL** (ends in `/exec`).

### 5. Link in Rattle
* Open Rattle on your phone $\rightarrow$ **Settings** $\rightarrow$ **Google Sheets Sync**.
* Paste your Web App URL and tap **"Sync Now"**!

---

## 💡 Quick Entry Pro-Tips

* **In-Line Math**: Type `120+45*2` or `500-120` directly in the amount box — Rattle calculates the result in real-time.
* **Voice Recording**: Tap the **Mic** icon and say `"Coffee 120 from HDFC"` or `"Lunch 350 cash"`. Rattle extracts amount, category, and wallet automatically.
* **Receipt Scanner**: Tap the **Camera** icon to snap receipts and auto-extract totals using on-device ML Kit OCR.
* **Multiple Wallets**: Create custom accounts (Cash, Bank, Credit Card, UPI) with individual spending tracking.
* **Budgets & Alerts**: Set monthly spending limits per category or overall to receive warnings at 80% and 100% threshold.

---

Enjoy fast, private, distraction-free expense tracking with **Rattle**! 🥂
