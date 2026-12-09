/**
 * ==============================================================================
 * 📜 RATTLE EXPENSE TRACKER & MICRO-JOURNAL - GOOGLE APPS SCRIPT WEBHOOK TEMPLATE
 * ==============================================================================
 * 
 * 🚀 Setup Instructions (Takes 60 seconds):
 * 1. Open Google Sheets (https://sheets.new) and create a new blank sheet.
 * 2. In top menu: Click Extensions -> Apps Script.
 * 3. Delete everything in the script editor and paste this entire code.
 * 4. Click 'Deploy' (top right) -> 'New deployment'.
 * 5. Click the gear icon next to 'Select type' -> Select 'Web app'.
 * 6. Set:
 *    - Description: "Rattle Sync Webhook"
 *    - Execute as: "Me" (your email)
 *    - Who has access: "Anyone" (Essential for offline phone sync!)
 * 7. Click 'Deploy', authorize permissions if prompted.
 * 8. Copy the 'Web app URL' (ends with /exec).
 * 9. SECURITY (v2.6.1): set RATTLE_SECRET below to a long random string, then paste
 *    the URL into Rattle as:  https://script.google.com/.../exec?key=YOUR_SECRET
 *    Without it, anyone who learns the URL can write rows into your sheet.
 * 10. In Rattle App on your phone: Open Settings -> Google Sheets Sync -> Paste URL.
 *
 * UPDATING an existing script (keeps the same URL): paste this code, then
 * Deploy -> Manage deployments -> pencil (Edit) -> Version: 'New version' -> Deploy.
 * 
 * ==============================================================================
 */

// Set to a long random string (e.g. 32+ chars). Leave "" only for local testing.
var RATTLE_SECRET = "";

function isAuthorized_(e) {
  if (!RATTLE_SECRET) return true;
  var key = (e && e.parameter && e.parameter.key) || "";
  return key === RATTLE_SECRET;
}

function json_(obj) {
  return ContentService.createTextOutput(JSON.stringify(obj)).setMimeType(ContentService.MimeType.JSON);
}

// Prevent spreadsheet formula injection (=, +, -, @ prefixes run as formulas).
function safe_(v) {
  if (v === null || v === undefined) return "";
  var str = String(v);
  return /^[=+\-@\t\r]/.test(str) ? "'" + str : str;
}

function doGet(e) {
  if (!isAuthorized_(e)) return json_({ status: "error", message: "Unauthorized" });
  return ContentService.createTextOutput(JSON.stringify({
    status: "success",
    message: "Rattle Dual-Tab Webhook (Expenses + Journal) is live and ready!",
    timestamp: new Date().toISOString()
  })).setMimeType(ContentService.MimeType.JSON);
}

function doPost(e) {
  var lock = LockService.getScriptLock();
  // Wait up to 30 seconds for other write operations to finish
  if (!isAuthorized_(e)) {
    return json_({ status: "error", message: "Unauthorized" });
  }
  if (!lock.tryLock(30000)) {
    return json_({ status: "error", message: "Busy, retry later" });
  }

  try {
    if (!e || !e.postData || !e.postData.contents) {
      return json_({ status: "error", message: "Empty request body" });
    }
    var rawData = e.postData.contents;
    var data = JSON.parse(rawData);
    var entriesAdded = 0;

    // v2.7.4: edits and deletes of past entries from Rattle (row matched by Transaction ID)
    if ((data.action === "upsert" || data.action === "delete") && data.id !== undefined && data.id !== null && data.id !== "") {
      var sh = getOrCreateExpensesSheet();
      var row = findRowById_(sh, data.id);
      if (data.action === "delete") {
        if (row > 0) sh.deleteRow(row);
        return json_({ status: "success", message: row > 0 ? "Deleted" : "Not found", count: row > 0 ? 1 : 0 });
      }
      if (row > 0) sh.getRange(row, 1, 1, 7).setValues([expenseRow_(data)]);
      else sh.appendRow(expenseRow_(data));
      return json_({ status: "success", message: row > 0 ? "Updated" : "Added", count: 1 });
    }

    if (data.expenses && Array.isArray(data.expenses)) {
      var expenseSheet = getOrCreateExpensesSheet();
      for (var i = 0; i < data.expenses.length; i++) {
        appendExpenseRow(expenseSheet, data.expenses[i]);
        entriesAdded++;
      }
    }
    if (data.journal && Array.isArray(data.journal)) {
      var journalSheet = getOrCreateJournalSheet();
      for (var j = 0; j < data.journal.length; j++) {
        appendJournalRow(journalSheet, data.journal[j]);
        entriesAdded++;
      }
    }
    if (entriesAdded === 0 && data.amount !== undefined) {
      var singleExpenseSheet = getOrCreateExpensesSheet();
      appendExpenseRow(singleExpenseSheet, data);
      entriesAdded = 1;
    } else if (data.content !== undefined) {
      var singleJournalSheet = getOrCreateJournalSheet();
      appendJournalRow(singleJournalSheet, data);
      entriesAdded = 1;
    }

    return ContentService.createTextOutput(JSON.stringify({
      status: "success",
      message: "Successfully recorded " + entriesAdded + " item(s)",
      count: entriesAdded,
      timestamp: new Date().toISOString()
    })).setMimeType(ContentService.MimeType.JSON);

  } catch (error) {
    return ContentService.createTextOutput(JSON.stringify({
      status: "error",
      message: error.toString()
    })).setMimeType(ContentService.MimeType.JSON);

  } finally {
    lock.releaseLock();
  }
}

