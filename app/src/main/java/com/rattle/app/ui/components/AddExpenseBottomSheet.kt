package com.rattle.app.ui.components

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.ContextCompat
import com.rattle.app.data.local.WalletEntity
import com.rattle.app.data.model.ExpenseCategory
import com.rattle.app.ui.theme.BrassGold
import com.rattle.app.ui.theme.BrassGoldDark
import com.rattle.app.ui.theme.BrassGoldLight
import com.rattle.app.ui.theme.LedgerInk
import com.rattle.app.ui.theme.NavyDeep
import com.rattle.app.ui.theme.PaperCream
import com.rattle.app.ui.theme.PaperCreamCard
import com.rattle.app.ui.theme.PaperCreamDark
import com.rattle.app.ui.theme.PaperLine
import com.rattle.app.util.MathEvaluator
import com.rattle.app.util.ReceiptScannerHelper
import com.rattle.app.util.VoiceExpenseParser
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddExpenseBottomSheet(
    wallets: List<WalletEntity>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSaveExpense: (amount: Double, category: String, walletId: Long, note: String?) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var amountText by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(ExpenseCategory.FOOD) }

    val defaultWallet = wallets.firstOrNull { it.isDefault } ?: wallets.firstOrNull()
    var selectedWalletId by remember(defaultWallet) { mutableStateOf(defaultWallet?.id ?: 1L) }
    var noteText by remember { mutableStateOf("") }
    var isWalletMenuOpen by remember { mutableStateOf(false) }
    var isAmountError by remember { mutableStateOf(false) }
    var isScanningReceipt by remember { mutableStateOf(false) }

    val evaluatedMathAmount = remember(amountText) {
        if (amountText.contains(Regex("[+*/-]")) && !amountText.startsWith("-")) {
            MathEvaluator.evaluate(amountText)
        } else {
            null
        }
    }

    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spokenTexts = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val text = spokenTexts?.firstOrNull()
            if (!text.isNullOrBlank()) {
                val parsed = VoiceExpenseParser.parse(text, wallets)
                if (parsed.amount != null) {
                    amountText = String.format(Locale.US, "%.2f", parsed.amount).replace(".00", "")
                }
                selectedCategory = parsed.category
                parsed.walletId?.let { selectedWalletId = it }
                if (!parsed.note.isNullOrBlank()) {
                    noteText = parsed.note
                }
                Toast.makeText(context, "Heard: \"$text\"", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                isScanningReceipt = true
                val parsed = ReceiptScannerHelper.scanReceiptUri(context, uri)
                isScanningReceipt = false

                if (parsed.amount != null) {
                    amountText = String.format(Locale.US, "%.2f", parsed.amount).replace(".00", "")
                    parsed.merchantName?.let { noteText = it }
                    parsed.suggestedCategory?.let { selectedCategory = it }
                    com.rattle.app.util.OHapticsHelper.playSuccessChime(context)
                    Toast.makeText(context, "Receipt verified: $currencySymbol${parsed.amount}", Toast.LENGTH_SHORT).show()
                } else {
                    com.rattle.app.util.OHapticsHelper.playWarningThud(context)
                    Toast.makeText(context, "Could not find total bill amount on receipt", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap: Bitmap? ->
        if (bitmap != null) {
            coroutineScope.launch {
                isScanningReceipt = true
                val parsed = ReceiptScannerHelper.scanReceipt(bitmap)
                isScanningReceipt = false

                if (parsed.amount != null) {
                    amountText = String.format(Locale.US, "%.2f", parsed.amount).replace(".00", "")
                    parsed.merchantName?.let { noteText = it }
                    parsed.suggestedCategory?.let { selectedCategory = it }
                    com.rattle.app.util.OHapticsHelper.playSuccessChime(context)
                    Toast.makeText(context, "Receipt verified: $currencySymbol${parsed.amount}", Toast.LENGTH_SHORT).show()
                } else {
                    com.rattle.app.util.OHapticsHelper.playWarningThud(context)
                    Toast.makeText(context, "Could not find total bill amount on receipt", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            try {
                cameraLauncher.launch(null)
            } catch (e: Exception) {
                galleryLauncher.launch("image/*")
            }
        } else {
            Toast.makeText(context, "Camera permission needed. Opening gallery...", Toast.LENGTH_SHORT).show()
            galleryLauncher.launch("image/*")
        }
    }

    LaunchedEffect(Unit) {
        delay(150)
        focusRequester.requestFocus()
        keyboardController?.show()
    }

    fun submitExpense() {
        val amt = MathEvaluator.evaluate(amountText)
        if (amt != null && amt > 0) {
            onSaveExpense(
                amt,
                selectedCategory.displayName,
                selectedWalletId,
                noteText.ifEmpty { null }
            )
        } else {
            isAmountError = true
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PaperCream,
        contentColor = LedgerInk,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 10.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(BrassGoldDark)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            // Header Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "NEW ENTRY",
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = NavyDeep,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = "Record spending to your ledger",
                        fontSize = 12.sp,
                        color = Color(0xFF6B7280)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak expense (e.g. 'Coffee 120')")
                            }
                            try {
                                speechLauncher.launch(intent)
                            } catch (_: Exception) {
                                Toast.makeText(context, "Voice input not available", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(PaperCreamDark)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = "Voice Input",
                            tint = BrassGoldDark,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    IconButton(
                        onClick = {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                                try {
                                    cameraLauncher.launch(null)
                                } catch (_: Exception) {
                                    galleryLauncher.launch("image/*")
                                }
                            } else {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(PaperCreamDark)
                    ) {
                        if (isScanningReceipt) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = BrassGoldDark, strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = "Scan Receipt",
                                tint = BrassGoldDark,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = NavyDeep
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Amount Input Card with Math Expression Support
            Surface(
                color = PaperCreamCard,
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (isAmountError) Color(0xFFC0392B) else PaperLine
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = currencySymbol,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 32.sp,
                            color = BrassGoldDark,
                            modifier = Modifier.padding(end = 8.dp)
                        )

                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { input ->
                                if (input.isEmpty() || input.matches(Regex("^[0-9+*/. -]*$"))) {
                                    amountText = input
                                    isAmountError = false
                                }
                            },
                            placeholder = {
                                Text(
                                    text = "0.00 (or 50+20)",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 24.sp,
                                    color = Color(0xFFB0A89F)
                                )
                            },
                            textStyle = androidx.compose.ui.text.TextStyle(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 30.sp,
                                color = NavyDeep
                            ),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Phone,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { submitExpense() }
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                cursorColor = BrassGoldDark
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                        )
                    }

                    // Live Math Result Preview
                    if (evaluatedMathAmount != null) {
                        Text(
                            text = "= $currencySymbol${String.format(Locale.US, "%.2f", evaluatedMathAmount)}",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = BrassGoldDark,
                            modifier = Modifier.padding(start = 32.dp, bottom = 4.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(visible = isAmountError) {
                Text(
                    text = "Please enter a valid amount",
                    color = Color(0xFFC0392B),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(start = 8.dp, top = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Category Section Title
            Text(
                text = "CATEGORY",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                color = BrassGoldDark,
                letterSpacing = 1.sp
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Category Chips Flow
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExpenseCategory.entries.forEach { category ->
                    val isSelected = selectedCategory == category
                    val chipBg = if (isSelected) category.color else PaperCreamDark
                    val chipTextColor = if (isSelected) Color.White else NavyDeep

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(chipBg)
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) category.color else PaperLine,
                                shape = RoundedCornerShape(20.dp)
                            )
                            .clickable { selectedCategory = category }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = category.icon,
                            contentDescription = category.displayName,
                            tint = chipTextColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = category.displayName,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = chipTextColor
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Wallet Selection and Note
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val currentWallet = wallets.firstOrNull { it.id == selectedWalletId } ?: defaultWallet
                Box(modifier = Modifier.weight(1f)) {
                    Surface(
                        color = PaperCreamDark,
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, PaperLine),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isWalletMenuOpen = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountBalanceWallet,
                                contentDescription = "Wallet",
                                tint = BrassGoldDark,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = currentWallet?.name ?: "Cash",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = NavyDeep
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = isWalletMenuOpen,
                        onDismissRequest = { isWalletMenuOpen = false },
                        modifier = Modifier.background(PaperCream)
                    ) {
                        wallets.forEach { wallet ->
                            DropdownMenuItem(
                                text = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = wallet.name,
                                            color = NavyDeep,
                                            fontWeight = if (wallet.id == selectedWalletId) FontWeight.Bold else FontWeight.Normal
                                        )
                                        if (wallet.id == selectedWalletId) {
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "Selected",
                                                tint = BrassGoldDark,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                },
                                onClick = {
                                    selectedWalletId = wallet.id
                                    isWalletMenuOpen = false
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Note Input
            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                placeholder = { Text("Add a note (optional)", color = Color(0xFF9E9E9E), fontSize = 13.sp) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Description,
                        contentDescription = "Note",
                        tint = Color(0xFF757575),
                        modifier = Modifier.size(18.dp)
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = PaperCreamDark,
                    unfocusedContainerColor = PaperCreamDark,
                    focusedBorderColor = BrassGoldDark,
                    unfocusedBorderColor = PaperLine,
                    focusedTextColor = NavyDeep,
                    unfocusedTextColor = NavyDeep
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Record Expense Button
            Button(
                onClick = { submitExpense() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = NavyDeep,
                    contentColor = BrassGold
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text(
                    text = "RECORD EXPENSE",
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    letterSpacing = 1.sp
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
