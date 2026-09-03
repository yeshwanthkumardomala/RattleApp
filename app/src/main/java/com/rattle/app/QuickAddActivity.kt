package com.rattle.app

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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
import com.rattle.app.data.local.WalletEntity
import com.rattle.app.data.model.ExpenseCategory
import com.rattle.app.data.repository.ExpenseRepository
import com.rattle.app.ui.theme.BrassGold
import com.rattle.app.ui.theme.BrassGoldDark
import com.rattle.app.ui.theme.BrassGoldLight
import com.rattle.app.ui.theme.LedgerInk
import com.rattle.app.ui.theme.NavyCardBorder
import com.rattle.app.ui.theme.NavyDeep
import com.rattle.app.ui.theme.NavySurface
import com.rattle.app.ui.theme.PaperCream
import com.rattle.app.ui.theme.PaperCreamCard
import com.rattle.app.ui.theme.PaperCreamDark
import com.rattle.app.ui.theme.PaperLine
import com.rattle.app.ui.theme.RattlePalettes
import com.rattle.app.ui.theme.RattleTheme
import com.rattle.app.util.MathEvaluator
import com.rattle.app.util.OHapticsHelper
import com.rattle.app.util.ReceiptScannerHelper
import com.rattle.app.util.VoiceExpenseParser
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Locale

class QuickAddActivity : ComponentActivity() {

