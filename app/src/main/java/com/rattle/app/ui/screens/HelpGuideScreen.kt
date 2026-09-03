package com.rattle.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rattle.app.ui.theme.AlertAmber
import com.rattle.app.ui.theme.BrassGold
import com.rattle.app.ui.theme.BrassGoldDark
import com.rattle.app.ui.theme.BrassGoldLight
import com.rattle.app.ui.theme.IncomeSage
import com.rattle.app.ui.theme.NavyCard
import com.rattle.app.ui.theme.NavyCardBorder
import com.rattle.app.ui.theme.NavyDeep
import com.rattle.app.ui.theme.NavySurface
import com.rattle.app.ui.theme.PaperCream

private const val GOOGLE_APPS_SCRIPT_CODE = """function doGet(e) {
  return ContentService.createTextOutput(JSON.stringify({
    status: "success",
    message: "Rattle Dual-Tab Webhook (Expenses + Journal) is live and ready!",
    timestamp: new Date().toISOString()
  })).setMimeType(ContentService.MimeType.JSON);
}

function doPost(e) {
  var lock = LockService.getScriptLock();
  lock.tryLock(30000);

  try {
    var rawData = e.postData.contents;
    var data = JSON.parse(rawData);
    var entriesAdded = 0;

    if (data.expenses && Array.isArray(data.expenses)) {
      var expenseSheet = getOrCreateExpensesSheet();
      for (var i = 0; i < data.expenses.length; i++) {
        appendExpenseRow(expenseSheet, data.expenses[i]);
        entriesAdded++;
      }
    } else if (data.journal && Array.isArray(data.journal)) {
      var journalSheet = getOrCreateJournalSheet();
      for (var j = 0; j < data.journal.length; j++) {
        appendJournalRow(journalSheet, data.journal[j]);
        entriesAdded++;
      }
    } else if (data.amount !== undefined) {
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
  var formattedDate = Utilities.formatDate(parsedDate, Session.getScriptTimeZone(), "yyyy-MM-dd");
  var formattedTime = Utilities.formatDate(parsedDate, Session.getScriptTimeZone(), "HH:mm:ss");

  var amount = parseFloat(item.amount) || 0.0;
  var category = item.category || "General";
  var wallet = item.walletName || item.wallet || "Cash";
  var note = item.note || "";
  var id = item.id ? item.id.toString() : "";

  sheet.appendRow([formattedDate, formattedTime, amount, category, wallet, note, id]);
}

function appendJournalRow(sheet, item) {
  var dateStr = item.date || item.timestamp || new Date().toISOString();
  var parsedDate = new Date(dateStr);
  var formattedDate = Utilities.formatDate(parsedDate, Session.getScriptTimeZone(), "yyyy-MM-dd");
  var formattedTime = Utilities.formatDate(parsedDate, Session.getScriptTimeZone(), "HH:mm:ss");

  var type = item.type || "JOURNAL";
  var project = item.projectName || item.project || "-";
  var content = item.content || "";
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
}"""

