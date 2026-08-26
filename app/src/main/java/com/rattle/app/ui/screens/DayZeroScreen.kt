package com.rattle.app.ui.screens

import android.app.Activity
import android.content.Intent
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rattle.app.data.local.ActivityEntity
import com.rattle.app.ui.theme.AlertAmber
import com.rattle.app.ui.theme.BrassGold
import com.rattle.app.ui.theme.BrassGoldDark
import com.rattle.app.ui.theme.BrassGoldLight
import com.rattle.app.ui.theme.IncomeSage
import com.rattle.app.ui.theme.NavyCard
import com.rattle.app.ui.theme.NavyCardBorder
import com.rattle.app.ui.theme.NavyDeep
import com.rattle.app.ui.theme.NavySurface
import com.rattle.app.ui.theme.PaperCream
import com.rattle.app.ui.viewmodel.DayZeroViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DayZeroScreen(
    viewModel: DayZeroViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val todayActivities by viewModel.todayActivities.collectAsState()
    val activeProjects by viewModel.activeProjects.collectAsState()
    val activeSession by viewModel.activeSession.collectAsState()
    val timerSeconds by viewModel.sessionTimerSeconds.collectAsState()
    val yesterdayCount by viewModel.yesterdayAccomplishmentsCount.collectAsState()
    val sevenDaySummary by viewModel.sevenDayFocusSummary.collectAsState()
    val lastMessage by viewModel.lastCapturedMessage.collectAsState()

    var inputText by remember { mutableStateOf("") }
    var isStartSessionDialogOpen by remember { mutableStateOf(false) }
    var isCloseDayDialogOpen by remember { mutableStateOf(false) }
    var newProjectNameText by remember { mutableStateOf("") }

    LaunchedEffect(lastMessage) {
        lastMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearCaptureMessage()
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                viewModel.captureInput(spoken)
            }
        }
    }

    // Start Session Dialog
    if (isStartSessionDialogOpen) {
        AlertDialog(
            onDismissRequest = { isStartSessionDialogOpen = false },
            containerColor = NavySurface,
            title = {
                Text(
                    text = "What are you working on?",
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    color = BrassGold
                )
            },
            text = {
                Column {
                    Text(
                        text = "Select an active project or enter a new one:",
                        fontSize = 12.sp,
                        color = Color(0xFF94A3B8)
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    if (activeProjects.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            activeProjects.forEach { proj ->
                                Surface(
                                    color = NavyCard,
                                    shape = RoundedCornerShape(10.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, NavyCardBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewModel.startSession(proj.name)
                                            isStartSessionDialogOpen = false
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = null,
                                            tint = BrassGold,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = proj.name,
                                            color = PaperCream,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    OutlinedTextField(
                        value = newProjectNameText,
                        onValueChange = { newProjectNameText = it },
                        placeholder = { Text("Or new project name...", fontSize = 12.sp, color = Color(0xFF94A3B8)) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = NavyCard,
                            unfocusedContainerColor = NavyCard,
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
                        if (newProjectNameText.isNotBlank()) {
                            viewModel.startSession(newProjectNameText.trim())
                            newProjectNameText = ""
                        }
                        isStartSessionDialogOpen = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = NavyDeep)
                ) {
                    Text("Start Session", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { isStartSessionDialogOpen = false }) {
                    Text("Cancel", color = Color(0xFF94A3B8))
                }
            }
        )
    }

    // Close Day Dialog
    if (isCloseDayDialogOpen) {
        val accomplishedCount = todayActivities.count { it.type == "ACCOMPLISHMENT" || it.type == "MILESTONE" }
        val taskCount = todayActivities.count { it.type == "TASK" }
        val ideaCount = todayActivities.count { it.type == "IDEA" }

        AlertDialog(
            onDismissRequest = { isCloseDayDialogOpen = false },
            containerColor = NavySurface,
            title = {
                Text(
                    text = "End of Day Review 🌙",
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    color = BrassGold
                )
            },
            text = {
                Column {
                    Text(
                        text = "Here is what you accomplished today:",
                        fontSize = 12.sp,
                        color = Color(0xFF94A3B8)
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Text("✓ Accomplishments: $accomplishedCount", fontWeight = FontWeight.Bold, color = IncomeSage, fontSize = 13.sp)
                    Text("• Ideas logged: $ideaCount", color = AlertAmber, fontSize = 13.sp)
                    Text("• Open loops / tasks: $taskCount", color = PaperCream, fontSize = 13.sp)

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Closing the day archives the active session and leaves a clean DayZero slate for tomorrow. All history remains safely stored.",
                        fontSize = 11.sp,
                        color = Color(0xFF94A3B8),
                        lineHeight = 15.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.closeDay()
                        isCloseDayDialogOpen = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = NavyDeep)
                ) {
                    Text("Close Day & Reset", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { isCloseDayDialogOpen = false }) {
                    Text("Keep Working", color = Color(0xFF94A3B8))
                }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NavyDeep)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Clean Morning Header
            item {
                Column(modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)) {
                    Text(
                        text = "DAYZERO",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = BrassGold,
                        letterSpacing = 2.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Good morning.",
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        color = PaperCream
                    )
                    Text(
                        text = "What are you working on?",
                        fontSize = 13.sp,
                        color = Color(0xFF94A3B8)
                    )
                }
            }

            // 2. 7-Day Focus Streak & Velocity Card
            item {
                FocusStreakCard(summary = sevenDaySummary)
            }

            // 3. Active Session Card or Start Session Button
            item {
                if (activeSession != null) {
                    Surface(
                        color = NavySurface,
                        shape = RoundedCornerShape(16.dp),
                        border = androidx.compose.foundation.BorderStroke(1.5.dp, BrassGold),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(IncomeSage)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "WORKING ON",
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = IncomeSage
                                    )
                                }
                                Text(
                                    text = activeSession!!.projectName,
                                    fontFamily = FontFamily.Serif,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = PaperCream
                                )
                                val hours = timerSeconds / 3600
                                val mins = (timerSeconds % 3600) / 60
                                val secs = timerSeconds % 60
                                Text(
                                    text = String.format(Locale.US, "%02d:%02d:%02d", hours, mins, secs),
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = BrassGoldLight
                                )
                            }

                            IconButton(
                                onClick = { viewModel.stopSession() },
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(NavyCard)
                            ) {
                                Icon(imageVector = Icons.Default.Stop, contentDescription = "Stop", tint = AlertAmber)
                            }
                        }
                    }
                } else {
                    Surface(
                        color = NavySurface,
                        shape = RoundedCornerShape(14.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, NavyCardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isStartSessionDialogOpen = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null, tint = BrassGold, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "+ Start a Project Session",
                                color = BrassGoldLight,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }

            // 3. Universal Capture Input Bar
            item {
                Surface(
                    color = NavySurface,
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, NavyCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            placeholder = { Text("What did you accomplish or note?", fontSize = 12.sp, color = Color(0xFF64748B)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    if (inputText.isNotBlank()) {
                                        viewModel.captureInput(inputText)
                                        inputText = ""
                                    }
                                }
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                focusedTextColor = PaperCream,
                                unfocusedTextColor = PaperCream,
                                cursorColor = BrassGold
                            ),
                            modifier = Modifier.weight(1f)
                        )

                        IconButton(
                            onClick = {
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Say anything (e.g. 'Finished motor calibration')")
                                }
                                try {
                                    speechLauncher.launch(intent)
                                } catch (_: Exception) {
                                    Toast.makeText(context, "Voice recognition not available", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(NavyCard)
                        ) {
                            Icon(imageVector = Icons.Default.Mic, contentDescription = "Voice Capture", tint = BrassGold, modifier = Modifier.size(18.dp))
                        }

                        if (inputText.isNotBlank()) {
                            Spacer(modifier = Modifier.width(6.dp))
                            IconButton(
                                onClick = {
                                    viewModel.captureInput(inputText)
                                    inputText = ""
                                },
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(BrassGold)
                            ) {
                                Icon(imageVector = Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = NavyDeep, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            // 4. "Worth Knowing" Context Card
            item {
                Surface(
                    color = NavyCard,
                    shape = RoundedCornerShape(14.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, NavyCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "WORTH KNOWING",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = BrassGold,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(text = "Yesterday", fontSize = 12.sp, color = Color(0xFF94A3B8))
                            Text(
                                text = "$yesterdayCount accomplishment(s)",
                                fontWeight = FontWeight.Bold,
                                color = if (yesterdayCount > 0) IncomeSage else PaperCream,
                                fontSize = 12.sp
                            )
                        }
                        if (activeProjects.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            val topProj = activeProjects.first()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(text = "Active Project", fontSize = 12.sp, color = Color(0xFF94A3B8))
                                Text(text = "${topProj.name} (${topProj.progressPercent}%)", fontWeight = FontWeight.Bold, color = BrassGoldLight, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            // 5. Reverse To-Do / Today's Feed Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "TODAY'S LOG",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = BrassGold,
                        letterSpacing = 1.sp
                    )

                    if (todayActivities.isNotEmpty()) {
                        TextButton(onClick = { isCloseDayDialogOpen = true }) {
                            Icon(imageVector = Icons.Default.NightsStay, contentDescription = null, tint = AlertAmber, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Close Day", color = AlertAmber, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // 6. Activities Feed (Reverse To-Do List)
            if (todayActivities.isEmpty()) {
                item {
                    Surface(
                        color = NavySurface,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(text = "Clean DayZero Slate", fontWeight = FontWeight.Bold, color = PaperCream, fontSize = 14.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Speak or log what you accomplish throughout the day.",
                                fontSize = 11.sp,
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }
                }
            } else {
                items(todayActivities, key = { it.id }) { activity ->
                    ActivityItemCard(
                        activity = activity,
                        onToggleTask = { completed -> viewModel.toggleTask(activity.id, completed) },
                        onDelete = { viewModel.deleteActivity(activity) }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(70.dp))
            }
        }
    }
}

@Composable
fun ActivityItemCard(
    activity: ActivityEntity,
    onToggleTask: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val timeStr = remember(activity.timestamp) {
        SimpleDateFormat("hh:mm a", Locale.ROOT).format(Date(activity.timestamp))
    }

    Surface(
        color = NavySurface,
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, NavyCardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (activity.type) {
                "ACCOMPLISHMENT", "MILESTONE" -> {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Accomplishment",
                        tint = IncomeSage,
                        modifier = Modifier.size(20.dp)
                    )
                }
                "TASK" -> {
                    IconButton(
                        onClick = { onToggleTask(!activity.isCompleted) },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = if (activity.isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                            contentDescription = "Toggle",
                            tint = if (activity.isCompleted) IncomeSage else BrassGold,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                "IDEA" -> {
                    Icon(imageVector = Icons.Default.Lightbulb, contentDescription = "Idea", tint = AlertAmber, modifier = Modifier.size(20.dp))
                }
                "EXPENSE" -> {
                    Icon(imageVector = Icons.Default.Receipt, contentDescription = "Expense", tint = BrassGoldLight, modifier = Modifier.size(20.dp))
                }
                else -> {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF94A3B8))
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                if (activity.projectName != null) {
                    Text(
                        text = activity.projectName,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = BrassGold
                    )
                }
                Text(
                    text = activity.content,
                    fontSize = 13.sp,
                    color = if (activity.isCompleted && activity.type == "TASK") Color(0xFF64748B) else PaperCream,
                    fontWeight = if (activity.type == "ACCOMPLISHMENT") FontWeight.SemiBold else FontWeight.Normal
                )
                Text(
                    text = timeStr,
                    fontSize = 10.sp,
                    color = Color(0xFF64748B)
                )
            }

            IconButton(onClick = onDelete, modifier = Modifier.size(24.dp)) {
                Icon(imageVector = Icons.Default.Close, contentDescription = "Delete", tint = Color(0xFF64748B), modifier = Modifier.size(14.dp))
            }
        }
    }
}

@Composable
fun FocusStreakCard(
    summary: com.rattle.app.data.repository.SevenDayFocusSummary,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = NavySurface),
        border = androidx.compose.foundation.BorderStroke(1.dp, NavyCardBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "🔥",
                        fontSize = 15.sp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${summary.currentStreakDays}-DAY STREAK",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = BrassGold,
                        letterSpacing = 1.sp
                    )
                }

                val focusHours = summary.totalFocusMinutes / 60
                val focusRemMins = summary.totalFocusMinutes % 60
                val timeStr = if (focusHours > 0) "${focusHours}h ${focusRemMins}m" else "${focusRemMins}m"

                Text(
                    text = "Weekly Focus: $timeStr",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = Color(0xFF94A3B8)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 7-day dot matrix
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                summary.days.forEach { day ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    ) {
                        Text(
                            text = day.dayName.take(1),
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = if (day.isToday) BrassGold else Color(0xFF64748B),
                            fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Normal
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        day.hasActivity -> BrassGold
                                        day.isToday -> NavyCard
                                        else -> NavyDeep
                                    }
                                )
                                .border(
                                    width = if (day.isToday) 1.5.dp else 1.dp,
                                    color = if (day.isToday) BrassGoldLight else NavyCardBorder,
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (day.hasActivity) {
                                Text(
                                    text = "✓",
                                    fontSize = 11.sp,
                                    color = NavyDeep,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
