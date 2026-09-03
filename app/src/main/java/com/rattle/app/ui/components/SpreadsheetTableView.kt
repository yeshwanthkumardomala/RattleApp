package com.rattle.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rattle.app.data.local.ExpenseEntity
import com.rattle.app.data.model.ExpenseWithWallet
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
import com.rattle.app.util.ExportImportHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * High-density, professional In-App Spreadsheet Grid View.
 * Displays all transactions in tabular Excel/Google Sheets style directly on Android.
 */
@Composable
fun SpreadsheetTableView(
    expenses: List<ExpenseWithWallet>,
    currencySymbol: String,
    onDelete: (ExpenseEntity) -> Unit,
    onEmailClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val horizontalScrollState = rememberScrollState()
    val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

    val totalAmount = expenses.sumOf { it.expense.amount }

    Column(modifier = modifier.fillMaxSize()) {
        // Quick Action Bar for Spreadsheet Mode
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "TABLE: ${expenses.size} ROWS • $currencySymbol${String.format(Locale.ROOT, "%.2f", totalAmount)}",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = BrassGoldLight,
                letterSpacing = 1.sp
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    color = NavyCard,
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BrassGoldDark.copy(alpha = 0.5f)),
                    modifier = Modifier.clip(RoundedCornerShape(8.dp))
                ) {
                    IconButton(
                        onClick = onEmailClick,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Email,
                            contentDescription = "Email Spreadsheet",
                            tint = BrassGold,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Surface(
                    color = NavyCard,
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BrassGoldDark.copy(alpha = 0.5f)),
                    modifier = Modifier.clip(RoundedCornerShape(8.dp))
                ) {
                    IconButton(
                        onClick = {
                            val csv = ExportImportHelper.generateCsv(expenses, currencySymbol)
                            ExportImportHelper.shareTextFile(context, "Rattle_Ledger.csv", csv, "text/csv")
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.FileDownload,
                            contentDescription = "Export CSV",
                            tint = BrassGold,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Horizontal scroll container for the spreadsheet table
        Card(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = NavySurface),
            border = androidx.compose.foundation.BorderStroke(1.dp, NavyCardBorder)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .horizontalScroll(horizontalScrollState)
            ) {
                Column {
                    // Header Row (Sticky styling)
                    Row(
                        modifier = Modifier
                            .background(NavyDeep)
                            .border(1.dp, BrassGoldDark.copy(alpha = 0.4f))
                            .padding(vertical = 10.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TableCell(text = "DATE", width = 95.dp, isHeader = true)
                        TableCell(text = "TIME", width = 60.dp, isHeader = true)
                        TableCell(text = "CATEGORY", width = 110.dp, isHeader = true)
                        TableCell(text = "WALLET", width = 100.dp, isHeader = true)
                        TableCell(text = "AMOUNT", width = 90.dp, isHeader = true, isRightAligned = true)
                        TableCell(text = "NOTE", width = 150.dp, isHeader = true)
                        TableCell(text = "STATUS", width = 75.dp, isHeader = true)
                        TableCell(text = "DEL", width = 45.dp, isHeader = true, isRightAligned = true)
                    }

                    // Table Body Rows
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(bottom = 80.dp)
                    ) {
                        itemsIndexed(expenses, key = { _, item -> item.expense.id }) { index, item ->
                            val exp = item.expense
                            val isEven = index % 2 == 0
                            val rowBg = if (isEven) NavySurface else NavyCard

                            val dateStr = dateFormat.format(Date(exp.timestamp))
                            val timeStr = timeFormat.format(Date(exp.timestamp))
                            val walletName = item.wallet?.name ?: "Cash"

                            Row(
                                modifier = Modifier
                                    .background(rowBg)
                                    .border(0.5.dp, NavyCardBorder.copy(alpha = 0.5f))
                                    .padding(vertical = 8.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TableCell(text = dateStr, width = 95.dp)
                                TableCell(text = timeStr, width = 60.dp, color = Color(0xFF94A3B8))
                                TableCell(text = exp.category, width = 110.dp, fontWeight = FontWeight.SemiBold, color = BrassGold)
                                TableCell(text = walletName, width = 100.dp, color = PaperCream)
                                TableCell(
                                    text = "$currencySymbol${String.format(Locale.ROOT, "%.2f", exp.amount)}",
                                    width = 90.dp,
                                    isRightAligned = true,
                                    fontWeight = FontWeight.Bold,
                                    color = PaperCream
                                )
                                TableCell(text = exp.note ?: "—", width = 150.dp, color = Color(0xFF94A3B8))
                                Box(modifier = Modifier.width(75.dp), contentAlignment = Alignment.Center) {
                                    Surface(
                                        color = if (exp.isSynced) IncomeSage.copy(alpha = 0.15f) else Color(0x33FFA726),
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text(
                                            text = if (exp.isSynced) "SYNCED" else "LOCAL",
                                            fontSize = 9.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            color = if (exp.isSynced) IncomeSage else Color(0xFFFFA726),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Box(modifier = Modifier.width(45.dp), contentAlignment = Alignment.CenterEnd) {
                                    IconButton(
                                        onClick = { onDelete(exp) },
                                        modifier = Modifier.size(26.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Delete",
                                            tint = ExpenseRed.copy(alpha = 0.8f),
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Footer Row: Summary
                        item {
                            Row(
                                modifier = Modifier
                                    .background(NavyDeep)
                                    .border(1.dp, BrassGoldDark)
                                    .padding(vertical = 10.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TableCell(text = "TOTAL (${expenses.size})", width = 365.dp, fontWeight = FontWeight.Bold, color = BrassGold)
                                TableCell(
                                    text = "$currencySymbol${String.format(Locale.ROOT, "%.2f", totalAmount)}",
                                    width = 90.dp,
                                    isRightAligned = true,
                                    fontWeight = FontWeight.Bold,
                                    color = BrassGold
                                )
                                TableCell(text = "", width = 270.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TableCell(
    text: String,
    width: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    isHeader: Boolean = false,
    isRightAligned: Boolean = false,
    fontWeight: FontWeight = if (isHeader) FontWeight.Bold else FontWeight.Normal,
    color: Color = if (isHeader) BrassGold else PaperCream
) {
    Box(
        modifier = modifier
            .width(width)
            .padding(horizontal = 4.dp),
        contentAlignment = if (isRightAligned) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Text(
            text = text,
            fontSize = if (isHeader) 10.sp else 11.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = fontWeight,
            color = color,
            maxLines = 1
        )
    }
}