@Composable
fun HelpGuideScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var expandedBrand by remember { mutableStateOf<String?>("samsung") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NavyDeep)
    ) {
        // Top App Bar
        Surface(
            color = NavySurface,
            border = androidx.compose.foundation.BorderStroke(1.dp, NavyCardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = BrassGold
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Column {
                    Text(
                        text = "HELP & PHONE SETUP",
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = BrassGold,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = "Optimize background gestures & cloud sync",
                        fontSize = 11.sp,
                        color = Color(0xFF94A3B8)
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Quick Action: Share App with Friends
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = NavySurface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BrassGoldDark.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "SHARE RATTLE WITH FRIENDS",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = BrassGold
                            )
                            Text(
                                text = "Share APK or invite friends to track offline expenses.",
                                fontSize = 11.sp,
                                color = Color(0xFF94A3B8)
                            )
                        }
                        Button(
                            onClick = {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_SUBJECT,
                                        "Rattle - Ultra-Fast Offline Expense Tracker"
                                    )
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "Check out Rattle! Double-flick your wrist, voice-record, or use the quick shade tile to log expenses in 1 second. Zero ads, 100% offline-first with personal Google Sheets sync."
                                    )
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share Rattle App via"))
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrassGold,
                                contentColor = NavyDeep
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // 1. All Instant Quick-Add Trigger Methods
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = NavySurface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, NavyCardBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.AddCircle,
                                contentDescription = null,
                                tint = BrassGold,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "6 WAYS TO TRIGGER QUICK ADD",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = BrassGold,
                                letterSpacing = 1.sp
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        TriggerItem(
                            number = "1",
                            title = "Moto Double Chop / Wrist Gestures",
                            desc = "Chop phone twice downwards (Moto Edge 50 style) or twist wrist to open Quick Add instantly with rich O-Haptics."
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        TriggerItem(
                            number = "2",
                            title = "Quick Settings Shade Tile",
                            desc = "Swipe down twice from top of any screen -> tap 'Quick Add' tile to record an expense instantly."
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        TriggerItem(
                            number = "3",
                            title = "Home Screen Widget (1-Tap)",
                            desc = "Long press empty area on Home screen -> Widgets -> Rattle -> Place the 1-tap vintage gold widget."
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        TriggerItem(
                            number = "4",
                            title = "App Launcher Shortcut",
                            desc = "Long-press the Rattle icon on your home screen or app drawer -> tap '+ Log Expense'."
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        TriggerItem(
                            number = "5",
                            title = "Persistent Notification Action",
                            desc = "Swipe down status bar anytime and tap '+ Add Expense' on the silent Rattle notification."
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        TriggerItem(
                            number = "6",
                            title = "Floating Action Bubble",
                            desc = "Enable 'Floating Bubble' in Settings for an omnipresent draggable button over any active app."
                        )
                    }
                }
            }

            // 2. Brand-Specific Background Setup Guides
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = NavySurface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, NavyCardBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.PhoneAndroid,
                                contentDescription = null,
                                tint = BrassGold,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "BRAND-SPECIFIC SETUP GUIDES",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = BrassGold,
                                letterSpacing = 1.sp
                            )
                        }
                        Text(
                            text = "To guarantee 100% reliable wrist flicking even in deep sleep, follow your phone brand's setup:",
                            fontSize = 11.sp,
                            color = Color(0xFF94A3B8),
                            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                        )

                        // Samsung
                        BrandAccordion(
                            brandName = "Samsung (OneUI)",
                            isExpanded = expandedBrand == "samsung",
                            onToggle = { expandedBrand = if (expandedBrand == "samsung") null else "samsung" },
                            steps = listOf(
                                "Open Phone Settings -> Battery (or Device Care).",
                                "Tap 'Background usage limits' -> 'Never sleeping apps'.",
                                "Tap '+' at top right and add 'Rattle'.",
                                "Optional: Long press Rattle icon -> (i) App Info -> Battery -> Select 'Unrestricted'."
                            ),
                            onOpenSettings = {
                                openAppInfoSettings(context)
                            }
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        // Xiaomi / Redmi / POCO
                        BrandAccordion(
                            brandName = "Xiaomi / Redmi / POCO (MIUI / HyperOS)",
                            isExpanded = expandedBrand == "xiaomi",
                            onToggle = { expandedBrand = if (expandedBrand == "xiaomi") null else "xiaomi" },
                            steps = listOf(
                                "Long press Rattle app icon -> Tap (i) App Info.",
                                "Enable 'Autostart' toggle.",
                                "Scroll down to 'Battery Saver' -> Select 'No restrictions'.",
                                "Under 'Other permissions' -> Allow 'Display pop-up windows while running in the background'."
                            ),
                            onOpenSettings = {
                                openAppInfoSettings(context)
                            }
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        // OnePlus / OPPO / Realme (OxygenOS 15 & 16 / ColorOS)
                        BrandAccordion(
                            brandName = "OnePlus 13 (OxygenOS 16 / Trinity Engine)",
                            isExpanded = expandedBrand == "oneplus",
                            onToggle = { expandedBrand = if (expandedBrand == "oneplus") null else "oneplus" },
                            steps = listOf(
                                "Long press Rattle app icon -> Tap (i) App Info.",
                                "Tap 'Battery Usage' -> Enable 'Allow background activity' and 'Allow auto-launch'.",
                                "In App Info -> Tap 'Display over other apps' (or Special Permissions) -> Allow. This allows Moto Chop to instantly open Quick Capture over any screen.",
                                "In Recent Apps overview, tap the 3 dots on Rattle -> Tap 'Lock' (padlock icon) to keep Trinity Engine from clearing the gesture listener."
                            ),
                            onOpenSettings = {
                                openAppInfoSettings(context)
                            }
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        // Vivo / iQOO
                        BrandAccordion(
                            brandName = "Vivo / iQOO (FuntouchOS)",
                            isExpanded = expandedBrand == "vivo",
                            onToggle = { expandedBrand = if (expandedBrand == "vivo") null else "vivo" },
                            steps = listOf(
                                "Open Phone Settings -> Battery -> Background power consumption management.",
                                "Find Rattle and select 'Allow high background power consumption'.",
                                "Under Settings -> More Settings -> Applications -> Autostart -> Allow Rattle."
                            ),
                            onOpenSettings = {
                                openAppInfoSettings(context)
                            }
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        // Google Pixel & Motorola
                        BrandAccordion(
                            brandName = "Google Pixel & Motorola (Stock Android)",
                            isExpanded = expandedBrand == "pixel",
                            onToggle = { expandedBrand = if (expandedBrand == "pixel") null else "pixel" },
                            steps = listOf(
                                "Long press Rattle icon -> (i) App Info.",
                                "Tap 'App battery usage' (or Battery).",
                                "Select 'Unrestricted' instead of 'Optimized'.",
                                "Gesture detection will now work with 0 lag or drops."
                            ),
                            onOpenSettings = {
                                openAppInfoSettings(context)
                            }
                        )
                    }
                }
            }

            // 3. Google Sheets Setup Guide with 1-Tap Copy
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = NavySurface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, NavyCardBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.CloudSync,
                                contentDescription = null,
                                tint = BrassGold,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "GOOGLE SHEETS SYNC SETUP",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = BrassGold,
                                letterSpacing = 1.sp
                            )
                        }

                        Text(
                            text = "Sync your personal transactions directly to your private Google Sheet without 3rd-party servers:",
                            fontSize = 11.sp,
                            color = Color(0xFF94A3B8),
                            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                        )

                        GuideStepItem(step = "1", title = "Create a New Google Sheet", detail = "Visit sheets.new in your browser to create a blank spreadsheet.")
                        GuideStepItem(step = "2", title = "Open Apps Script Editor", detail = "In the top menu, click Extensions -> Apps Script.")
                        GuideStepItem(step = "3", title = "Paste Webhook Code", detail = "Delete placeholder code and paste the Rattle Apps Script code below.")
                        GuideStepItem(step = "4", title = "Deploy as Web App", detail = "Click Deploy (top right) -> New Deployment -> Select 'Web app'. Set 'Execute as: Me' and 'Who has access: Anyone'.")
                        GuideStepItem(step = "5", title = "Paste URL in Rattle Settings", detail = "Copy the Web App URL (ends with /exec) and paste it into Rattle Settings -> Google Sheets Sync.")

                        Spacer(modifier = Modifier.height(14.dp))

                        // 1-Tap Copy Script Button
                        Button(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clip = ClipData.newPlainText("Rattle Google Apps Script", GOOGLE_APPS_SCRIPT_CODE)
                                clipboard.setPrimaryClip(clip)
                                Toast.makeText(context, "Apps Script code copied to clipboard! 📋", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrassGold,
                                contentColor = NavyDeep
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(imageVector = Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("1-Tap Copy Google Apps Script Code", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(40.dp))
            }
        }
    }
}

@Composable
private fun TriggerItem(number: String, title: String, desc: String) {
    Surface(
        color = NavyCard,
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, NavyCardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(BrassGold.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Text(text = number, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = BrassGold)
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = PaperCream)
                Text(text = desc, fontSize = 11.sp, color = Color(0xFF94A3B8), lineHeight = 15.sp)
            }
        }
    }
}

