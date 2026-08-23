package com.rattle.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rattle.app.ui.components.CategoryBreakdownCard
import com.rattle.app.ui.components.CategoryBudgetsCard
import com.rattle.app.ui.components.EditBudgetDialog
import com.rattle.app.ui.components.FourteenDayTrendChart
import com.rattle.app.ui.components.OverallBudgetCard
import com.rattle.app.ui.theme.BrassGold
import com.rattle.app.ui.theme.NavyDeep
import com.rattle.app.ui.viewmodel.InsightsViewModel

@Composable
fun InsightsScreen(
    viewModel: InsightsViewModel,
    modifier: Modifier = Modifier
) {
    val userPrefs by viewModel.userPreferences.collectAsState()
    val currency = userPrefs?.currencySymbol ?: "₹"

    val overallBudget by viewModel.overallBudget.collectAsState()
    val allBudgets by viewModel.allBudgets.collectAsState()
    val monthTotal by viewModel.monthTotal.collectAsState()
    val categorySpending by viewModel.categorySpending.collectAsState()
    val fourteenDayHistory by viewModel.fourteenDayHistory.collectAsState()

    var isEditBudgetOpen by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.loadTrendHistory()
    }

    if (isEditBudgetOpen) {
        EditBudgetDialog(
            budgets = allBudgets,
            currencySymbol = currency,
            onDismiss = { isEditBudgetOpen = false },
            onSaveBudget = { cat, limit -> viewModel.saveBudget(cat, limit) },
            onDeleteBudget = { viewModel.deleteBudget(it) }
        )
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
                text = "INSIGHTS & BUDGETS",
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                color = BrassGold,
                letterSpacing = 1.5.sp
            )
            Text(
                text = "Monthly targets and spending analytics",
                fontSize = 12.sp,
                color = Color(0xFF94A3B8)
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Overall Budget Card
            item {
                OverallBudgetCard(
                    overallBudget = overallBudget,
                    monthTotal = monthTotal,
                    currencySymbol = currency,
                    onEditBudget = { isEditBudgetOpen = true }
                )
            }

            // 2. Category Budgets Card (if any configured)
            val catBudgets = allBudgets.filter { !it.category.isNullOrEmpty() }
            if (catBudgets.isNotEmpty()) {
                item {
                    CategoryBudgetsCard(
                        categoryBudgets = catBudgets,
                        categorySpending = categorySpending,
                        currencySymbol = currency,
                        onEditBudgets = { isEditBudgetOpen = true }
                    )
                }
            }

            // 3. Category Breakdown Card
            item {
                CategoryBreakdownCard(
                    categorySpending = categorySpending,
                    monthTotal = monthTotal,
                    currencySymbol = currency
                )
            }

            // 4. 14-Day Trend Chart
            item {
                FourteenDayTrendChart(
                    dailySpends = fourteenDayHistory,
                    currencySymbol = currency
                )
            }

            item {
                Spacer(modifier = Modifier.height(70.dp))
            }
        }
    }
}
