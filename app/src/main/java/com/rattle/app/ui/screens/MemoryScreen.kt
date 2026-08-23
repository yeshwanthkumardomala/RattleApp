package com.rattle.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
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
import com.rattle.app.ui.viewmodel.JournalFilter
import com.rattle.app.ui.viewmodel.LedgerViewModel
import com.rattle.app.ui.viewmodel.MemoryViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MemoryScreen(
    memoryViewModel: MemoryViewModel,
    ledgerViewModel: LedgerViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedTabIndex by remember { mutableIntStateOf(0) }
    val tabs = listOf("Journal & Tasks", "Expense Ledger", "Search")

    val journalItems by memoryViewModel.journalAndTasks.collectAsState()
    val filter by memoryViewModel.selectedFilter.collectAsState()
    val searchQuery by memoryViewModel.searchQuery.collectAsState()
    val searchResults by memoryViewModel.searchResults.collectAsState()
    val statusMsg by memoryViewModel.statusMessage.collectAsState()

    LaunchedEffect(statusMsg) {
        statusMsg?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            memoryViewModel.clearStatusMessage()
        }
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
                        text = "MEMORY",
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        color = BrassGold,
                        letterSpacing = 1.5.sp
                    )
                    Text(
                        text = "Private local repository & notes",
                        fontSize = 12.sp,
                        color = Color(0xFF94A3B8)
                    )
                }

                if (selectedTabIndex == 0) {
                    Button(
                        onClick = { memoryViewModel.exportJournalMarkdown(context) },
                        colors = ButtonDefaults.buttonColors(containerColor = NavyCard, contentColor = BrassGold),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, NavyCardBorder)
                    ) {
                        Icon(imageVector = Icons.Default.Download, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(".md Export", fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
                                fontSize = 11.sp,
                                color = if (selectedTabIndex == index) BrassGold else Color(0xFF94A3B8)
                            )
                        }
                    )
                }
            }
        }

        when (selectedTabIndex) {
            0 -> {
                // Journal & Tasks Tab
                val filteredItems = remember(journalItems, filter) {
                    when (filter) {
                        JournalFilter.ALL -> journalItems
                        JournalFilter.THOUGHTS -> journalItems.filter { it.type == "JOURNAL" || it.type == "NOTE" }
                        JournalFilter.TASKS -> journalItems.filter { it.type == "TASK" }
                    }
                }

                val grouped = remember(filteredItems) {
                    filteredItems.groupBy { it.dateKey }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    // Filter Chips Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = filter == JournalFilter.ALL,
                            onClick = { memoryViewModel.setFilter(JournalFilter.ALL) },
                            label = { Text("All", fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BrassGold,
                                selectedLabelColor = NavyDeep,
                                containerColor = NavySurface,
                                labelColor = Color(0xFF94A3B8)
                            )
                        )
                        FilterChip(
                            selected = filter == JournalFilter.THOUGHTS,
                            onClick = { memoryViewModel.setFilter(JournalFilter.THOUGHTS) },
                            label = { Text("Thoughts", fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BrassGold,
                                selectedLabelColor = NavyDeep,
                                containerColor = NavySurface,
                                labelColor = Color(0xFF94A3B8)
                            )
                        )
                        FilterChip(
                            selected = filter == JournalFilter.TASKS,
                            onClick = { memoryViewModel.setFilter(JournalFilter.TASKS) },
                            label = { Text("Tasks", fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BrassGold,
                                selectedLabelColor = NavyDeep,
                                containerColor = NavySurface,
                                labelColor = Color(0xFF94A3B8)
                            )
                        )
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (grouped.isEmpty()) {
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
                                        Text("Micro-Journal Empty", fontWeight = FontWeight.Bold, color = PaperCream)
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text("Say 'Hey Rattle, today I finished my robot' or 'Remember to buy filament'.", fontSize = 11.sp, color = Color(0xFF94A3B8))
                                    }
                                }
                            }
                        } else {
                            grouped.forEach { (dateKey, items) ->
                                item(key = dateKey) {
                                    Surface(
                                        color = NavySurface,
                                        shape = RoundedCornerShape(14.dp),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, NavyCardBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Text(
                                                text = dateKey,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                                color = BrassGold,
                                                letterSpacing = 1.sp
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))

                                            items.forEach { item ->
                                                val timeStr = SimpleDateFormat("hh:mm a", Locale.ROOT).format(Date(item.timestamp))
                                                Row(
                                                    modifier = Modifier.padding(vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    if (item.type == "TASK") {
                                                        IconButton(
                                                            onClick = { memoryViewModel.toggleTask(item.id, !item.isCompleted) },
                                                            modifier = Modifier.size(22.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = if (item.isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                                                contentDescription = null,
                                                                tint = if (item.isCompleted) IncomeSage else BrassGold,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        }
                                                    } else {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(6.dp)
                                                                .clip(CircleShape)
                                                                .background(BrassGoldLight)
                                                        )
                                                    }

                                                    Spacer(modifier = Modifier.width(8.dp))

                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = item.content,
                                                            fontSize = 13.sp,
                                                            color = if (item.isCompleted && item.type == "TASK") Color(0xFF64748B) else PaperCream
                                                        )
                                                        Text(text = timeStr, fontSize = 10.sp, color = Color(0xFF64748B))
                                                    }

                                                    IconButton(onClick = { memoryViewModel.deleteActivity(item) }, modifier = Modifier.size(22.dp)) {
                                                        Icon(imageVector = Icons.Default.Close, contentDescription = "Delete", tint = Color(0xFF64748B), modifier = Modifier.size(13.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Spacer(modifier = Modifier.height(70.dp))
                        }
                    }
                }
            }

            1 -> {
                // Expense Ledger Tab
                LedgerScreen(viewModel = ledgerViewModel)
            }

            2 -> {
                // Universal Search Tab
                Column(modifier = Modifier.fillMaxSize()) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { memoryViewModel.onSearchQueryChanged(it) },
                        placeholder = { Text("Search projects, activities, journal, expenses...", fontSize = 12.sp, color = Color(0xFF64748B)) },
                        leadingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = null, tint = BrassGold) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = NavySurface,
                            unfocusedContainerColor = NavySurface,
                            focusedBorderColor = BrassGold,
                            unfocusedBorderColor = NavyCardBorder,
                            focusedTextColor = PaperCream,
                            unfocusedTextColor = PaperCream
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    )

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (searchQuery.isBlank()) {
                            item {
                                Text(
                                    text = "Type keywords like 'XT Plotter', 'motor', 'lunch', 'camera' to search all local records.",
                                    fontSize = 12.sp,
                                    color = Color(0xFF64748B),
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        } else {
                            if (searchResults.projects.isNotEmpty()) {
                                item {
                                    Text("MATCHING PROJECTS", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = BrassGold)
                                }
                                items(searchResults.projects) { proj ->
                                    Surface(
                                        color = NavySurface,
                                        shape = RoundedCornerShape(10.dp),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, NavyCardBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text(proj.name, fontWeight = FontWeight.Bold, color = PaperCream, fontSize = 14.sp)
                                            if (proj.description != null) {
                                                Text(proj.description, color = Color(0xFF94A3B8), fontSize = 11.sp)
                                            }
                                        }
                                    }
                                }
                            }

                            if (searchResults.activities.isNotEmpty()) {
                                item {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text("MATCHING ACTIVITIES & NOTES", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = BrassGold)
                                }
                                items(searchResults.activities) { act ->
                                    Surface(
                                        color = NavySurface,
                                        shape = RoundedCornerShape(10.dp),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, NavyCardBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                                Text("[${act.type}] ${act.projectName ?: ""}", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = BrassGoldLight)
                                                Text(act.dateKey, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = Color(0xFF64748B))
                                            }
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(act.content, color = PaperCream, fontSize = 13.sp)
                                        }
                                    }
                                }
                            }

                            if (searchResults.projects.isEmpty() && searchResults.activities.isEmpty()) {
                                item {
                                    Text("No matching local records found.", color = Color(0xFF94A3B8), fontSize = 12.sp, modifier = Modifier.padding(12.dp))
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
    }
}
