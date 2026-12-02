package com.vigilantcare.android.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vigilantcare.android.util.CryptoHelper
import com.vigilantcare.android.viewmodel.ParentViewModel
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun ParentSafetyAlertsScreen(viewModel: ParentViewModel) {
    val children by viewModel.children.collectAsState()
    val selectedId by viewModel.selectedChildId.collectAsState()
    val activeChild = children.find { it.deviceId == selectedId } ?: children.firstOrNull()

    var filterTab by remember { mutableStateOf("All") }

    if (activeChild == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Bind a child device to view Safety & Cyberbullying Alerts.")
        }
        return
    }

    val filteredLogs = remember(activeChild.logs, filterTab) {
        when (filterTab) {
            "Alerts" -> activeChild.logs.filter {
                it.title.contains("Alert", true) || it.title.contains("SOS", true) || it.title.contains("Keyword", true)
            }
            "Calls & SMS" -> activeChild.logs.filter {
                it.title.startsWith("Call:") || it.title.startsWith("SMS")
            }
            else -> activeChild.logs
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("24/7 Safety, Social & Call/SMS Feed", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("All", "Alerts", "Calls & SMS").forEach { tab ->
                FilterChip(
                    selected = filterTab == tab,
                    onClick = { filterTab = tab },
                    label = { Text(tab, maxLines = 1, softWrap = false) }
                )
            }
        }

        if (filteredLogs.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No safety alerts or activity logs recorded yet.")
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filteredLogs, key = { "${it.id}_${it.timestamp}" }) { log ->
                    val isUrgent = log.title.contains("SOS", true) || log.title.contains("Alert", true)
                    val timeStr = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(log.timestamp))

                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isUrgent) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(log.title, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(end = 6.dp))
                                Text(timeStr, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                            }
                            Text(log.detail, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ParentLocationGeofenceScreen(viewModel: ParentViewModel) {
    val context = LocalContext.current
    val children by viewModel.children.collectAsState()
    val selectedId by viewModel.selectedChildId.collectAsState()
    val activeChild = children.find { it.deviceId == selectedId } ?: children.firstOrNull()

    if (activeChild == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Bind a child device to track live GPS & Geofences.")
        }
        return
    }

    val distance = remember(activeChild.latitude, activeChild.longitude, activeChild.geofence) {
        CryptoHelper.distanceMeters(
            activeChild.latitude,
            activeChild.longitude,
            activeChild.geofence.latitude,
            activeChild.geofence.longitude
        )
    }
    val insideSafeZone = activeChild.geofence.enabled && distance <= activeChild.geofence.radiusMeters

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Live GPS & Safe Zone", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            FilledTonalButton(
                onClick = {
                    viewModel.sendCommand(
                        activeChild.deviceId,
                        "gpsRefreshRequested",
                        System.currentTimeMillis(),
                        "Requesting fresh GPS coordinates..."
                    )
                },
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Refresh GPS", maxLines = 1, softWrap = false)
            }
        }

        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Current Child Location", fontWeight = FontWeight.Bold)
                }

                Text(activeChild.locationAddress, style = MaterialTheme.typography.bodyLarge)

                Text(
                    text = "Coordinates: ${activeChild.latitude}, ${activeChild.longitude}",
                    style = MaterialTheme.typography.bodySmall
                )

                Button(
                    onClick = {
                        if (activeChild.latitude != 0.0 || activeChild.longitude != 0.0) {
                            val uri = Uri.parse("geo:${activeChild.latitude},${activeChild.longitude}?q=${activeChild.latitude},${activeChild.longitude}(${activeChild.childName})")
                            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                        }
                    },
                    enabled = activeChild.latitude != 0.0 || activeChild.longitude != 0.0,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Map, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Open Live Location in Google Maps")
                }
            }
        }

        Card(shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Safe Zone Geofence", fontWeight = FontWeight.Bold)
                        Text("Alert when child leaves designated radius", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(
                        checked = activeChild.geofence.enabled,
                        onCheckedChange = { enabled ->
                            val centerLat = if (activeChild.geofence.latitude != 0.0) activeChild.geofence.latitude else activeChild.latitude
                            val centerLng = if (activeChild.geofence.longitude != 0.0) activeChild.geofence.longitude else activeChild.longitude
                            viewModel.updateGeofence(
                                activeChild.deviceId,
                                activeChild.geofence.copy(
                                    enabled = enabled,
                                    latitude = centerLat,
                                    longitude = centerLng
                                )
                            )
                        }
                    )
                }

                if (activeChild.geofence.enabled) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (insideSafeZone) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (insideSafeZone)
                                "Status: Inside Safe Zone (${distance.toInt()}m from center)"
                            else
                                "ALERT: Outside Safe Zone (${distance.toInt()}m away!)",
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Button(
                    onClick = {
                        if (activeChild.latitude != 0.0 || activeChild.longitude != 0.0) {
                            viewModel.updateGeofence(
                                activeChild.deviceId,
                                activeChild.geofence.copy(
                                    enabled = true,
                                    latitude = activeChild.latitude,
                                    longitude = activeChild.longitude
                                )
                            )
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.MyLocation, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Set Current Spot as Safe Zone Center")
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(250.0 to "250m", 500.0 to "500m", 1000.0 to "1 km").forEach { (rad, label) ->
                        FilterChip(
                            selected = activeChild.geofence.radiusMeters == rad,
                            onClick = {
                                viewModel.updateGeofence(
                                    activeChild.deviceId,
                                    activeChild.geofence.copy(radiusMeters = rad)
                                )
                            },
                            label = { Text(label, maxLines = 1, softWrap = false) }
                        )
                    }
                }
            }
        }
    }
}