function appendExpenseRow(sheet, item) {
  var dateStr = item.date || item.createdAt || new Date().toISOString();
  var parsedDate = new Date(dateStr);
  if (isNaN(parsedDate.getTime())) parsedDate = new Date();
  var formattedDate = Utilities.formatDate(parsedDate, Session.getScriptTimeZone(), "yyyy-MM-dd");
  var formattedTime = Utilities.formatDate(parsedDate, Session.getScriptTimeZone(), "HH:mm:ss");

  var amount = parseFloat(item.amount) || 0.0;
  var category = safe_(item.category || "General");
  var wallet = safe_(item.walletName || item.wallet || "Cash");
  var note = safe_(item.note || "");
  var id = item.id ? safe_(item.id) : "";

  sheet.appendRow([formattedDate, formattedTime, amount, category, wallet, note, id]);
}

// Same columns as appendExpenseRow, as an array (used to update a row in place).
function expenseRow_(item) {
  var parsedDate = new Date(item.date || item.createdAt || new Date().toISOString());
  if (isNaN(parsedDate.getTime())) parsedDate = new Date();
  var tz = Session.getScriptTimeZone();
  return [Utilities.formatDate(parsedDate, tz, "yyyy-MM-dd"), Utilities.formatDate(parsedDate, tz, "HH:mm:ss"),
          parseFloat(item.amount) || 0.0, safe_(item.category || "General"), safe_(item.walletName || item.wallet || "Cash"),
          safe_(item.note || ""), item.id ? safe_(item.id) : ""];
}

// Row number (2..n) whose Transaction ID (column G) equals id, or -1.
function findRowById_(sheet, id) {
  var last = sheet.getLastRow();
  if (last < 2) return -1;
  var want = String(id).replace(/^'/, "");
  var vals = sheet.getRange(2, 7, last - 1, 1).getValues();
  for (var i = vals.length - 1; i >= 0; i--) {
    if (String(vals[i][0]).replace(/^'/, "") === want) return i + 2;
  }
  return -1;
}

function appendJournalRow(sheet, item) {
  var dateStr = item.date || item.timestamp || new Date().toISOString();
  var parsedDate = new Date(dateStr);
  if (isNaN(parsedDate.getTime())) parsedDate = new Date();
  var formattedDate = Utilities.formatDate(parsedDate, Session.getScriptTimeZone(), "yyyy-MM-dd");
  var formattedTime = Utilities.formatDate(parsedDate, Session.getScriptTimeZone(), "HH:mm:ss");

  var type = safe_(item.type || "JOURNAL");
  var project = (item.projectName || item.project) ? safe_(item.projectName || item.project) : "-";
  var content = safe_(item.content || "");
  var status = item.isCompleted ? "COMPLETED" : "OPEN";

  sheet.appendRow([formattedDate, formattedTime, type, project, content, status]);
}

function getOrCreateExpensesSheet() {
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  var sheet = ss.getSheetByName("Rattle Expenses");

  if (!sheet) {
    sheet = ss.insertSheet("Rattle Expenses", 0);
    var headers = [["Date", "Time", "Amount", "Category", "Wallet / Account", "Note", "Transaction ID"]];
    var headerRange = sheet.getRange(1, 1, 1, headers[0].length);
    headerRange.setValues(headers);
    headerRange.setBackground("#0B1320");
    headerRange.setFontColor("#C5A059");
    headerRange.setFontWeight("bold");
    headerRange.setFontSize(11);
    headerRange.setFontFamily("Consolas");

    sheet.setColumnWidth(1, 110);
    sheet.setColumnWidth(2, 90);
    sheet.setColumnWidth(3, 110);
    sheet.setColumnWidth(4, 140);
    sheet.setColumnWidth(5, 140);
    sheet.setColumnWidth(6, 260);
    sheet.setColumnWidth(7, 120);
    sheet.getRange(2, 3, 1000, 1).setNumberFormat("#,##0.00");
    sheet.setFrozenRows(1);
  }
  return sheet;
}

function getOrCreateJournalSheet() {
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  var sheet = ss.getSheetByName("Rattle Journal");

  if (!sheet) {
    sheet = ss.insertSheet("Rattle Journal", 1);
    var headers = [["Date", "Time", "Type", "Project", "Content / Accomplishment", "Status"]];
    var headerRange = sheet.getRange(1, 1, 1, headers[0].length);
    headerRange.setValues(headers);
    headerRange.setBackground("#0B1320");
    headerRange.setFontColor("#C5A059");
    headerRange.setFontWeight("bold");
    headerRange.setFontSize(11);
    headerRange.setFontFamily("Consolas");

    sheet.setColumnWidth(1, 110);
    sheet.setColumnWidth(2, 90);
    sheet.setColumnWidth(3, 110);
    sheet.setColumnWidth(4, 140);
    sheet.setColumnWidth(5, 320);
    sheet.setColumnWidth(6, 120);
    sheet.setFrozenRows(1);
  }
  return sheet;
}
