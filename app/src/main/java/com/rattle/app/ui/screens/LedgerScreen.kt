package com.rattle.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rattle.app.ui.components.DateGroupHeader
import com.rattle.app.ui.components.EmptyLedgerState
import com.rattle.app.ui.components.ExpenseItemCard
import com.rattle.app.ui.components.LedgerSummaryCard
import com.rattle.app.ui.components.WalletFilterRow
import com.rattle.app.ui.theme.BrassGold
import com.rattle.app.ui.theme.NavyDeep
import com.rattle.app.ui.theme.NavySurface
import com.rattle.app.ui.viewmodel.InsightsViewModel
import com.rattle.app.ui.viewmodel.LedgerViewModel

@Composable
fun LedgerScreen(
    viewModel: LedgerViewModel,
    insightsViewModel: InsightsViewModel = viewModel(),
    modifier: Modifier = Modifier
) {
    var selectedSubTab by remember { mutableIntStateOf(0) } // 0 = Transactions, 1 = Analytics & Budgets

    val userPrefs by viewModel.userPreferences.collectAsState()
    val currency = userPrefs?.currencySymbol ?: "₹"

    val todayTotal by viewModel.todayTotal.collectAsState()
    val sevenDaysTotal by viewModel.sevenDaysTotal.collectAsState()
    val monthTotal by viewModel.monthTotal.collectAsState()

    val wallets by viewModel.wallets.collectAsState()
    val selectedWalletId by viewModel.selectedWalletFilter.collectAsState()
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
        containerColor = NavyDeep,
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(NavyDeep)
        ) {
            // Header Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "RATTLE",
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                    color = BrassGold,
                    letterSpacing = 2.sp
                )
                Text(
                    text = "Personal Expense Ledger & Analytics",
                    fontSize = 12.sp,
                    color = Color(0xFF94A3B8)
                )
            }

            // SubTab Row (Transactions vs Analytics & Budgets)
            TabRow(
                selectedTabIndex = selectedSubTab,
                containerColor = NavyDeep,
                contentColor = BrassGold,
                indicator = { tabPositions ->
                    if (selectedSubTab < tabPositions.size) {
                        TabRowDefaults.SecondaryIndicator(
                            Modifier.tabIndicatorOffset(tabPositions[selectedSubTab]),
                            color = BrassGold
                        )
                    }
                },
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                Tab(
                    selected = selectedSubTab == 0,
                    onClick = { selectedSubTab = 0 },
                    text = {
                        Text(
                            text = "TRANSACTIONS",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = if (selectedSubTab == 0) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 11.sp,
                            color = if (selectedSubTab == 0) BrassGold else Color(0xFF94A3B8)
                        )
                    }
                )
                Tab(
                    selected = selectedSubTab == 1,
                    onClick = { selectedSubTab = 1 },
                    text = {
                        Text(
                            text = "ANALYTICS & BUDGETS",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = if (selectedSubTab == 1) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 11.sp,
                            color = if (selectedSubTab == 1) BrassGold else Color(0xFF94A3B8)
                        )
                    }
                )
            }

            if (selectedSubTab == 0) {
                // Transactions SubTab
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
            } else {
                // Analytics & Budgets SubTab
                InsightsScreen(viewModel = insightsViewModel)
            }
        }
    }
}