@Composable
private fun BrandAccordion(
    brandName: String,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    steps: List<String>,
    onOpenSettings: () -> Unit
) {
    Surface(
        color = NavyCard,
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (isExpanded) BrassGoldLight else NavyCardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Smartphone,
                        contentDescription = null,
                        tint = if (isExpanded) BrassGold else PaperCream,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = brandName,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isExpanded) BrassGold else PaperCream
                    )
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = BrassGold
                )
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(modifier = Modifier.padding(top = 10.dp)) {
                    steps.forEachIndexed { idx, step ->
                        Row(modifier = Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
                            Text(
                                text = "• ",
                                color = BrassGold,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            Text(
                                text = step,
                                fontSize = 11.sp,
                                color = PaperCream,
                                lineHeight = 16.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedButton(
                        onClick = onOpenSettings,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp), tint = BrassGold)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open App Settings on this Device", fontSize = 11.sp, color = BrassGold)
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideStepItem(step: String, title: String, detail: String) {
    Row(modifier = Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(BrassGoldDark),
            contentAlignment = Alignment.Center
        ) {
            Text(text = step, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = NavyDeep)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = PaperCream)
            Text(text = detail, fontSize = 11.sp, color = Color(0xFF94A3B8), lineHeight = 15.sp)
        }
    }
}

private fun openAppInfoSettings(context: Context) {
    try {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        try {
            val fallbackIntent = Intent(Settings.ACTION_SETTINGS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(fallbackIntent)
        } catch (_: Exception) {}
    }
}
