package com.rattle.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rattle.app.ui.components.DateGroupHeader
import com.rattle.app.ui.components.EmptyLedgerState
import com.rattle.app.ui.components.ExpenseItemCard
import com.rattle.app.ui.components.LedgerSummaryCard
import com.rattle.app.ui.components.SpreadsheetTableView
import com.rattle.app.ui.components.WalletFilterRow
import com.rattle.app.ui.theme.LocalRattlePalette
import com.rattle.app.ui.viewmodel.LedgerViewModel

@Composable
fun LedgerScreen(
    viewModel: LedgerViewModel,
    modifier: Modifier = Modifier
) {
    var isSheetViewMode by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val palette = LocalRattlePalette.current
    val userPrefs by viewModel.userPreferences.collectAsState()
    val currency = userPrefs?.currencySymbol ?: "₹"

    val todayTotal by viewModel.todayTotal.collectAsState()
    val sevenDaysTotal by viewModel.sevenDaysTotal.collectAsState()
    val monthTotal by viewModel.monthTotal.collectAsState()

    val wallets by viewModel.wallets.collectAsState()
    val selectedWalletId by viewModel.selectedWalletFilter.collectAsState()
    val expenses by viewModel.expenses.collectAsState()
    val groupedExpenses by viewModel.groupedExpenses.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarMessage by viewModel.snackbarMessage.collectAsState()

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (msg != null) {
            val result = snackbarHostState.showSnackbar(
                message = msg,
                actionLabel = "UNDO",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.undoDelete()
            }
            viewModel.clearSnackbarMessage()
        }
    }

    val unsyncedCount by viewModel.unsyncedCount.collectAsState()
    val pendingTransactions by viewModel.pendingTransactions.collectAsState()

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = palette.deepBackground,
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(palette.deepBackground)
        ) {
            // Header Bar with Email & View Switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "RATTLE",
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        color = palette.primaryAccent,
                        letterSpacing = 2.sp
                    )
                    Text(
                        text = if (isSheetViewMode) "Spreadsheet Grid Mode" else "Personal Expense Ledger & Wallets",
                        fontSize = 12.sp,
                        color = palette.onSurfaceMuted
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // 1-Tap Email Ledger Button
                    Surface(
                        color = palette.cardColor,
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, palette.cardBorderColor)
                    ) {
                        IconButton(
                            onClick = { viewModel.emailLedger(context) },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Email,
                                contentDescription = "Email Ledger Report",
                                tint = palette.primaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Toggle View Mode (Receipts vs. Spreadsheet Table)
                    Surface(
                        color = if (isSheetViewMode) palette.primaryAccent else palette.cardColor,
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (isSheetViewMode) palette.primaryAccentLight else palette.cardBorderColor
                        )
                    ) {
                        IconButton(
                            onClick = { isSheetViewMode = !isSheetViewMode },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = if (isSheetViewMode) Icons.Default.ViewList else Icons.Default.GridView,
                                contentDescription = if (isSheetViewMode) "Switch to Card View" else "Switch to Spreadsheet View",
                                tint = if (isSheetViewMode) palette.deepBackground else palette.primaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Transactions Column
            Column(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    // Summary Card (Today, 7-Day, Month) + Sync Status Telemetry
                    LedgerSummaryCard(
                        todayTotal = todayTotal,
                        sevenDaysTotal = sevenDaysTotal,
                        monthTotal = monthTotal,
                        currencySymbol = currency,
                        unsyncedCount = unsyncedCount,
                        onSyncClick = { viewModel.syncNow() }
                    )

                    // Pending Bank SMS Transactions Banner
                    if (pendingTransactions.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        com.rattle.app.ui.components.PendingTransactionsCard(
                            pendingTransactions = pendingTransactions,
                            onAccept = { viewModel.acceptPendingTransaction(it) },
                            onDismiss = { viewModel.dismissPendingTransaction(it) },
                            onAcceptAll = { viewModel.acceptAllPendingTransactions(it) },
                            onDismissAll = { viewModel.dismissAllPendingTransactions() }
                        )
                    }

                    // Wallet Filter Row if wallets available
                    if (wallets.size > 1) {
                        Spacer(modifier = Modifier.height(10.dp))
                        WalletFilterRow(
                            wallets = wallets,
                            selectedWalletId = selectedWalletId,
                            onSelectWallet = { viewModel.selectWalletFilter(it) }
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                // Transaction List or Empty State
                if (groupedExpenses.isEmpty()) {
                    EmptyLedgerState(modifier = Modifier.weight(1f))
                } else if (isSheetViewMode) {
                    SpreadsheetTableView(
                        expenses = expenses,
                        currencySymbol = currency,
                        onDelete = { viewModel.deleteExpense(it) },
                        onEmailClick = { viewModel.emailLedger(context) },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(bottom = 80.dp)
                    ) {
                        groupedExpenses.forEach { group ->
                            item(key = "header_${group.timestamp}") {
                                DateGroupHeader(
                                    dateHeader = group.dateHeader,
                                    dayTotal = group.dayTotal,
                                    currencySymbol = currency
                                )
                            }

                            items(
                                items = group.items,
                                key = { it.expense.id }
                            ) { item ->
                                ExpenseItemCard(
                                    item = item,
                                    showWalletBadge = wallets.size > 1,
                                    currencySymbol = currency,
                                    onDelete = { viewModel.deleteExpense(it) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
