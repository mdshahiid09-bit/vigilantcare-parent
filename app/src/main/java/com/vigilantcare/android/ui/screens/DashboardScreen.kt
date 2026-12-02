package com.vigilantcare.android.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vigilantcare.android.model.ChildDeviceModel
import com.vigilantcare.android.viewmodel.ParentViewModel
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun ParentDashboardScreen(
    viewModel: ParentViewModel,
    onNavigateToBind: () -> Unit
) {
    val children by viewModel.children.collectAsState()
    val selectedId by viewModel.selectedChildId.collectAsState()
    val activeChild = children.find { it.deviceId == selectedId } ?: children.firstOrNull()

    if (activeChild == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(shape = RoundedCornerShape(26.dp), modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DevicesOther,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(52.dp)
                    )
                    Text("No Child Device Linked", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        "Open SafeOrbit on your child's phone, copy the 8-digit pairing code or QR code, and bind it here.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Button(
                        onClick = onNavigateToBind,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.QrCodeScanner, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Bind Child Device Now")
                    }
                }
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Multi-Child Selector Strip
        if (children.size > 1) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(children) { child ->
                    FilterChip(
                        selected = child.deviceId == activeChild.deviceId,
                        onClick = { viewModel.selectChild(child.deviceId) },
                        label = { Text("${child.childName} (${child.deviceModel})") },
                        leadingIcon = {
                            Icon(
                                imageVector = if (child.online) Icons.Rounded.Circle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    )
                }
            }
        }

        // Live Device Telemetry Card
        DeviceTelemetryCard(activeChild)

        // Instant Device & Shizuku Power Controls
        Text("Instant Remote Controls", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            ActionTileButton(
                title = "Lock Screen",
                subtitle = "Instant Sleep",
                icon = Icons.Rounded.Lock,
                active = false,
                modifier = Modifier.weight(1f),
                onClick = {
                    viewModel.sendCommand(activeChild.deviceId, "lockScreen", true, "Lock Screen command sent!")
                }
            )
            ActionTileButton(
                title = if (activeChild.commands.kioskFreeze) "Unfreeze Phone" else "Kiosk Freeze",
                subtitle = if (activeChild.commands.kioskFreeze) "Active Now" else "Lock All Apps",
                icon = Icons.Rounded.Block,
                active = activeChild.commands.kioskFreeze,
                modifier = Modifier.weight(1f),
                onClick = {
                    val next = !activeChild.commands.kioskFreeze
                    viewModel.sendCommand(
                        activeChild.deviceId,
                        "kioskFreeze",
                        next,
                        if (next) "Kiosk Freeze Activated!" else "Kiosk Freeze Disabled"
                    )
                }
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            ActionTileButton(
                title = if (activeChild.commands.playSiren) "Stop Siren" else "Loud Siren",
                subtitle = "Max Volume Ring",
                icon = Icons.Rounded.NotificationsActive,
                active = activeChild.commands.playSiren,
                modifier = Modifier.weight(1f),
                onClick = {
                    val next = !activeChild.commands.playSiren
                    viewModel.sendCommand(
                        activeChild.deviceId,
                        "playSiren",
                        next,
                        if (next) "Emergency Siren Triggered!" else "Siren Stopped"
                    )
                }
            )
            ActionTileButton(
                title = if (activeChild.commands.wifiDisabled) "Enable Wi-Fi" else "Disable Wi-Fi",
                subtitle = "Shizuku Control",
                icon = Icons.Rounded.WifiOff,
                active = activeChild.commands.wifiDisabled,
                modifier = Modifier.weight(1f),
                onClick = {
                    val next = !activeChild.commands.wifiDisabled
                    viewModel.sendCommand(
                        activeChild.deviceId,
                        "wifiDisabled",
                        next,
                        if (next) "Wi-Fi Disabled on Child" else "Wi-Fi Enabled on Child"
                    )
                }
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = {
                    viewModel.sendCommand(
                        activeChild.deviceId,
                        "rebootRequested",
                        System.currentTimeMillis(),
                        "Remote Reboot command sent via Shizuku!"
                    )
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Reboot")
            }

            OutlinedButton(
                onClick = {
                    viewModel.sendCommand(
                        activeChild.deviceId,
                        "shutdownRequested",
                        System.currentTimeMillis(),
                        "Remote Power Off command sent via Shizuku!"
                    )
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Power Off")
            }
        }

        if (activeChild.commands.lastExecutedAck.isNotEmpty()) {
            Text(
                text = "Last Child Ack: ${activeChild.commands.lastExecutedAck}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }

        // Bedtime / Study Lock Schedule Card
        Card(shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Bedtime & Study Lock Schedule", fontWeight = FontWeight.Bold)
                        Text(
                            text = String.format(
                                Locale.getDefault(),
                                "Blocks apps from %02d:%02d to %02d:%02d",
                                activeChild.schedule.startHour,
                                activeChild.schedule.startMinute,
                                activeChild.schedule.endHour,
                                activeChild.schedule.endMinute
                            ),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Switch(
                        checked = activeChild.schedule.enabled,
                        onCheckedChange = { enabled ->
                            viewModel.updateSchedule(
                                activeChild.deviceId,
                                activeChild.schedule.copy(enabled = enabled)
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun DeviceTelemetryCard(child: ChildDeviceModel) {
    val lastSeenStr = remember(child.lastSeen) {
        if (child.lastSeen > 0L) SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(child.lastSeen)) else "Just now"
    }

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(child.childName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(child.deviceModel, style = MaterialTheme.typography.bodySmall)
                }
                AssistChip(
                    onClick = {},
                    label = { Text(if (child.online) "Online" else "Last: $lastSeenStr") },
                    leadingIcon = {
                        Icon(
                            imageVector = if (child.online) Icons.Rounded.Wifi else Icons.Rounded.CloudOff,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                AssistChip(
                    onClick = {},
                    label = { Text("${child.batteryLevel}%${if (child.isCharging) " ⚡" else ""}") },
                    leadingIcon = { Icon(Icons.Rounded.BatteryChargingFull, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                AssistChip(
                    onClick = {},
                    label = { Text(if (child.shizukuActive) "Shizuku ON" else "Shizuku OFF", maxLines = 1, softWrap = false) },
                    leadingIcon = { Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                AssistChip(
                    onClick = {},
                    label = { Text(if (child.adminActive) "Admin ON" else "Admin OFF", maxLines = 1, softWrap = false) },
                    leadingIcon = { Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }

            Text(
                text = "Active App: ${child.currentAppLabel}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun ActionTileButton(
    title: String,
    subtitle: String,
    icon: ImageVector,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (active) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant
        ),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
            Text(title, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall)
        }
    }
}
