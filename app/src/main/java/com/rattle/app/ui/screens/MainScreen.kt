package com.rattle.app.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rattle.app.sync.EveningSyncWorker
import com.rattle.app.ui.components.AddExpenseBottomSheet
import com.rattle.app.ui.theme.AlertAmber
import com.rattle.app.ui.theme.ExpenseRed
import com.rattle.app.ui.theme.LocalRattlePalette
import com.rattle.app.ui.theme.PaperCream
import com.rattle.app.ui.viewmodel.InsightsViewModel
import com.rattle.app.ui.viewmodel.LedgerViewModel
import com.rattle.app.ui.viewmodel.SettingsViewModel

enum class NavigationTab(val title: String, val icon: ImageVector) {
    LEDGER("Ledger", Icons.AutoMirrored.Filled.ReceiptLong),
    INSIGHTS("Insights", Icons.Default.PieChart),
    SETTINGS("Settings", Icons.Default.Settings)
}

@Composable
fun MainScreen(
    ledgerViewModel: LedgerViewModel = viewModel(),
    insightsViewModel: InsightsViewModel = viewModel(),
    settingsViewModel: SettingsViewModel = viewModel()
) {
    val context = LocalContext.current
    val palette = LocalRattlePalette.current
    var selectedTab by remember { mutableStateOf(NavigationTab.LEDGER) }

    val userPrefs by ledgerViewModel.userPreferences.collectAsState()
    val isAddExpenseOpen by ledgerViewModel.isAddExpenseOpen.collectAsState()
    val budgetAlert by ledgerViewModel.budgetAlert.collectAsState()
    val wallets by ledgerViewModel.wallets.collectAsState()
    val currency = userPrefs?.currencySymbol ?: "₹"

    // Schedule daily 8:00 PM sync reminder
    LaunchedEffect(userPrefs?.eveningSyncReminderEnabled) {
        if (userPrefs?.eveningSyncReminderEnabled != false) {
            EveningSyncWorker.scheduleDaily8PMSync(context)
        }
    }

    // In-App Budget Alert Dialog
    if (budgetAlert != null) {
        val alert = budgetAlert!!
        AlertDialog(
            onDismissRequest = { ledgerViewModel.dismissBudgetAlert() },
            containerColor = palette.surfaceColor,
            icon = {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = if (alert.isOverBudget) ExpenseRed else AlertAmber,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text(
                    text = alert.title,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = if (alert.isOverBudget) ExpenseRed else palette.primaryAccent
                )
            },
            text = {
                Text(
                    text = alert.message,
                    fontSize = 13.sp,
                    color = palette.onSurfaceText,
                    lineHeight = 18.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = { ledgerViewModel.dismissBudgetAlert() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primaryAccent,
                        contentColor = palette.deepBackground
                    )
                ) {
                    Text("Understood", fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // Add Expense Sheet
    if (isAddExpenseOpen) {
        AddExpenseBottomSheet(
            wallets = wallets,
            currencySymbol = currency,
            onDismiss = { ledgerViewModel.closeAddExpense() },
            onSaveExpense = { amount, category, walletId, note ->
                ledgerViewModel.addExpense(amount, category, walletId, note)
            }
        )
    }

    Scaffold(
        containerColor = palette.deepBackground,
        floatingActionButton = {
            if (selectedTab == NavigationTab.LEDGER || selectedTab == NavigationTab.INSIGHTS) {
                FloatingActionButton(
                    onClick = { ledgerViewModel.openAddExpense() },
                    containerColor = palette.primaryAccent,
                    contentColor = palette.deepBackground,
                    shape = CircleShape,
                    modifier = Modifier
                        .size(56.dp)
                        .shadow(10.dp, CircleShape)
                        .border(1.5.dp, palette.primaryAccentLight, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Quick Add Expense",
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        },
        bottomBar = {
            Surface(
                color = palette.surfaceColor,
                border = androidx.compose.foundation.BorderStroke(1.dp, palette.cardBorderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NavigationTab.entries.forEach { tab ->
                        val isSelected = selectedTab == tab
                        val iconColor = if (isSelected) palette.primaryAccent else palette.onSurfaceMuted
                        val textColor = if (isSelected) palette.primaryAccent else Color(0xFF64748B)

                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { selectedTab = tab }
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.title,
                                tint = iconColor,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = tab.title,
                                fontSize = 10.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = textColor
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                NavigationTab.LEDGER -> LedgerScreen(
                    viewModel = ledgerViewModel
                )
                NavigationTab.INSIGHTS -> InsightsScreen(viewModel = insightsViewModel)
                NavigationTab.SETTINGS -> SettingsScreen(viewModel = settingsViewModel)
            }
        }
    }
}