    private lateinit var repository: ExpenseRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repository = ExpenseRepository(this)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            keyguardManager?.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                        WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD or
                        WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }

        setContent {
            val userPrefs by repository.userPreferencesFlow.collectAsState(initial = null)
            val currentPalette = remember(userPrefs?.themePaletteId, userPrefs?.customAccentHex) {
                RattlePalettes.fromId(userPrefs?.themePaletteId, userPrefs?.customAccentHex)
            }

            RattleTheme(palette = currentPalette) {
                QuickAddScreen(
                    repository = repository,
                    activityIntent = intent,
                    onClose = { finish() },
                    onSaved = { msg ->
                        Toast.makeText(this@QuickAddActivity, msg, Toast.LENGTH_SHORT).show()
                        finish()
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickAddScreen(
    repository: ExpenseRepository,
    activityIntent: Intent,
    onClose: () -> Unit,
    onSaved: (String) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val userPrefs by repository.userPreferencesFlow.collectAsState(initial = null)
    val wallets by repository.allWalletsFlow.collectAsState(initial = emptyList())
    val currency = userPrefs?.currencySymbol ?: "₹"

    var amountText by remember { mutableStateOf("") }
    var selectedCategoryName by remember { mutableStateOf(ExpenseCategory.FOOD.displayName) }
    var isAddCustomCategoryDialogOpen by remember { mutableStateOf(false) }
    var newCustomCategoryText by remember { mutableStateOf("") }

    val defaultWallet = wallets.firstOrNull { it.isDefault } ?: wallets.firstOrNull()
    var selectedWalletId by remember { mutableStateOf(defaultWallet?.id ?: 1L) }

    LaunchedEffect(wallets) {
        if (selectedWalletId == 1L && wallets.isNotEmpty()) {
            selectedWalletId = wallets.firstOrNull { it.isDefault }?.id ?: wallets.first().id
        }
    }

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
                selectedCategoryName = parsed.category.displayName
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
    ) { uri: android.net.Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                isScanningReceipt = true
                val parsed = ReceiptScannerHelper.scanReceiptUri(context, uri)
                isScanningReceipt = false

                if (parsed.amount != null) {
                    amountText = String.format(Locale.US, "%.2f", parsed.amount).replace(".00", "")
                    parsed.merchantName?.let { noteText = it }
                    parsed.suggestedCategory?.let { selectedCategoryName = it.displayName }
                    OHapticsHelper.playSuccessChime(context)
                    Toast.makeText(context, "Receipt verified: $currency${parsed.amount}", Toast.LENGTH_SHORT).show()
                } else {
                    OHapticsHelper.playWarningThud(context)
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
                    parsed.suggestedCategory?.let { selectedCategoryName = it.displayName }
                    OHapticsHelper.playSuccessChime(context)
                    Toast.makeText(context, "Receipt verified: $currency${parsed.amount}", Toast.LENGTH_SHORT).show()
                } else {
                    OHapticsHelper.playWarningThud(context)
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
        val initialCommand = activityIntent.getStringExtra("spoken_command")
        val triggerSource = activityIntent.getStringExtra("trigger_source")
        if (!initialCommand.isNullOrBlank()) {
            val parsed = VoiceExpenseParser.parse(initialCommand, wallets)
            if (parsed.amount != null) {
                amountText = String.format(Locale.US, "%.2f", parsed.amount).replace(".00", "")
            }
            selectedCategoryName = parsed.category.displayName
            parsed.walletId?.let { selectedWalletId = it }
            if (!parsed.note.isNullOrBlank()) {
                noteText = parsed.note
            }
            Toast.makeText(context, "Voice input: \"$initialCommand\"", Toast.LENGTH_SHORT).show()
        } else if (triggerSource == "voice_wake_word") {
            try {
                val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Say expense (e.g. 'Coffee 150' or 'Uber 350')")
                }
                speechLauncher.launch(speechIntent)
            } catch (_: Exception) {}
        }
        delay(200)
        focusRequester.requestFocus()
        keyboardController?.show()
    }

    fun submitExpense() {
        val amt = MathEvaluator.evaluate(amountText)
        if (amt != null && amt > 0) {
            coroutineScope.launch {
                val res = repository.addExpense(
                    amt,
                    selectedCategoryName,
                    selectedWalletId,
                    noteText.ifEmpty { null }
                )
                OHapticsHelper.playSuccessChime(context)
                val alertMsg = res.second?.message
                val successMsg = if (alertMsg != null) "Expense recorded • $alertMsg" else "Expense recorded: $currency$amt"
                onSaved(successMsg)
            }
        } else {
            OHapticsHelper.playWarningThud(context)
            isAmountError = true
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x99000000))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClose
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 12.dp, vertical = 12.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .shadow(16.dp, RoundedCornerShape(24.dp)),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = PaperCream),
            border = androidx.compose.foundation.BorderStroke(1.5.dp, BrassGold)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                // Header with Voice and Camera
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(BrassGoldDark),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Vibration,
                                contentDescription = "Double-Flick",
                                tint = PaperCream,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "QUICK ENTRY",
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = NavyDeep,
                            letterSpacing = 1.sp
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
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(PaperCreamDark)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = "Voice Input",
                                tint = BrassGoldDark,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        IconButton(
                            onClick = {
                                if (androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                    try {
                                        cameraLauncher.launch(null)
                                    } catch (_: Exception) {
                                        galleryLauncher.launch("image/*")
                                    }
                                } else {
                                    cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA)
                                }
                            },
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(PaperCreamDark)
                        ) {
                            if (isScanningReceipt) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), color = BrassGoldDark, strokeWidth = 2.dp)
                            } else {
                                Icon(
                                    imageVector = Icons.Default.CameraAlt,
                                    contentDescription = "Scan Receipt",
                                    tint = BrassGoldDark,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close",
                                tint = NavyDeep
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Amount Field with Math Calculation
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
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = currency,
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

                        if (evaluatedMathAmount != null) {
                            Text(
                                text = "= $currency${String.format(Locale.US, "%.2f", evaluatedMathAmount)}",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = BrassGoldDark,
                                modifier = Modifier.padding(start = 32.dp, bottom = 4.dp)
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = isAmountError) {
                    Text(
                        text = "Enter a valid amount",
                        color = Color(0xFFC0392B),
                        fontSize = 11.sp,
                        modifier = Modifier.padding(start = 8.dp, top = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Category Chips
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExpenseCategory.entries.forEach { category ->
                        val isSelected = selectedCategoryName.equals(category.displayName, ignoreCase = true)
                        val chipBg = if (isSelected) category.color else PaperCreamDark
                        val chipTextColor = if (isSelected) Color.White else NavyDeep

                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(chipBg)
                                .border(
                                    1.dp,
                                    if (isSelected) category.color else PaperLine,
                                    RoundedCornerShape(16.dp)
                                )
                                .clickable {
                                    OHapticsHelper.playKeyTick(context)
                                    selectedCategoryName = category.displayName
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = category.icon,
                                contentDescription = category.displayName,
                                tint = chipTextColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = category.displayName,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = chipTextColor
                            )
                        }
                    }

                    // Custom user categories
                    val customCats = userPrefs?.customCategories ?: emptySet()
                    customCats.forEach { customCat ->
                        val isSelected = selectedCategoryName.equals(customCat, ignoreCase = true)
                        val chipBg = if (isSelected) BrassGold else PaperCreamDark
                        val chipTextColor = if (isSelected) NavyDeep else NavyDeep

                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(chipBg)
                                .border(
                                    1.dp,
                                    if (isSelected) BrassGoldLight else PaperLine,
                                    RoundedCornerShape(16.dp)
                                )
                                .clickable {
                                    OHapticsHelper.playKeyTick(context)
                                    selectedCategoryName = customCat
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Label,
                                contentDescription = customCat,
                                tint = if (isSelected) NavyDeep else BrassGold,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = customCat,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = chipTextColor
                            )
                        }
                    }

                    // + Custom Category Button
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(PaperCreamDark)
                            .border(1.dp, BrassGoldDark.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                            .clickable {
                                OHapticsHelper.playKeyTick(context)
                                newCustomCategoryText = ""
                                isAddCustomCategoryDialogOpen = true
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Add custom category",
                            tint = BrassGoldDark,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Custom",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = BrassGoldDark
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Wallet & Note Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val currentWallet = wallets.firstOrNull { it.id == selectedWalletId } ?: defaultWallet
                    Box(modifier = Modifier.weight(1f)) {
                        Surface(
                            color = PaperCreamDark,
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, PaperLine),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isWalletMenuOpen = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AccountBalanceWallet,
                                    contentDescription = "Wallet",
                                    tint = BrassGoldDark,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = currentWallet?.name ?: "Cash",
                                    fontSize = 12.sp,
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
                                        Text(
                                            text = wallet.name,
                                            fontWeight = if (wallet.id == selectedWalletId) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        selectedWalletId = wallet.id
                                        isWalletMenuOpen = false
                                    }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        placeholder = { Text("Note (optional)", color = Color(0xFF9E9E9E), fontSize = 12.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = PaperCreamDark,
                            unfocusedContainerColor = PaperCreamDark,
                            focusedBorderColor = BrassGoldDark,
                            unfocusedBorderColor = PaperLine,
                            focusedTextColor = NavyDeep,
                            unfocusedTextColor = NavyDeep
                        ),
                        modifier = Modifier.weight(1.5f)
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Submit Button
                Button(
                    onClick = { submitExpense() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NavyDeep,
                        contentColor = BrassGold
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(
                        text = "RECORD EXPENSE",
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        letterSpacing = 1.sp
                    )
                }
            }
        }
    }

    if (isAddCustomCategoryDialogOpen) {
        AlertDialog(
            onDismissRequest = { isAddCustomCategoryDialogOpen = false },
            title = {
                Text(
                    text = "Add Custom Category",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = PaperCream
                )
            },
            text = {
                Column {
                    Text(
                        text = "Enter a name for your custom category (e.g. Gym, Fuel, Pets):",
                        fontSize = 12.sp,
                        color = Color(0xFF94A3B8)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = newCustomCategoryText,
                        onValueChange = { newCustomCategoryText = it },
                        singleLine = true,
                        placeholder = { Text("Category name") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BrassGold,
                            unfocusedBorderColor = NavyCardBorder,
                            focusedTextColor = PaperCream,
                            unfocusedTextColor = PaperCream
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = newCustomCategoryText.trim()
                        if (trimmed.isNotEmpty()) {
                            coroutineScope.launch {
                                repository.addCustomCategory(trimmed)
                            }
                            selectedCategoryName = trimmed
                            OHapticsHelper.playKeyTick(context)
                        }
                        isAddCustomCategoryDialogOpen = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = NavyDeep)
                ) {
                    Text("Add", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { isAddCustomCategoryDialogOpen = false }) {
                    Text("Cancel", color = Color(0xFF94A3B8))
                }
            },
            containerColor = NavySurface
        )
    }
}
