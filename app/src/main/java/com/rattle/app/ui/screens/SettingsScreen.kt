package com.rattle.app.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import com.rattle.app.data.model.GestureStyle
import com.rattle.app.data.model.ShakeSensitivity
import com.rattle.app.service.FloatingBubbleService
import com.rattle.app.service.ShakeService
import com.rattle.app.ui.components.EditBudgetDialog
import com.rattle.app.ui.components.WalletManagementDialog
import com.rattle.app.ui.theme.AlertAmber
import com.rattle.app.ui.theme.BrassGold
import com.rattle.app.ui.theme.BrassGoldDark
import com.rattle.app.ui.theme.BrassGoldLight
import com.rattle.app.ui.theme.ExpenseRed
import com.rattle.app.ui.theme.IncomeSage
import com.rattle.app.ui.theme.NavyCard
import com.rattle.app.ui.theme.NavyCardBorder
import com.rattle.app.ui.theme.NavyDeep
import com.rattle.app.ui.theme.NavySurface
import com.rattle.app.ui.theme.PaperCream
import com.rattle.app.ui.viewmodel.SettingsViewModel

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val userPrefs by viewModel.userPreferences.collectAsState()
    val wallets by viewModel.wallets.collectAsState()
    val budgets by viewModel.budgets.collectAsState()

    val isSyncing by viewModel.isSyncing.collectAsState()
    val syncResultMessage by viewModel.syncResultMessage.collectAsState()
    val actionMessage by viewModel.actionMessage.collectAsState()

    var isWalletDialogVisible by remember { mutableStateOf(false) }
    var isBudgetDialogVisible by remember { mutableStateOf(false) }
    var isClearDataDialogVisible by remember { mutableStateOf(false) }

    var sheetsUrlText by remember { mutableStateOf("") }
    LaunchedEffect(userPrefs?.googleSheetsUrl) {
        sheetsUrlText = userPrefs?.googleSheetsUrl ?: ""
    }

    LaunchedEffect(actionMessage) {
        actionMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearActionMessage()
        }
    }

    val jsonFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            try {
                context.contentResolver.openInputStream(it)?.use { stream ->
                    val content = stream.bufferedReader().readText()
                    viewModel.restoreFromJson(content)
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Failed to read backup file: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        }
    }

    if (isWalletDialogVisible) {
        WalletManagementDialog(
            wallets = wallets,
            onDismiss = { isWalletDialogVisible = false },
            onAddWallet = { name, color, isDef -> viewModel.addWallet(name, color, isDef) },
            onDeleteWallet = { viewModel.deleteWallet(it) },
            onSetDefaultWallet = { viewModel.setDefaultWallet(it) }
        )
    }

    if (isBudgetDialogVisible) {
        EditBudgetDialog(
            budgets = budgets,
            currencySymbol = userPrefs?.currencySymbol ?: "₹",
            onDismiss = { isBudgetDialogVisible = false },
            onSaveBudget = { cat, limit -> viewModel.saveBudget(cat, limit) },
            onDeleteBudget = { viewModel.deleteBudget(it) }
        )
    }

    if (isClearDataDialogVisible) {
        AlertDialog(
            onDismissRequest = { isClearDataDialogVisible = false },
            containerColor = NavySurface,
            title = {
                Text(
                    text = "Clear All Ledger Data?",
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    color = ExpenseRed
                )
            },
            text = {
                Text(
                    text = "This will permanently delete all expenses, wallets, and custom budgets on this device. This action cannot be undone.",
                    color = PaperCream
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearAllData()
                        isClearDataDialogVisible = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ExpenseRed,
                        contentColor = Color.White
                    )
                ) {
                    Text("Clear Everything", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { isClearDataDialogVisible = false }) {
                    Text("Cancel", color = Color(0xFF94A3B8))
                }
            }
        )
    }

    var isHelpGuideOpen by remember { mutableStateOf(false) }

    if (isHelpGuideOpen) {
        HelpGuideScreen(
            onBack = { isHelpGuideOpen = false },
            modifier = modifier
        )
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NavyDeep)
    ) {
        // Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text(
                text = "SETTINGS & SYNC",
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                color = BrassGold,
                letterSpacing = 1.5.sp
            )
            Text(
                text = "Gesture style, cloud sync, and ledger backup",
                fontSize = 12.sp,
                color = Color(0xFF94A3B8)
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Help & Brand Setup Guide Banner
            item {
                Surface(
                    color = NavySurface,
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, BrassGold),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { isHelpGuideOpen = true }
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(BrassGold.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                contentDescription = null,
                                tint = BrassGold,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Help & Phone Setup Guide",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = BrassGoldLight
                            )
                            Text(
                                text = "Brand battery fixes, Quick tile, Widget, and Google Sheets setup",
                                fontSize = 11.sp,
                                color = Color(0xFF94A3B8)
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = BrassGold,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // 1. Currency Selector Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = NavySurface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, NavyCardBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "CURRENCY SYMBOL",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = BrassGold,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        val currencies = listOf("₹", "$", "€", "£", "¥")
                        val currentCurr = userPrefs?.currencySymbol ?: "₹"

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            currencies.forEach { sym ->
                                val isSelected = sym == currentCurr
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isSelected) BrassGold else NavyCard)
                                        .border(
                                            1.dp,
                                            if (isSelected) BrassGoldLight else NavyCardBorder,
                                            RoundedCornerShape(10.dp)
                                        )
                                        .clickable { viewModel.setCurrency(sym) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = sym,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                        color = if (isSelected) NavyDeep else PaperCream
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Gesture Style & Sensitivity Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = NavySurface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, NavyCardBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Vibration,
                                    contentDescription = "Gesture",
                                    tint = BrassGold,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "WRIST FLICK GESTURE",
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = BrassGold,
                                    letterSpacing = 1.sp
                                )
                            }

                            val shakeEnabled = userPrefs?.shakeEnabled ?: true
                            Switch(
                                checked = shakeEnabled,
                                onCheckedChange = { enabled ->
                                    viewModel.setShakeEnabled(enabled)
                                    if (enabled) {
                                        ShakeService.start(context)
                                    } else {
                                        ShakeService.stop(context)
                                    }
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = NavyDeep,
                                    checkedTrackColor = BrassGold,
                                    uncheckedThumbColor = Color(0xFF94A3B8),
                                    uncheckedTrackColor = NavyCard
                                )
                            )
                        }

                        Text(
                            text = "Uses Direction-Reversal wave detection to open Quick Add instantly with 0 false triggers.",
                            fontSize = 12.sp,
                            color = Color(0xFF94A3B8),
                            lineHeight = 16.sp
                        )

                        val isEnabled = userPrefs?.shakeEnabled ?: true
                        if (isEnabled) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Gesture Pattern",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = PaperCream
                            )
                            Spacer(modifier = Modifier.height(6.dp))

                            val currentStyle = userPrefs?.gestureStyle ?: GestureStyle.DOUBLE_FLICK
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                GestureStyle.entries.forEach { style ->
                                    val isSelected = style == currentStyle
                                    Surface(
                                        color = if (isSelected) NavyDeep else NavyCard,
                                        shape = RoundedCornerShape(10.dp),
                                        border = androidx.compose.foundation.BorderStroke(
                                            1.dp,
                                            if (isSelected) BrassGold else NavyCardBorder
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { viewModel.setGestureStyle(style) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(if (isSelected) BrassGold else Color.Transparent)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column {
                                                Text(
                                                    text = style.displayName,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                    fontSize = 13.sp,
                                                    color = if (isSelected) BrassGold else PaperCream
                                                )
                                                Text(
                                                    text = style.description,
                                                    fontSize = 11.sp,
                                                    color = Color(0xFF94A3B8)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Flick Sensitivity",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = PaperCream
                            )
                            Spacer(modifier = Modifier.height(6.dp))

                            val currentSens = userPrefs?.shakeSensitivity ?: ShakeSensitivity.MEDIUM
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ShakeSensitivity.entries.forEach { sens ->
                                    val isSelected = sens == currentSens
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(38.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isSelected) BrassGold else NavyCard)
                                            .border(
                                                1.dp,
                                                if (isSelected) BrassGoldLight else NavyCardBorder,
                                                RoundedCornerShape(8.dp)
                                            )
                                            .clickable { viewModel.setShakeSensitivity(sens) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = sens.displayName,
                                            fontSize = 12.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSelected) NavyDeep else PaperCream
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            // Battery & Screen-Off Management
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Allow Gesture When Screen is Off",
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp,
                                        color = PaperCream
                                    )
                                    Text(
                                        text = "Keep sensor awake in pocket (uses slightly more battery)",
                                        fontSize = 10.sp,
                                        color = Color(0xFF94A3B8)
                                    )
                                }

                                val screenOffDetect = userPrefs?.detectWhenScreenOff ?: false
                                Switch(
                                    checked = screenOffDetect,
                                    onCheckedChange = { viewModel.setDetectWhenScreenOff(it) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = NavyDeep,
                                        checkedTrackColor = BrassGold,
                                        uncheckedThumbColor = Color(0xFF94A3B8),
                                        uncheckedTrackColor = NavyCard
                                    )
                                )
                            }

                            // OEM Battery Optimization Helper
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                                val isIgnoringBattery = powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true

                                if (!isIgnoringBattery) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Surface(
                                        color = NavyCard,
                                        shape = RoundedCornerShape(10.dp),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, BrassGoldDark.copy(alpha = 0.5f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                try {
                                                    val intent = Intent(
                                                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                                        Uri.parse("package:${context.packageName}")
                                                    )
                                                    context.startActivity(intent)
                                                } catch (_: Exception) {}
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.BatterySaver,
                                                contentDescription = null,
                                                tint = BrassGold,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Allow Background Gesture in Deep Sleep",
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 12.sp,
                                                    color = PaperCream
                                                )
                                                Text(
                                                    text = "Prevents Samsung/Xiaomi/OnePlus from killing service",
                                                    fontSize = 10.sp,
                                                    color = Color(0xFF94A3B8)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Overlay permission helper for Android 10+
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Surface(
                                    color = NavyCard,
                                    shape = RoundedCornerShape(10.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, AlertAmber.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            val intent = Intent(
                                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                                Uri.parse("package:${context.packageName}")
                                            )
                                            context.startActivity(intent)
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Layers,
                                            contentDescription = null,
                                            tint = AlertAmber,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Enable Display Over Other Apps",
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 12.sp,
                                                color = PaperCream
                                            )
                                            Text(
                                                text = "Allows popup window over games & browsers",
                                                fontSize = 10.sp,
                                                color = Color(0xFF94A3B8)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Alternative Quick-Add Triggers Card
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
                                imageVector = Icons.Default.TouchApp,
                                contentDescription = null,
                                tint = BrassGold,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "ALTERNATIVE QUICK-ADD TRIGGERS",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = BrassGold,
                                letterSpacing = 1.sp
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Access Quick Entry instantly from home screen, shade, or floating bubble:",
                            fontSize = 12.sp,
                            color = Color(0xFF94A3B8),
                            lineHeight = 16.sp
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Floating Action Bubble Toggle
                        val floatingBubbleEnabled = userPrefs?.floatingBubbleEnabled ?: false
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Floating Quick Button",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    color = PaperCream
                                )
                                Text(
                                    text = "Draggable coin button over all screens",
                                    fontSize = 10.sp,
                                    color = Color(0xFF94A3B8)
                                )
                            }

                            Switch(
                                checked = floatingBubbleEnabled,
                                onCheckedChange = { enabled ->
                                    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
                                        Toast.makeText(context, "Please allow 'Display over other apps'", Toast.LENGTH_LONG).show()
                                        try {
                                            val intent = Intent(
                                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                                Uri.parse("package:${context.packageName}")
                                            )
                                            context.startActivity(intent)
                                        } catch (_: Exception) {}
                                    } else {
                                        viewModel.setFloatingBubbleEnabled(enabled)
                                        if (enabled) {
                                            FloatingBubbleService.start(context)
                                        } else {
                                            FloatingBubbleService.stop(context)
                                        }
                                    }
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = NavyDeep,
                                    checkedTrackColor = BrassGold,
                                    uncheckedThumbColor = Color(0xFF94A3B8),
                                    uncheckedTrackColor = NavyCard
                                )
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Voice Wake-Word Toggle
                        val wakeWordEnabled = userPrefs?.wakeWordEnabled ?: false
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Voice Wake-Word (\"Hey Rattle\")",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    color = PaperCream
                                )
                                Text(
                                    text = "Acoustic VAD energy gating (0% idle CPU)",
                                    fontSize = 10.sp,
                                    color = Color(0xFF94A3B8)
                                )
                            }

                            Switch(
                                checked = wakeWordEnabled,
                                onCheckedChange = { enabled ->
                                    viewModel.setWakeWordEnabled(enabled)
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = NavyDeep,
                                    checkedTrackColor = BrassGold,
                                    uncheckedThumbColor = Color(0xFF94A3B8),
                                    uncheckedTrackColor = NavyCard
                                )
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        SettingsActionRow(
                            icon = Icons.Default.Widgets,
                            title = "Home Screen Widget (1-Tap)",
                            subtitle = "Place the vintage gold widget on your home screen",
                            onClick = { isHelpGuideOpen = true }
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        SettingsActionRow(
                            icon = Icons.Default.TouchApp,
                            title = "Quick Settings Shade Tile",
                            subtitle = "Swipe down notification shade -> Tap Quick Add",
                            onClick = { isHelpGuideOpen = true }
                        )
                    }
                }
            }

            // 3. Google Sheets Sync Card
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
                                contentDescription = "Sync",
                                tint = BrassGold,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "GOOGLE SHEETS SYNC",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = BrassGold,
                                letterSpacing = 1.sp
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Automatically POSTs each expense entry as JSON to your Google Apps Script Web App.",
                            fontSize = 12.sp,
                            color = Color(0xFF94A3B8),
                            lineHeight = 16.sp
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = sheetsUrlText,
                            onValueChange = {
                                sheetsUrlText = it
                                viewModel.setGoogleSheetsUrl(it)
                            },
                            label = { Text("Apps Script Web App URL", fontSize = 11.sp, color = Color(0xFF94A3B8)) },
                            placeholder = { Text("https://script.google.com/macros/s/.../exec", fontSize = 11.sp) },
                            singleLine = true,
                            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = PaperCream),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = BrassGold,
                                unfocusedBorderColor = NavyCardBorder,
                                focusedContainerColor = NavyCard,
                                unfocusedContainerColor = NavyCard
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Daily 8:00 PM Sync Notification Toggle
                        val eveningSyncEnabled = userPrefs?.eveningSyncReminderEnabled ?: true
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Daily 8:00 PM Sync Reminder",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    color = PaperCream
                                )
                                Text(
                                    text = "Notification with 1-tap 'Accept & Sync' action",
                                    fontSize = 10.sp,
                                    color = Color(0xFF94A3B8)
                                )
                            }

                            Switch(
                                checked = eveningSyncEnabled,
                                onCheckedChange = { enabled ->
                                    viewModel.setEveningSyncReminderEnabled(enabled)
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = NavyDeep,
                                    checkedTrackColor = BrassGold,
                                    uncheckedThumbColor = Color(0xFF94A3B8),
                                    uncheckedTrackColor = NavyCard
                                )
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = { viewModel.syncNow() },
                                enabled = !isSyncing,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BrassGold,
                                    contentColor = NavyDeep
                                ),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                if (isSyncing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        color = NavyDeep,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Syncing...", fontSize = 12.sp)
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Sync,
                                        contentDescription = "Sync",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Sync Now", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        if (syncResultMessage != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                color = NavyCard,
                                shape = RoundedCornerShape(8.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, NavyCardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = syncResultMessage ?: "",
                                    fontSize = 11.sp,
                                    color = if (syncResultMessage?.contains("error", ignoreCase = true) == true) ExpenseRed else IncomeSage,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 4. Accounts & Budgets Quick Actions
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = NavySurface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, NavyCardBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "DATA MANAGEMENT",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = BrassGold,
                            letterSpacing = 1.sp
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        SettingsActionRow(
                            icon = Icons.Default.AccountBalanceWallet,
                            title = "Manage Wallets",
                            subtitle = "${wallets.size} wallet(s) configured",
                            onClick = { isWalletDialogVisible = true }
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        SettingsActionRow(
                            icon = Icons.Default.Calculate,
                            title = "Manage Monthly Budgets",
                            subtitle = "Overall and category spending limits",
                            onClick = { isBudgetDialogVisible = true }
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        SettingsActionRow(
                            icon = Icons.Default.FileDownload,
                            title = "Export to CSV",
                            subtitle = "Share spreadsheet format",
                            onClick = { viewModel.exportCsv(context) }
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        SettingsActionRow(
                            icon = Icons.Default.FileUpload,
                            title = "Full JSON Backup",
                            subtitle = "Export complete database backup",
                            onClick = { viewModel.exportJson(context) }
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        SettingsActionRow(
                            icon = Icons.Default.CloudUpload,
                            title = "Restore from JSON Backup",
                            subtitle = "Import expenses from file",
                            onClick = { jsonFilePickerLauncher.launch("application/json") }
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        SettingsActionRow(
                            icon = Icons.Default.DeleteForever,
                            title = "Clear All Data",
                            subtitle = "Erase all records and start fresh",
                            iconTint = ExpenseRed,
                            onClick = { isClearDataDialogVisible = true }
                        )
                    }
                }
            }

            // 5. About Card with Developer Signature
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = NavySurface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, NavyCardBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "RATTLE",
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = BrassGold,
                            letterSpacing = 1.5.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Native Offline Personal Expense Tracker v1.3",
                            fontSize = 11.sp,
                            color = Color(0xFF94A3B8)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Developed by Yeshwanth Kumar",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = BrassGoldLight
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(70.dp))
            }
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    iconTint: Color = BrassGold,
    onClick: () -> Unit
) {
    Surface(
        color = NavyCard,
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, NavyCardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(iconTint.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = PaperCream
                )
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = Color(0xFF94A3B8)
                )
            }
        }
    }
}
