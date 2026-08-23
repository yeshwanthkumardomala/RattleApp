/**
 * ==============================================================================
 * 📜 RATTLE EXPENSE TRACKER - GOOGLE APPS SCRIPT WEBHOOK TEMPLATE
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
 * 9. In Rattle App on your phone: Open Settings -> Google Sheets Sync -> Paste URL.
 * 
 * ==============================================================================
 */

function doGet(e) {
  return ContentService.createTextOutput(JSON.stringify({
    status: "success",
    message: "Rattle Expense Sync Webhook is live and ready to receive transactions!",
    timestamp: new Date().toISOString()
  })).setMimeType(ContentService.MimeType.JSON);
}

function doPost(e) {
  var lock = LockService.getScriptLock();
  // Wait up to 30 seconds for other write operations to finish
  lock.tryLock(30000);

  try {
    var rawData = e.postData.contents;
    var data = JSON.parse(rawData);
    var sheet = getOrCreateExpensesSheet();

    var entriesAdded = 0;

    if (data.expenses && Array.isArray(data.expenses)) {
      // Batch sync from background worker
      for (var i = 0; i < data.expenses.length; i++) {
        appendExpenseRow(sheet, data.expenses[i]);
        entriesAdded++;
      }
    } else if (data.amount !== undefined) {
      // Single instant transaction POST
      appendExpenseRow(sheet, data);
      entriesAdded = 1;
    }

    return ContentService.createTextOutput(JSON.stringify({
      status: "success",
      message: "Successfully recorded " + entriesAdded + " transaction(s)",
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
  
  // Format readable date and time
  var formattedDate = Utilities.formatDate(parsedDate, Session.getScriptTimeZone(), "yyyy-MM-dd");
  var formattedTime = Utilities.formatDate(parsedDate, Session.getScriptTimeZone(), "HH:mm:ss");

  var amount = parseFloat(item.amount) || 0.0;
  var category = item.category || "General";
  var wallet = item.walletName || item.wallet || "Cash";
  var note = item.note || "";
  var id = item.id ? item.id.toString() : "";

  sheet.appendRow([
    formattedDate,
    formattedTime,
    amount,
    category,
    wallet,
    note,
    id
  ]);
}

function getOrCreateExpensesSheet() {
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  var sheet = ss.getSheetByName("Rattle Expenses");

  if (!sheet) {
    sheet = ss.insertSheet("Rattle Expenses", 0);
    
    // Header row styling
    var headers = [["Date", "Time", "Amount", "Category", "Wallet / Account", "Note", "Transaction ID"]];
    var headerRange = sheet.getRange(1, 1, 1, headers[0].length);
    headerRange.setValues(headers);
    headerRange.setBackground("#0B1320");
    headerRange.setFontColor("#C5A059");
    headerRange.setFontWeight("bold");
    headerRange.setFontSize(11);
    headerRange.setFontFamily("Consolas");

    // Auto resize column widths
    sheet.setColumnWidth(1, 110); // Date
    sheet.setColumnWidth(2, 90);  // Time
    sheet.setColumnWidth(3, 110); // Amount
    sheet.setColumnWidth(4, 140); // Category
    sheet.setColumnWidth(5, 140); // Wallet
    sheet.setColumnWidth(6, 260); // Note
    sheet.setColumnWidth(7, 120); // ID

    // Format Amount column as currency
    sheet.getRange(2, 3, 1000, 1).setNumberFormat("#,##0.00");
    sheet.setFrozenRows(1);
  }

  return sheet;
}
