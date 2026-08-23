package com.rattle.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rattle.app.data.local.ExpenseEntity
import com.rattle.app.data.local.WalletEntity
import com.rattle.app.data.model.ExpenseCategory
import com.rattle.app.data.model.ExpenseWithWallet
import com.rattle.app.ui.theme.BrassGold
import com.rattle.app.ui.theme.BrassGoldDark
import com.rattle.app.ui.theme.BrassGoldLight
import com.rattle.app.ui.theme.ExpenseRed
import com.rattle.app.ui.theme.IncomeSage
import com.rattle.app.ui.theme.LedgerInk
import com.rattle.app.ui.theme.LedgerInkMuted
import com.rattle.app.ui.theme.LedgerInkSubtle
import com.rattle.app.ui.theme.NavyCard
import com.rattle.app.ui.theme.NavyCardBorder
import com.rattle.app.ui.theme.NavyDeep
import com.rattle.app.ui.theme.NavySurface
import com.rattle.app.ui.theme.PaperCream
import com.rattle.app.ui.theme.PaperCreamCard
import com.rattle.app.ui.theme.PaperCreamDark
import com.rattle.app.ui.theme.PaperLine
import com.rattle.app.util.DateUtils
import java.util.Locale

@Composable
fun LedgerSummaryCard(
    todayTotal: Double,
    sevenDaysTotal: Double,
    monthTotal: Double,
    currencySymbol: String,
    unsyncedCount: Int,
    onSyncClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .shadow(8.dp, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = NavySurface
        ),
        border = androidx.compose.foundation.BorderStroke(
            1.5.dp,
            Brush.verticalGradient(
                listOf(BrassGold.copy(alpha = 0.8f), NavyCardBorder)
            )
        )
    ) {
        Column(
            modifier = Modifier.padding(18.dp)
        ) {
            // Header Title with Live Sync Status Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "EXPENSE LEDGER",
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = BrassGold,
                    letterSpacing = 1.5.sp
                )

                // Sync status indicator
                Surface(
                    color = if (unsyncedCount == 0) IncomeSage.copy(alpha = 0.2f) else NavyCard,
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (unsyncedCount == 0) IncomeSage else BrassGoldDark.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.clickable(onClick = onSyncClick)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (unsyncedCount == 0) {
                            Icon(
                                imageVector = Icons.Default.CloudDone,
                                contentDescription = "Synced",
                                tint = IncomeSage,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Synced",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = IncomeSage,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.CloudQueue,
                                contentDescription = "Pending Sync",
                                tint = BrassGold,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "$unsyncedCount Pending",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = BrassGold,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Three Columns: Today, 7-Day, Month
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Today
                SummaryColumn(
                    label = "TODAY",
                    amount = todayTotal,
                    currencySymbol = currencySymbol,
                    modifier = Modifier.weight(1f)
                )

                // Vertical Divider
                Box(
                    modifier = Modifier
                        .height(44.dp)
                        .width(1.dp)
                        .background(NavyCardBorder)
                )

                // 7-Day
                SummaryColumn(
                    label = "7 DAYS",
                    amount = sevenDaysTotal,
                    currencySymbol = currencySymbol,
                    modifier = Modifier.weight(1f)
                )

                // Vertical Divider
                Box(
                    modifier = Modifier
                        .height(44.dp)
                        .width(1.dp)
                        .background(NavyCardBorder)
                )

                // Month
                SummaryColumn(
                    label = "THIS MONTH",
                    amount = monthTotal,
                    currencySymbol = currencySymbol,
                    modifier = Modifier.weight(1.2f)
                )
            }
        }
    }
}

@Composable
private fun SummaryColumn(
    label: String,
    amount: Double,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = label,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = Color(0xFF94A3B8),
            letterSpacing = 0.8.sp
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "$currencySymbol${String.format(Locale.US, "%.2f", amount)}",
            fontFamily = FontFamily.Monospace,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = PaperCream,
            maxLines = 1
        )
    }
}

