package com.rattle.app.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Commit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rattle.app.data.local.ActivityEntity
import com.rattle.app.data.local.ProjectEntity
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
import com.rattle.app.ui.viewmodel.TraceViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TraceScreen(
    viewModel: TraceViewModel,
    modifier: Modifier = Modifier
) {
    var selectedTabIndex by remember { mutableIntStateOf(0) }
    val tabs = listOf("Projects", "Life Changelog")

    val projects by viewModel.allProjects.collectAsState()
    val changelog by viewModel.lifeChangelog.collectAsState()

    var isCreateProjectDialogOpen by remember { mutableStateOf(false) }
    var newProjName by remember { mutableStateOf("") }
    var newProjDesc by remember { mutableStateOf("") }

    if (isCreateProjectDialogOpen) {
        AlertDialog(
            onDismissRequest = { isCreateProjectDialogOpen = false },
            containerColor = NavySurface,
            title = {
                Text(
                    text = "New Project Trace",
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    color = BrassGold
                )
            },
            text = {
                Column {
                    OutlinedTextField(
                        value = newProjName,
                        onValueChange = { newProjName = it },
                        label = { Text("Project Name (e.g. 'XT Plotter')", color = Color(0xFF94A3B8), fontSize = 12.sp) },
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
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = newProjDesc,
                        onValueChange = { newProjDesc = it },
                        label = { Text("Description / Goal", color = Color(0xFF94A3B8), fontSize = 12.sp) },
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
                        if (newProjName.isNotBlank()) {
                            viewModel.createProject(newProjName.trim(), newProjDesc.ifBlank { null })
                            newProjName = ""
                            newProjDesc = ""
                        }
                        isCreateProjectDialogOpen = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = NavyDeep)
                ) {
                    Text("Create Project", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { isCreateProjectDialogOpen = false }) {
                    Text("Cancel", color = Color(0xFF94A3B8))
                }
            }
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "TRACE",
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        color = BrassGold,
                        letterSpacing = 1.5.sp
                    )
                    Text(
                        text = "Project history & real-life changelog",
                        fontSize = 12.sp,
                        color = Color(0xFF94A3B8)
                    )
                }

                if (selectedTabIndex == 0) {
                    Button(
                        onClick = { isCreateProjectDialogOpen = true },
                        colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = NavyDeep),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("+ Project", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            TabRow(
                selectedTabIndex = selectedTabIndex,
                containerColor = NavySurface,
                contentColor = BrassGold,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        Modifier.tabIndicatorOffset(tabPositions[selectedTabIndex]),
                        color = BrassGold
                    )
                }
            ) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTabIndex == index,
                        onClick = { selectedTabIndex = index },
                        text = {
                            Text(
                                text = title,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = if (selectedTabIndex == index) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 12.sp,
                                color = if (selectedTabIndex == index) BrassGold else Color(0xFF94A3B8)
                            )
                        }
                    )
                }
            }
        }

        if (selectedTabIndex == 0) {
            // Projects Tab
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (projects.isEmpty()) {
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
                                Text("No Active Projects", fontWeight = FontWeight.Bold, color = PaperCream)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Tap '+ Project' or say 'I'm working on [Project]' to start.", fontSize = 11.sp, color = Color(0xFF94A3B8))
                            }
                        }
                    }
                } else {
                    items(projects, key = { it.id }) { project ->
                        ProjectTraceCard(
                            project = project,
                            activitiesFlow = remember(project.id) { viewModel.getProjectActivities(project.id) },
                            onUpdateProgress = { newProgress -> viewModel.updateProgress(project.id, newProgress) }
                        )
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(70.dp))
                }
            }
        } else {
            // Life Changelog Tab ("Git Commits for Real Life")
            val groupedChangelog = remember(changelog) {
                changelog.groupBy { it.dateKey }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (groupedChangelog.isEmpty()) {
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
                                Text("Changelog Empty", fontWeight = FontWeight.Bold, color = PaperCream)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Your accomplishments will automatically appear here as git commits.", fontSize = 11.sp, color = Color(0xFF94A3B8))
                            }
                        }
                    }
                } else {
                    groupedChangelog.forEach { (dateKey, items) ->
                        item(key = dateKey) {
                            ChangelogDayGroup(dateKey = dateKey, items = items)
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(70.dp))
                }
            }
        }
    }
}

@Composable
private fun ProjectTraceCard(
    project: ProjectEntity,
    activitiesFlow: kotlinx.coroutines.flow.Flow<List<ActivityEntity>>,
    onUpdateProgress: (Int) -> Unit
) {
    val activities by activitiesFlow.collectAsState(initial = emptyList())
    var isExpanded by remember { mutableStateOf(true) }
    var progressSlider by remember(project.progressPercent) { mutableFloatStateOf(project.progressPercent.toFloat()) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = NavySurface),
        border = androidx.compose.foundation.BorderStroke(1.dp, NavyCardBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.Folder, contentDescription = null, tint = BrassGold, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = project.name,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = PaperCream
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = BrassGold.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "${project.progressPercent}%",
                            color = BrassGold,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }

                    IconButton(onClick = { isExpanded = !isExpanded }, modifier = Modifier.size(28.dp)) {
                        Icon(imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null, tint = Color(0xFF94A3B8))
                    }
                }
            }

            if (!project.description.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = project.description, fontSize = 11.sp, color = Color(0xFF94A3B8))
            }

            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { project.progressPercent / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = BrassGold,
                trackColor = NavyCard
            )

            AnimatedVisibility(visible = isExpanded) {
                Column(modifier = Modifier.padding(top = 14.dp)) {
                    Text(
                        text = "TIMELINE & MILESTONES",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = BrassGold,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    if (activities.isEmpty()) {
                        Text("No activities logged yet for this project.", fontSize = 11.sp, color = Color(0xFF64748B))
                    } else {
                        activities.forEach { act ->
                            val dateStr = SimpleDateFormat("MMM dd", Locale.ROOT).format(Date(act.timestamp))
                            Row(modifier = Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
                                Text(
                                    text = dateStr,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = BrassGoldDark,
                                    modifier = Modifier.width(55.dp)
                                )
                                Text(
                                    text = act.content,
                                    fontSize = 12.sp,
                                    color = if (act.type == "MILESTONE") BrassGoldLight else PaperCream,
                                    fontWeight = if (act.type == "MILESTONE") FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(text = "Adjust Progress", fontSize = 10.sp, color = Color(0xFF94A3B8))
                    Slider(
                        value = progressSlider,
                        onValueChange = { progressSlider = it },
                        onValueChangeFinished = { onUpdateProgress(progressSlider.toInt()) },
                        valueRange = 0f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = BrassGold,
                            activeTrackColor = BrassGold,
                            inactiveTrackColor = NavyCard
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun ChangelogDayGroup(dateKey: String, items: List<ActivityEntity>) {
    Surface(
        color = NavySurface,
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, NavyCardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(imageVector = Icons.Default.Commit, contentDescription = null, tint = BrassGold, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = dateKey.uppercase(Locale.ROOT),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = BrassGold,
                    letterSpacing = 1.5.sp
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            items.forEach { act ->
                Row(modifier = Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
                    Text(
                        text = "+ ",
                        fontWeight = FontWeight.Bold,
                        color = IncomeSage,
                        fontSize = 12.sp
                    )
                    Column {
                        if (act.projectName != null) {
                            Text(text = "[${act.projectName}]", fontSize = 9.sp, fontFamily = FontFamily.Monospace, color = BrassGoldDark)
                        }
                        Text(text = act.content, fontSize = 12.sp, color = PaperCream)
                    }
                }
            }
        }
    }
}
