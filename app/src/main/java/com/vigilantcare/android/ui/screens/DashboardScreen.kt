package com.vigilantcare.android.ui.screens

import android.app.TimePickerDialog
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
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
    val context = LocalContext.current
    val children by viewModel.children.collectAsState()
    val selectedId by viewModel.selectedChildId.collectAsState()
    val activeChild = children.find { it.deviceId == selectedId } ?: children.firstOrNull()

    var showPinDialog by remember { mutableStateOf(false) }
    var showKioskDialog by remember { mutableStateOf(false) }
    var showPopupDialog by remember { mutableStateOf(false) }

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

    if (showPinDialog) {
        SafeOrbitPinDialog(
            childName = activeChild.childName,
            onDismiss = { showPinDialog = false },
            onResetAppPin = { newAppPin ->
                viewModel.sendCommandBatch(
                    activeChild.deviceId,
                    mapOf(
                        "pinActionRequested" to System.currentTimeMillis(),
                        "pinActionType" to "RESET_APP_PIN",
                        "newPinValue" to newAppPin
                    ),
                    if (newAppPin.isNotBlank()) "SafeOrbit App PIN updated!" else "SafeOrbit App PIN removed!"
                )
                showPinDialog = false
            }
        )
    }

    if (showPopupDialog) {
        var popupInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPopupDialog = false },
            title = { Text("Send Instant Popup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Shows an urgent popup with sound on child's screen until they tap OK.")
                    OutlinedTextField(
                        value = popupInput,
                        onValueChange = { popupInput = it },
                        label = { Text("Message (e.g. Call me right now)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (activeChild.commands.lastPopupAck.isNotEmpty()) {
                        Text(
                            text = "Last Receipt: ${activeChild.commands.lastPopupAck}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.sendCommandBatch(
                            activeChild.deviceId,
                            mapOf(
                                "popupMessageRequested" to System.currentTimeMillis(),
                                "popupMessageText" to popupInput.trim()
                            ),
                            "Instant Popup sent to ${activeChild.childName}!"
                        )
                        showPopupDialog = false
                    },
                    enabled = popupInput.isNotBlank()
                ) {
                    Text("Send Now")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPopupDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showKioskDialog) {
        var msgInput by remember { mutableStateOf(activeChild.commands.kioskMessage) }
        AlertDialog(
            onDismissRequest = { showKioskDialog = false },
            title = { Text("Permanent Kiosk Freeze") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("This locks the child's screen permanently until you tap Unfreeze Phone.")
                    OutlinedTextField(
                        value = msgInput,
                        onValueChange = { msgInput = it },
                        label = { Text("Message on Child Screen") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.sendCommandBatch(
                        activeChild.deviceId,
                        mapOf(
                            "kioskFreeze" to true,
                            "kioskMessage" to msgInput.ifBlank { "Device frozen by Parent." }
                        ),
                        "Permanent Kiosk Freeze Activated!"
                    )
                    showKioskDialog = false
                }) {
                    Text("Freeze Now")
                }
            },
            dismissButton = {
                TextButton(onClick = { showKioskDialog = false }) { Text("Cancel") }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (children.size > 1) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(children) { child ->
                    FilterChip(
                        selected = child.deviceId == activeChild.deviceId,
                        onClick = { viewModel.selectChild(child.deviceId) },
                        label = { Text("${child.childName} (${child.deviceModel})", maxLines = 1, softWrap = false) },
                        leadingIcon = {
                            Icon(
                                imageVector = if (child.isActuallyOnline) Icons.Rounded.Circle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    )
                }
            }
        }

        DeviceTelemetryCard(activeChild)

        Text("Instant Remote Controls", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

        // Row 1: Lock Screen & Unlock Screen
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
                title = "Unlock Screen",
                subtitle = "Wake & Dismiss",
                icon = Icons.Rounded.LockOpen,
                active = false,
                modifier = Modifier.weight(1f),
                onClick = {
                    viewModel.sendCommand(
                        activeChild.deviceId,
                        "unlockScreenRequested",
                        System.currentTimeMillis(),
                        "Screen Unlock command sent!"
                    )
                }
            )
        }

        // Row 2: Kiosk Freeze & SafeOrbit PIN
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            ActionTileButton(
                title = if (activeChild.commands.kioskFreeze) "Unfreeze Phone" else "Kiosk Freeze",
                subtitle = if (activeChild.commands.kioskFreeze) "Locked Now" else "Permanent Lock",
                icon = Icons.Rounded.Block,
                active = activeChild.commands.kioskFreeze,
                modifier = Modifier.weight(1f),
                onClick = {
                    if (activeChild.commands.kioskFreeze) {
                        viewModel.sendCommand(activeChild.deviceId, "kioskFreeze", false, "Kiosk Freeze Unlocked!")
                    } else {
                        showKioskDialog = true
                    }
                }
            )
            ActionTileButton(
                title = "SafeOrbit PIN",
                subtitle = "Set / Reset PIN",
                icon = Icons.Rounded.Pin,
                active = false,
                modifier = Modifier.weight(1f),
                onClick = { showPinDialog = true }
            )
        }

        // Row 3: Wi-Fi & Mobile Data
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            ActionTileButton(
                title = if (activeChild.commands.wifiDisabled) "Enable Wi-Fi" else "Disable Wi-Fi",
                subtitle = "Shizuku Toggle",
                icon = Icons.Rounded.WifiOff,
                active = activeChild.commands.wifiDisabled,
                modifier = Modifier.weight(1f),
                onClick = {
                    val next = !activeChild.commands.wifiDisabled
                    viewModel.sendCommand(
                        activeChild.deviceId,
                        "wifiDisabled",
                        next,
                        if (next) "Wi-Fi Disabled!" else "Wi-Fi Enabled!"
                    )
                }
            )
            ActionTileButton(
                title = if (activeChild.commands.mobileDataDisabled) "Enable Data" else "Disable Data",
                subtitle = "Mobile Network",
                icon = Icons.Rounded.SignalCellularOff,
                active = activeChild.commands.mobileDataDisabled,
                modifier = Modifier.weight(1f),
                onClick = {
                    val next = !activeChild.commands.mobileDataDisabled
                    viewModel.sendCommand(
                        activeChild.deviceId,
                        "mobileDataDisabled",
                        next,
                        if (next) "Mobile Data Disabled!" else "Mobile Data Enabled!"
                    )
                }
            )
        }

        // Row 4: Loud Siren & Screen Snapshot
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
                title = "Screen Snaps",
                subtitle = "Capture View",
                icon = Icons.Rounded.Screenshot,
                active = false,
                modifier = Modifier.weight(1f),
                onClick = {
                    viewModel.sendCommand(
                        activeChild.deviceId,
                        "snapshotRequested",
                        System.currentTimeMillis(),
                        "Capturing screen snapshot..."
                    )
                }
            )
        }

        // Captured Screen Snapshot Viewer with Save & Clear
        if (activeChild.lastSnapshotBase64.isNotEmpty()) {
            val snapBitmap = remember(activeChild.lastSnapshotBase64) {
                try {
                    val bytes = Base64.decode(activeChild.lastSnapshotBase64, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                } catch (_: Exception) {
                    null
                }
            }
            if (snapBitmap != null) {
                Card(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val snapTime = SimpleDateFormat("hh:mm:ss a", Locale.getDefault()).format(Date(activeChild.lastSnapshotAt))
                        Text("Latest Child Screen Snapshot ($snapTime)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Image(
                            bitmap = snapBitmap.asImageBitmap(),
                            contentDescription = "Child Screen Snapshot",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(320.dp)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = {
                                    val saved = saveBitmapToGallery(context, snapBitmap)
                                    Toast.makeText(
                                        context,
                                        if (saved) "Saved to Gallery (Pictures/VigilantCare)" else "Failed to save image",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save to Gallery", maxLines = 1, softWrap = false)
                            }
                            OutlinedButton(
                                onClick = { viewModel.clearScreenSnapshot(activeChild.deviceId) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Clear", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }

        // v3.0 Advanced Controls
        Text("Advanced Controls (v3.0)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            ActionTileButton(
                title = "Silent to Ring",
                subtitle = "Force Max Ring",
                icon = Icons.Rounded.RingVolume,
                active = false,
                modifier = Modifier.weight(1f),
                onClick = {
                    viewModel.sendCommand(
                        activeChild.deviceId,
                        "silentToRingRequested",
                        System.currentTimeMillis(),
                        "Switching child phone to Max Ring volume!"
                    )
                }
            )
            ActionTileButton(
                title = "Send Popup",
                subtitle = if (activeChild.commands.lastPopupAck.isNotEmpty()) activeChild.commands.lastPopupAck else "Urgent Alert",
                icon = Icons.Rounded.Campaign,
                active = false,
                modifier = Modifier.weight(1f),
                onClick = { showPopupDialog = true }
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            val nextFlash = when (activeChild.commands.flashlightMode) {
                "OFF" -> "ON"
                "ON" -> "STROBE"
                else -> "OFF"
            }
            ActionTileButton(
                title = when (activeChild.commands.flashlightMode) {
                    "ON" -> "Torch: ON"
                    "STROBE" -> "Torch: Strobe"
                    else -> "Flashlight"
                },
                subtitle = "Tap -> $nextFlash",
                icon = if (activeChild.commands.flashlightMode == "OFF") Icons.Rounded.FlashlightOff else Icons.Rounded.FlashlightOn,
                active = activeChild.commands.flashlightMode != "OFF",
                modifier = Modifier.weight(1f),
                onClick = {
                    viewModel.sendCommand(
                        activeChild.deviceId,
                        "flashlightMode",
                        nextFlash,
                        "Flashlight set to $nextFlash"
                    )
                }
            )
            ActionTileButton(
                title = if (activeChild.commands.privateDnsBlocked) "DNS Block ON" else "Adult DNS Block",
                subtitle = if (activeChild.commands.privateDnsBlocked) "AdGuard Family" else "System Filter",
                icon = Icons.Rounded.Dns,
                active = activeChild.commands.privateDnsBlocked,
                modifier = Modifier.weight(1f),
                onClick = {
                    val next = !activeChild.commands.privateDnsBlocked
                    viewModel.sendCommand(
                        activeChild.deviceId,
                        "privateDnsBlocked",
                        next,
                        if (next) "Family Private DNS Block Enabled!" else "Private DNS Block Disabled"
                    )
                }
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            ActionTileButton(
                title = if (activeChild.commands.notificationMirrorEnabled) "Notif Mirror ON" else "Notif Mirror",
                subtitle = "WhatsApp/Insta/SMS",
                icon = Icons.Rounded.MarkChatUnread,
                active = activeChild.commands.notificationMirrorEnabled,
                modifier = Modifier.weight(1f),
                onClick = {
                    val next = !activeChild.commands.notificationMirrorEnabled
                    viewModel.sendCommand(
                        activeChild.deviceId,
                        "notificationMirrorEnabled",
                        next,
                        if (next) "Live Notification Mirroring ON (check Safety tab)" else "Notification Mirroring OFF"
                    )
                }
            )
            ActionTileButton(
                title = if (activeChild.commands.airplaneAntiTamperEnabled) "Airplane Lock ON" else "Airplane Shield",
                subtitle = "Auto Disable Mode",
                icon = Icons.Rounded.AirplanemodeActive,
                active = activeChild.commands.airplaneAntiTamperEnabled,
                modifier = Modifier.weight(1f),
                onClick = {
                    val next = !activeChild.commands.airplaneAntiTamperEnabled
                    viewModel.sendCommand(
                        activeChild.deviceId,
                        "airplaneAntiTamperEnabled",
                        next,
                        if (next) "Airplane Mode Anti-Tamper ON!" else "Airplane Mode Anti-Tamper OFF"
                    )
                }
            )
        }

        // Settings & Factory Reset Anti-Tamper Toggle Card
        Card(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("Settings & Reset Anti-Tamper", fontWeight = FontWeight.Bold)
                    Text(
                        "Blocks Factory Reset, Uninstall & Force Stop in Settings",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Switch(
                    checked = activeChild.commands.antiTamperEnabled,
                    onCheckedChange = { enabled ->
                        viewModel.sendCommand(
                            activeChild.deviceId,
                            "antiTamperEnabled",
                            enabled,
                            if (enabled) "Anti-Tamper Shield Enabled!" else "Anti-Tamper Shield Disabled"
                        )
                    }
                )
            }
        }

        // Row 5: Reboot & Power Off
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
                Text("Reboot", maxLines = 1, softWrap = false)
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
                Text("Power Off", maxLines = 1, softWrap = false)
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
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Bedtime & Study Lock Schedule", fontWeight = FontWeight.Bold)
                        Text(
                            text = String.format(
                                Locale.getDefault(),
                                "Locks apps %02d:%02d to %02d:%02d",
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

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            TimePickerDialog(
                                context,
                                { _, h, m ->
                                    viewModel.updateSchedule(
                                        activeChild.deviceId,
                                        activeChild.schedule.copy(startHour = h, startMinute = m)
                                    )
                                },
                                activeChild.schedule.startHour,
                                activeChild.schedule.startMinute,
                                true
                            ).show()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = String.format(Locale.getDefault(), "Start: %02d:%02d", activeChild.schedule.startHour, activeChild.schedule.startMinute),
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            TimePickerDialog(
                                context,
                                { _, h, m ->
                                    viewModel.updateSchedule(
                                        activeChild.deviceId,
                                        activeChild.schedule.copy(endHour = h, endMinute = m)
                                    )
                                },
                                activeChild.schedule.endHour,
                                activeChild.schedule.endMinute,
                                true
                            ).show()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = String.format(Locale.getDefault(), "End: %02d:%02d", activeChild.schedule.endHour, activeChild.schedule.endMinute),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SafeOrbitPinDialog(
    childName: String,
    onDismiss: () -> Unit,
    onResetAppPin: (String) -> Unit
) {
    var newPin by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("SafeOrbit App PIN ($childName)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Set a new 4-6 digit PIN for the SafeOrbit Child app, or remove it.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 6 && it.all { c -> c.isDigit() }) newPin = it },
                    label = { Text("New SafeOrbit App PIN (4-6 digits)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { onResetAppPin(newPin) },
                    enabled = newPin.length >= 4,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Set SafeOrbit App PIN")
                }
                OutlinedButton(
                    onClick = { onResetAppPin("") },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Remove SafeOrbit App PIN")
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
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
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(child.childName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(child.deviceModel, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                }
                AssistChip(
                    onClick = {},
                    label = { Text(if (child.isActuallyOnline) "Online" else "Offline • $lastSeenStr", maxLines = 1, softWrap = false) },
                    leadingIcon = {
                        Icon(
                            imageVector = if (child.isActuallyOnline) Icons.Rounded.Wifi else Icons.Rounded.CloudOff,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                item {
                    AssistChip(
                        onClick = {},
                        label = { Text("${child.batteryLevel}%${if (child.isCharging) " ⚡" else ""}", maxLines = 1, softWrap = false) },
                        leadingIcon = { Icon(Icons.Rounded.BatteryChargingFull, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }
                item {
                    AssistChip(
                        onClick = {},
                        label = { Text(if (child.shizukuActive) "Shizuku ON" else "Shizuku OFF", maxLines = 1, softWrap = false) },
                        leadingIcon = { Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }
                item {
                    AssistChip(
                        onClick = {},
                        label = { Text(if (child.adminActive) "Admin ON" else "Admin OFF", maxLines = 1, softWrap = false) },
                        leadingIcon = { Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }
            }

            Text(
                text = "Active App: ${child.currentAppLabel}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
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
        modifier = modifier.height(104.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun saveBitmapToGallery(context: Context, bitmap: Bitmap): Boolean {
    return try {
        val filename = "VigilantCare_${System.currentTimeMillis()}.jpg"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, filename)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/VigilantCare")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        resolver.openOutputStream(uri)?.use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
        true
    } catch (_: Exception) {
        false
    }
}
