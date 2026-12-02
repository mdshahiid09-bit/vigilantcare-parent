package com.vigilantcare.android.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vigilantcare.android.viewmodel.ParentViewModel

@Composable
fun ParentWellbeingScreen(viewModel: ParentViewModel) {
    val children by viewModel.children.collectAsState()
    val selectedId by viewModel.selectedChildId.collectAsState()
    val activeChild = children.find { it.deviceId == selectedId } ?: children.firstOrNull()

    var searchQuery by remember { mutableStateOf("") }

    if (activeChild == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Bind a child device to view 24/7 Wellbeing Analytics.")
        }
        return
    }

    val filteredApps = remember(activeChild.apps, searchQuery) {
        if (searchQuery.isBlank()) activeChild.apps
        else activeChild.apps.filter {
            it.appName.contains(searchQuery, ignoreCase = true) ||
                    it.packageName.contains(searchQuery, ignoreCase = true)
        }
    }
    val totalMins = activeChild.apps.sumOf { it.usedTodayMinutes }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("${activeChild.childName}'s Screen Time", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${totalMins / 60}h ${totalMins % 60}m",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text("${activeChild.apps.size} Apps Tracked", style = MaterialTheme.typography.labelLarge)
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search apps (YouTube, Instagram, Games)...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        if (filteredApps.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No app usage records synced yet. Ensure Usage Access is granted on Child phone.")
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(filteredApps, key = { it.key }) { app ->
                    Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(app.appName, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "Used Today: ${app.usedTodayMinutes} min" +
                                                if (app.dailyLimitMinutes > 0) " • Limit: ${app.dailyLimitMinutes}m" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Switch(
                                        checked = app.blocked,
                                        onCheckedChange = { isBlocked ->
                                            viewModel.setAppBlocked(activeChild.deviceId, app.key, isBlocked)
                                        }
                                    )
                                    Text(
                                        text = if (app.blocked) "Blocked" else "Allowed",
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        color = if (app.blocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }

                            // Quick Daily Time Limit Chips
                            val presets = listOf(0 to "No Limit", 15 to "15m", 30 to "30m", 60 to "1h", 120 to "2h")
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(presets) { (mins, label) ->
                                    FilterChip(
                                        selected = app.dailyLimitMinutes == mins,
                                        onClick = { viewModel.setAppDailyLimit(activeChild.deviceId, app.key, mins) },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
