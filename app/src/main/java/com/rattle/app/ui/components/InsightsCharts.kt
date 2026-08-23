package com.rattle.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rattle.app.data.local.BudgetEntity
import com.rattle.app.data.model.CategorySpend
import com.rattle.app.data.model.DailySpend
import com.rattle.app.data.model.ExpenseCategory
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
import com.rattle.app.ui.theme.PaperCreamDark
import com.rattle.app.ui.theme.PaperLine
import java.util.Locale

@Composable
fun OverallBudgetCard(
    overallBudget: BudgetEntity?,
    monthTotal: Double,
    currencySymbol: String,
    onEditBudget: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .shadow(6.dp, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = NavySurface),
        border = androidx.compose.foundation.BorderStroke(1.dp, NavyCardBorder)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MONTHLY BUDGET",
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = BrassGold,
                    letterSpacing = 1.2.sp
                )

                IconButton(
                    onClick = onEditBudget,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit Budget",
                        tint = BrassGoldLight,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (overallBudget != null && overallBudget.monthlyLimit > 0) {
                val limit = overallBudget.monthlyLimit
                val progress = (monthTotal / limit).toFloat().coerceIn(0f, 1.5f)
                val animatedProgress by animateFloatAsState(
                    targetValue = progress.coerceAtMost(1f),
                    animationSpec = tween(600),
                    label = "budget_progress"
                )

                val isOver = monthTotal >= limit
                val isWarning = monthTotal >= limit * 0.8 && !isOver

                val statusColor = when {
                    isOver -> ExpenseRed
                    isWarning -> AlertAmber
                    else -> IncomeSage
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Text(
                            text = "$currencySymbol${String.format(Locale.US, "%.2f", monthTotal)}",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            color = PaperCream
                        )
                        Text(
                            text = "of $currencySymbol${String.format(Locale.US, "%.2f", limit)} limit",
                            fontSize = 12.sp,
                            color = Color(0xFF94A3B8)
                        )
                    }

                    Surface(
                        color = statusColor.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(8.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, statusColor)
                    ) {
                        Text(
                            text = "${String.format(Locale.US, "%.0f", (monthTotal / limit) * 100)}%",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Progress Bar with 80% mark
                Box(modifier = Modifier.fillMaxWidth()) {
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp)),
                        color = statusColor,
                        trackColor = NavyCard
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Status Message
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isOver || isWarning) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Warning",
                            tint = statusColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    val msg = when {
                        isOver -> "Over limit by $currencySymbol${String.format(Locale.US, "%.2f", monthTotal - limit)}"
                        isWarning -> "Approaching budget ($currencySymbol${String.format(Locale.US, "%.2f", limit - monthTotal)} left)"
                        else -> "$currencySymbol${String.format(Locale.US, "%.2f", limit - monthTotal)} remaining this month"
                    }
                    Text(
                        text = msg,
                        fontSize = 11.sp,
                        color = statusColor
                    )
                }
            } else {
                Text(
                    text = "No monthly budget set. Tap edit to set a spending goal.",
                    fontSize = 13.sp,
                    color = Color(0xFF94A3B8)
                )
            }
        }
    }
}

@Composable
fun CategoryBudgetsCard(
    categoryBudgets: List<BudgetEntity>,
    categorySpending: List<CategorySpend>,
    currencySymbol: String,
    onEditBudgets: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (categoryBudgets.isEmpty()) return

    Card(
        modifier = modifier
            .fillMaxWidth()
            .shadow(6.dp, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = NavySurface),
        border = androidx.compose.foundation.BorderStroke(1.dp, NavyCardBorder)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "CATEGORY BUDGETS",
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = BrassGold,
                    letterSpacing = 1.2.sp
                )

                IconButton(
                    onClick = onEditBudgets,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit Budgets",
                        tint = BrassGoldLight,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            val spendMap = categorySpending.associate { it.category to it.totalAmount }

            categoryBudgets.forEach { budget ->
                val catName = budget.category ?: return@forEach
                val catEnum = ExpenseCategory.fromName(catName)
                val spent = spendMap[catName] ?: 0.0
                val limit = budget.monthlyLimit
                val progress = (spent / limit).toFloat().coerceIn(0f, 1f)
                val isOver = spent >= limit
                val isWarning = spent >= limit * 0.8 && !isOver
                val barColor = if (isOver) ExpenseRed else if (isWarning) AlertAmber else catEnum.color

                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(catEnum.color)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = catName,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = PaperCream
                            )
                        }

                        Text(
                            text = "$currencySymbol${String.format(Locale.US, "%.0f", spent)} / $currencySymbol${String.format(Locale.US, "%.0f", limit)}",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            color = if (isOver) ExpenseRed else Color(0xFFCBD5E1)
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = barColor,
                        trackColor = NavyCard
                    )
                }
            }
        }
    }
}

