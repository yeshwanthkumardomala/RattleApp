package com.dyk.rattle.ui.settings

import androidx.compose.foundation.background
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.dyk.rattle.BuildConfig
import com.dyk.rattle.capture.Perms
import com.dyk.rattle.data.Prefs
import com.dyk.rattle.ui.AppActions
import com.dyk.rattle.ui.Sub
import com.dyk.rattle.ui.kit.Group
import com.dyk.rattle.ui.kit.NavRow
import com.dyk.rattle.ui.theme.Space

@Composable
fun SettingsScreen(pad: PaddingValues, app: AppActions) {
    val s by Prefs.state.collectAsState()
    val ctx = LocalContext.current

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars).verticalScroll(rememberScrollState())
        .padding(bottom = pad.calculateBottomPadding() + Space.xl)) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(horizontal = Space.page, vertical = Space.l))

        Group("Capture") {
            NavRow("Shake to add", if (s.shakeOn) "On · flick twice to open Quick entry" else "Off", Icons.Rounded.Vibration, onClick = { app.go(Sub.CAPTURE) })
            Divider()
            NavRow("Bank SMS", if (s.smsOn && Perms.hasSms(ctx)) "On · payments appear in Detected payments" else "Off", Icons.Rounded.Sms, onClick = { app.go(Sub.CAPTURE) })
            Divider()
            NavRow("Payment app alerts", if (s.notifOn && Perms.listenerOn(ctx)) "On · GPay, PhonePe, Paytm, bank apps" else "Off", Icons.Rounded.Notifications, onClick = { app.go(Sub.CAPTURE) })
        }

        Group("Money") {
            NavRow("Wallets", "Cash, UPI, bank accounts, cards", Icons.Rounded.AccountBalanceWallet, onClick = { app.go(Sub.WALLETS) })
            Divider()
            NavRow("Categories", "Rename, recolour, add your own", Icons.Rounded.Sell, onClick = { app.go(Sub.CATEGORIES) })
            Divider()
            NavRow("Budgets", "Monthly limit overall and per category", Icons.Rounded.TrackChanges, onClick = { app.go(Sub.BUDGETS) })
            Divider()
            NavRow("Calculator", "Quick sums, GST, discounts and splits", Icons.Rounded.Calculate, onClick = { app.go(Sub.CALC) })
        }

        Group("Sync & data") {
            NavRow("Google Sheets & PC", if (s.sheetsOn && s.sheetsUrl.isNotBlank()) "Connected · phone, sheet and PC in sync" else "Use Rattle on your PC too", Icons.Rounded.TableChart, onClick = { app.go(Sub.SHEETS) })
            Divider()
            NavRow("Together (share with a partner)", if (s.personName.isNotBlank()) "On as ${s.personName} · see each other's spending" else "Two people, one sheet, see each other's expenses", Icons.Rounded.TableChart, onClick = { app.go(Sub.TOGETHER) })
            Divider()
            NavRow("Backup & restore", if (s.backupReminder > 0) "Last backup ${com.dyk.rattle.core.Periods.dayLabel(s.backupReminder).lowercase()}" else "Encrypted file with your password",
                Icons.Rounded.Backup, onClick = { app.go(Sub.BACKUP) })
        }

        Group("Alerts") {
            com.dyk.rattle.ui.kit.SwitchRow("Budget & unusual spend alerts", s.alertsOn, { Prefs.edit { putBoolean("alerts_on", it) } },
                "At 80% and 100% of a budget, and for spends far above your usual", Icons.Rounded.NotificationsActive)
            Divider()
            com.dyk.rattle.ui.kit.SwitchRow("Monthly report", s.autoReport, { Prefs.edit { putBoolean("auto_report", it) } },
                "On the 1st, a notification with last month's PDF", Icons.Rounded.PictureAsPdf)
        }

        SecurityGroup()

        Group("Appearance") {
            Column(Modifier.padding(Space.l)) {
                Text("Theme", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.size(Space.s))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf("system" to "System", "light" to "Light", "dark" to "Dark").forEachIndexed { i, (k, label) ->
                        SegmentedButton(selected = s.theme == k, onClick = { Prefs.edit { putString("theme", k) } },
                            shape = SegmentedButtonDefaults.itemShape(i, 3), label = { Text(label) },
                            icon = { if (k == "dark") androidx.compose.material3.Icon(Icons.Rounded.DarkMode, null, Modifier.size(16.dp)) })
                    }
                }
            }
            Divider()
            Column(Modifier.padding(Space.l)) {
                Text("Colour", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.size(Space.s))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    com.dyk.rattle.ui.theme.Accents.all.forEachIndexed { i, (k, label) ->
                        SegmentedButton(selected = s.accent == k, onClick = { Prefs.edit { putString("accent", k) } },
                            shape = SegmentedButtonDefaults.itemShape(i, 3), label = { Text(label, maxLines = 1) },
                            icon = { androidx.compose.foundation.layout.Box(Modifier.size(12.dp).colourDot(com.dyk.rattle.ui.theme.Accents.swatch(k))) })
                    }
                }
            }
            Divider()
            Column(Modifier.padding(Space.l)) {
                val ctx = androidx.compose.ui.platform.LocalContext.current
                Text("App icon", style = MaterialTheme.typography.bodyLarge)
                Text("Your home screen may take a few seconds to show the new icon. If the old one stays, add Rattle to the home screen again.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.size(Space.s))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    com.dyk.rattle.system.AppIcon.all.forEachIndexed { i, (k, label) ->
                        SegmentedButton(selected = s.appIcon == k, onClick = { if (s.appIcon != k) { com.dyk.rattle.system.AppIcon.set(ctx, k); Prefs.edit { putString("app_icon", k) } } },
                            shape = SegmentedButtonDefaults.itemShape(i, 3), label = { Text(label, maxLines = 1) },
                            icon = { androidx.compose.foundation.layout.Box(Modifier.size(12.dp).colourDot(com.dyk.rattle.ui.theme.Accents.swatch(k))) })
                    }
                }
            }
            Divider()
            Column(Modifier.padding(Space.l)) {
                Text("Currency symbol", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.size(Space.s))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf("₹", "$", "€", "£", "AED ").forEachIndexed { i, sym ->
                        SegmentedButton(selected = s.currency == sym, onClick = { Prefs.edit { putString("currency", sym) } },
                            shape = SegmentedButtonDefaults.itemShape(i, 5), label = { Text(sym.trim()) },
                            icon = { if (sym == "₹" && s.currency == sym) androidx.compose.material3.Icon(Icons.Rounded.CurrencyRupee, null, Modifier.size(0.dp)) })
                    }
                }
            }
            Divider()
            HapticsRow()
        }

        Group("Help & about") {
            NavRow("Help & phone setup", "Keep shake and reminders working on your phone", Icons.AutoMirrored.Outlined.HelpOutline, onClick = { app.go(Sub.HELP) })
            Divider()
            NavRow("About & updates", com.dyk.rattle.system.Updater.available.collectAsState().value?.let { "Update available: ${it.name} · tap to install" } ?: "Version ${BuildConfig.VERSION_NAME} · privacy", Icons.Outlined.Info, onClick = { app.go(Sub.ABOUT) })
        }
    }
}

@Composable
internal fun Divider() = HorizontalDivider(Modifier.padding(start = Space.l), color = MaterialTheme.colorScheme.outlineVariant)


/** Small round colour dot for the colour / icon pickers. */
private fun Modifier.colourDot(c: androidx.compose.ui.graphics.Color): Modifier =
    this.then(Modifier.background(c, androidx.compose.foundation.shape.CircleShape))
