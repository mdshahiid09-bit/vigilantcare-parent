package com.vigilantcare.android.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vigilantcare.android.model.ChildAppItem
import com.vigilantcare.android.viewmodel.ParentViewModel

fun formatUsageDuration(totalMinutes: Int): String {
    if (totalMinutes <= 0) return "0m"
    val hours = totalMinutes / 60
    val mins = totalMinutes % 60
    return when {
        hours > 0 && mins > 0 -> "${hours}h ${mins}m"
        hours > 0 -> "${hours}h"
        else -> "${mins}m"
    }
}

@Composable
fun ParentWellbeingScreen(viewModel: ParentViewModel) {
    val children by viewModel.children.collectAsState()
    val selectedId by viewModel.selectedChildId.collectAsState()
    val activeChild = children.find { it.deviceId == selectedId } ?: children.firstOrNull()

    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("All") }
    var limitTargetApp by remember { mutableStateOf<ChildAppItem?>(null) }
    var uninstallTargetApp by remember { mutableStateOf<ChildAppItem?>(null) }

    if (activeChild == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Link a child device first to view and control apps.",
                style = MaterialTheme.typography.bodyLarge
            )
        }
        return
    }

    val totalMinutesToday = remember(activeChild.apps) {
        activeChild.apps.sumOf { it.usedTodayMinutes }
    }
    val blockedCount = remember(activeChild.apps) {
        activeChild.apps.count { it.blocked }
    }
    val limitedCount = remember(activeChild.apps) {
        activeChild.apps.count { it.dailyLimitMinutes > 0 }
    }

    val filteredApps = remember(activeChild.apps, searchQuery, selectedFilter) {
        val base = when (selectedFilter) {
            "Blocked" -> activeChild.apps.filter { it.blocked }
            "Limited" -> activeChild.apps.filter { it.dailyLimitMinutes > 0 }
            "Most Used" -> activeChild.apps.filter { it.usedTodayMinutes > 0 }
                .sortedByDescending { it.usedTodayMinutes }
            else -> activeChild.apps.sortedByDescending { it.usedTodayMinutes }
        }
        if (searchQuery.isBlank()) base
        else base.filter {
            it.appName.contains(searchQuery, ignoreCase = true) ||
                it.packageName.contains(searchQuery, ignoreCase = true)
        }
    }

    limitTargetApp?.let { app ->
        DailyLimitDialog(
            app = app,
            onDismiss = { limitTargetApp = null },
            onSaveLimit = { mins ->
                viewModel.setAppDailyLimit(activeChild.deviceId, app.key, mins)
                limitTargetApp = null
            }
        )
    }

    uninstallTargetApp?.let { app ->
        AlertDialog(
            onDismissRequest = { uninstallTargetApp = null },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Uninstall ${app.appName}?") },
            text = {
                Text("This will remotely uninstall ${app.appName} (${app.packageName}) from ${activeChild.childName}'s device via Shizuku.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.sendCommandBatch(
                            activeChild.deviceId,
                            mapOf(
                                "appActionRequested" to System.currentTimeMillis(),
                                "appActionType" to "UNINSTALL",
                                "appActionPackage" to app.packageName
                            ),
                            "Uninstall command sent for ${app.appName}"
                        )
                        uninstallTargetApp = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Uninstall")
                }
            },
            dismissButton = {
                TextButton(onClick = { uninstallTargetApp = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Total Screen Time Today",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(
                                text = formatUsageDuration(totalMinutesToday),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Apps,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            AssistChip(
                                onClick = { selectedFilter = "All" },
                                label = { Text("${activeChild.apps.size} Apps", maxLines = 1, softWrap = false) }
                            )
                        }
                        item {
                            AssistChip(
                                onClick = { selectedFilter = "Blocked" },
                                label = { Text("$blockedCount Blocked", maxLines = 1, softWrap = false) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            )
                        }
                        item {
                            AssistChip(
                                onClick = { selectedFilter = "Limited" },
                                label = { Text("$limitedCount Limited", maxLines = 1, softWrap = false) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            )
                        }
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search apps...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("All", "Most Used", "Blocked", "Limited")) { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(filter, maxLines = 1, softWrap = false) }
                    )
                }
            }
        }

        if (filteredApps.isEmpty()) {
            item {
                Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No apps match this filter.", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        } else {
            items(filteredApps, key = { it.packageName }) { app ->
                AppControlCard(
                    app = app,
                    onToggleBlock = { blocked ->
                        viewModel.setAppBlocked(activeChild.deviceId, app.key, blocked)
                    },
                    onOpenLimit = { limitTargetApp = app },
                    onForceStop = {
                        viewModel.sendCommandBatch(
                            activeChild.deviceId,
                            mapOf(
                                "appActionRequested" to System.currentTimeMillis(),
                                "appActionType" to "FORCE_STOP",
                                "appActionPackage" to app.packageName
                            ),
                            "Force Stop sent for ${app.appName}"
                        )
                    },
                    onUninstall = { uninstallTargetApp = app }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun AppControlCard(
    app: ChildAppItem,
    onToggleBlock: (Boolean) -> Unit,
    onOpenLimit: () -> Unit,
    onForceStop: () -> Unit,
    onUninstall: () -> Unit
) {
    val limitReached = app.dailyLimitMinutes > 0 && app.usedTodayMinutes >= app.dailyLimitMinutes

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (app.blocked || limitReached) {
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = app.appName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Used today: ${formatUsageDuration(app.usedTodayMinutes)}" +
                            if (app.dailyLimitMinutes > 0) " / Limit: ${formatUsageDuration(app.dailyLimitMinutes)}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (limitReached) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = app.packageName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Switch(
                        checked = app.blocked,
                        onCheckedChange = onToggleBlock
                    )
                    Text(
                        text = if (app.blocked) "Blocked" else "Allowed",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (app.blocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (app.dailyLimitMinutes > 0) {
                val progress = (app.usedTodayMinutes.toFloat() / app.dailyLimitMinutes.toFloat()).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = progress,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                    color = if (limitReached) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FilledTonalButton(
                    onClick = onOpenLimit,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (app.dailyLimitMinutes > 0) formatUsageDuration(app.dailyLimitMinutes) else "Limit",
                        maxLines = 1,
                        softWrap = false
                    )
                }

                OutlinedButton(
                    onClick = onForceStop,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Stop", maxLines = 1, softWrap = false)
                }

                OutlinedButton(
                    onClick = onUninstall,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Remove", maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun DailyLimitDialog(
    app: ChildAppItem,
    onDismiss: () -> Unit,
    onSaveLimit: (Int) -> Unit
) {
    var customMins by remember {
        mutableStateOf(if (app.dailyLimitMinutes > 0) app.dailyLimitMinutes.toString() else "")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Daily Limit: ${app.appName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Used today: ${formatUsageDuration(app.usedTodayMinutes)}",
                    style = MaterialTheme.typography.bodySmall
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf(0 to "No Limit", 15 to "15m", 30 to "30m", 60 to "1h", 120 to "2h", 180 to "3h")) { (mins, label) ->
                        FilterChip(
                            selected = customMins.toIntOrNull() == mins || (mins == 0 && customMins.isBlank()),
                            onClick = { customMins = if (mins == 0) "" else mins.toString() },
                            label = { Text(label, maxLines = 1, softWrap = false) }
                        )
                    }
                }
                OutlinedTextField(
                    value = customMins,
                    onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) customMins = it },
                    label = { Text("Custom minutes (0 = No Limit)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSaveLimit(customMins.toIntOrNull() ?: 0) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