@Composable
fun CategoryBreakdownCard(
    categorySpending: List<CategorySpend>,
    monthTotal: Double,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .shadow(6.dp, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = NavySurface),
        border = androidx.compose.foundation.BorderStroke(1.dp, NavyCardBorder)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = "MONTHLY BREAKDOWN BY CATEGORY",
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = BrassGold,
                letterSpacing = 1.2.sp
            )

            Spacer(modifier = Modifier.height(14.dp))

            if (categorySpending.isEmpty()) {
                Text(
                    text = "No expenses recorded this month yet.",
                    fontSize = 13.sp,
                    color = Color(0xFF94A3B8)
                )
            } else {
                categorySpending.forEach { item ->
                    val catEnum = ExpenseCategory.fromName(item.category)
                    val percentage = if (monthTotal > 0) (item.totalAmount / monthTotal).toFloat() else 0f

                    Column(modifier = Modifier.padding(vertical = 6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(catEnum.color.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = catEnum.icon,
                                        contentDescription = catEnum.displayName,
                                        tint = catEnum.color,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = item.category,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = PaperCream
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "(${item.count})",
                                    fontSize = 11.sp,
                                    color = Color(0xFF64748B)
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${String.format(Locale.US, "%.1f", percentage * 100)}%",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    color = Color(0xFF94A3B8),
                                    modifier = Modifier.padding(end = 8.dp)
                                )
                                Text(
                                    text = "$currencySymbol${String.format(Locale.US, "%.2f", item.totalAmount)}",
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = PaperCream
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        LinearProgressIndicator(
                            progress = { percentage },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = catEnum.color,
                            trackColor = NavyCard
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FourteenDayTrendChart(
    dailySpends: List<DailySpend>,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .shadow(6.dp, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = NavySurface),
        border = androidx.compose.foundation.BorderStroke(1.dp, NavyCardBorder)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "14-DAY SPENDING TREND",
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = BrassGold,
                    letterSpacing = 1.2.sp
                )

                val maxSpend = dailySpends.maxOfOrNull { it.totalAmount } ?: 0.0
                if (maxSpend > 0) {
                    Text(
                        text = "Peak: $currencySymbol${String.format(Locale.US, "%.0f", maxSpend)}",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = Color(0xFF94A3B8)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (dailySpends.isEmpty()) {
                Text(
                    text = "Loading trend data...",
                    fontSize = 13.sp,
                    color = Color(0xFF94A3B8)
                )
            } else {
                val maxVal = (dailySpends.maxOfOrNull { it.totalAmount } ?: 1.0).coerceAtLeast(10.0)

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                ) {
                    val width = size.width
                    val height = size.height
                    val bottomPadding = 24.dp.toPx()
                    val chartHeight = height - bottomPadding
                    val barCount = dailySpends.size
                    val slotWidth = width / barCount
                    val barWidth = (slotWidth * 0.55f).coerceAtLeast(4.dp.toPx())

                    // Baseline
                    drawLine(
                        color = NavyCardBorder,
                        start = Offset(0f, chartHeight),
                        end = Offset(width, chartHeight),
                        strokeWidth = 1.5f
                    )

                    dailySpends.forEachIndexed { index, daily ->
                        val barHeight = ((daily.totalAmount / maxVal) * chartHeight).toFloat().coerceAtLeast(2f)
                        val x = index * slotWidth + (slotWidth - barWidth) / 2f
                        val y = chartHeight - barHeight

                        val isMax = daily.totalAmount == maxVal && daily.totalAmount > 0

                        val barBrush = if (isMax) {
                            Brush.verticalGradient(
                                listOf(BrassGoldLight, BrassGoldDark),
                                startY = y,
                                endY = chartHeight
                            )
                        } else if (daily.totalAmount > 0) {
                            Brush.verticalGradient(
                                listOf(BrassGold.copy(alpha = 0.8f), NavyCardBorder),
                                startY = y,
                                endY = chartHeight
                            )
                        } else {
                            Brush.verticalGradient(
                                listOf(NavyCardBorder, NavyCardBorder),
                                startY = y,
                                endY = chartHeight
                            )
                        }

                        // Bar
                        drawRoundRect(
                            brush = barBrush,
                            topLeft = Offset(x, y),
                            size = Size(barWidth, barHeight),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )

                        // Date label for every other bar or specific days
                        if (index % 2 == 0 || index == barCount - 1) {
                            drawContext.canvas.nativeCanvas.apply {
                                val paint = android.graphics.Paint().apply {
                                    color = android.graphics.Color.parseColor("#94A3B8")
                                    textSize = 22f
                                    textAlign = android.graphics.Paint.Align.CENTER
                                    isAntiAlias = true
                                }
                                val dayLabel = daily.dateString.split(" ").lastOrNull() ?: ""
                                drawText(
                                    dayLabel,
                                    x + barWidth / 2f,
                                    height - 4.dp.toPx(),
                                    paint
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