@Composable
fun WalletFilterRow(
    wallets: List<WalletEntity>,
    selectedWalletId: Long,
    onSelectWallet: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val isAllSelected = selectedWalletId == -1L
        FilterChip(
            label = "All Wallets",
            isSelected = isAllSelected,
            onClick = { onSelectWallet(-1L) }
        )

        wallets.forEach { wallet ->
            val isSelected = selectedWalletId == wallet.id
            FilterChip(
                label = wallet.name,
                isSelected = isSelected,
                onClick = { onSelectWallet(wallet.id) }
            )
        }
    }
}

@Composable
private fun FilterChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val bg = if (isSelected) BrassGold else NavyCard
    val textColor = if (isSelected) NavyDeep else PaperCream
    val borderColor = if (isSelected) BrassGoldLight else NavyCardBorder

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = textColor
        )
    }
}

@Composable
fun DateGroupHeader(
    dateHeader: String,
    dayTotal: Double,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 16.dp, bottom = 8.dp, start = 4.dp, end = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = dateHeader,
            fontFamily = FontFamily.Serif,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = BrassGoldLight
        )

        Text(
            text = "$currencySymbol${String.format(Locale.US, "%.2f", dayTotal)}",
            fontFamily = FontFamily.Monospace,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFFCBD5E1)
        )
    }
}

@Composable
fun ExpenseItemCard(
    item: ExpenseWithWallet,
    showWalletBadge: Boolean,
    currencySymbol: String,
    onDelete: (ExpenseEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val expense = item.expense
    val category = ExpenseCategory.fromName(expense.category)
    val wallet = item.wallet

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .shadow(2.dp, RoundedCornerShape(14.dp)),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = PaperCream
        ),
        border = androidx.compose.foundation.BorderStroke(1.dp, PaperLine)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(category.color.copy(alpha = 0.18f))
                    .border(1.dp, category.color.copy(alpha = 0.4f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = category.icon,
                    contentDescription = category.displayName,
                    tint = category.color,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = category.displayName,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = LedgerInk
                    )

                    if (showWalletBadge && wallet != null) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = PaperCreamDark,
                            shape = RoundedCornerShape(6.dp),
                            border = androidx.compose.foundation.BorderStroke(0.5.dp, PaperLine)
                        ) {
                            Text(
                                text = wallet.name,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                color = LedgerInkSubtle,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }

                if (!expense.note.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = expense.note,
                        fontSize = 12.sp,
                        color = LedgerInkSubtle,
                        maxLines = 1
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = DateUtils.formatTime(expense.timestamp),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        color = LedgerInkMuted
                    )

                    Spacer(modifier = Modifier.width(6.dp))
                    if (expense.isSynced) {
                        Icon(
                            imageVector = Icons.Default.CloudDone,
                            contentDescription = "Synced to Google Sheets",
                            tint = Color(0xFF2E7D32),
                            modifier = Modifier.size(11.dp)
                        )
                    } else if (expense.syncError != null) {
                        Icon(
                            imageVector = Icons.Default.CloudOff,
                            contentDescription = "Sync Error: ${expense.syncError}",
                            tint = Color(0xFFC0392B),
                            modifier = Modifier.size(11.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.CloudQueue,
                            contentDescription = "Pending Sync",
                            tint = Color(0xFFD97706),
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
            }

            Text(
                text = "-$currencySymbol${String.format(Locale.US, "%.2f", expense.amount)}",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = ExpenseRed,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            IconButton(
                onClick = { onDelete(expense) },
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Delete",
                    tint = Color(0xFF9E9E9E),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun EmptyLedgerState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(NavyCard)
                .border(1.5.dp, BrassGold, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Savings,
                contentDescription = "Coin Jar",
                tint = BrassGold,
                modifier = Modifier.size(36.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Your Ledger is Clean",
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            color = PaperCream
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Double-flick your wrist or tap the + button to record an expense.",
            fontSize = 13.sp,
            color = Color(0xFF94A3B8),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            lineHeight = 18.sp
        )
    }
}
