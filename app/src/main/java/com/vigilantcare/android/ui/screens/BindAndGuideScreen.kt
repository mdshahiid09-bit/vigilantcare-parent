package com.vigilantcare.android.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.vigilantcare.android.model.ChildDeviceModel
import com.vigilantcare.android.viewmodel.ParentViewModel

@Composable
fun ParentBindAndGuideScreen(
    viewModel: ParentViewModel,
    onBoundNavigateDashboard: () -> Unit
) {
    val children by viewModel.children.collectAsState()
    val isBinding by viewModel.isBinding.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()

    var codeInput by remember { mutableStateOf("") }
    var childToDisconnect by remember { mutableStateOf<ChildDeviceModel?>(null) }

    val qrLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        val contents = result.contents
        if (!contents.isNullOrBlank()) {
            viewModel.bindChildByCodeOrQr(contents) {
                onBoundNavigateDashboard()
            }
        }
    }

    childToDisconnect?.let { target ->
        AlertDialog(
            onDismissRequest = { childToDisconnect = null },
            icon = { Icon(Icons.Rounded.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Disconnect Child Device?") },
            text = {
                Text("Are you sure you want to disconnect ${target.childName} (${target.deviceModel})? All remote controls and live tracking for this device will stop.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.removeChildDevice(target.deviceId)
                        childToDisconnect = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Disconnect")
                }
            },
            dismissButton = {
                TextButton(onClick = { childToDisconnect = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Pair New Child Device", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

        Card(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    "Enter the 8-digit pairing code shown on your child's SafeOrbit app, or scan their encrypted QR code.",
                    style = MaterialTheme.typography.bodyMedium
                )

                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { if (it.length <= 12) codeInput = it.uppercase() },
                    label = { Text("Child 8-Digit Code (e.g. K9P2-84LM)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            viewModel.bindChildByCodeOrQr(codeInput) {
                                codeInput = ""
                                onBoundNavigateDashboard()
                            }
                        },
                        enabled = !isBinding && codeInput.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                    ) {
                        if (isBinding) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.Link, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Connect", maxLines = 1, softWrap = false)
                        }
                    }

                    FilledTonalButton(
                        onClick = {
                            val opts = ScanOptions().apply {
                                setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                                setPrompt("Scan SafeOrbit Child QR Code")
                                setBeepEnabled(true)
                                setOrientationLocked(false)
                            }
                            qrLauncher.launch(opts)
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(50.dp)
                    ) {
                        Icon(Icons.Rounded.QrCodeScanner, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Scan QR", maxLines = 1, softWrap = false)
                    }
                }
            }
        }

        if (children.isNotEmpty()) {
            Text("Linked Child Devices (${children.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            children.forEach { child ->
                Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(child.childName, fontWeight = FontWeight.Bold)
                            Text(
                                text = "${if (child.isActuallyOnline) "● Online" else "○ Offline"} • ${child.deviceModel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (child.isActuallyOnline) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { childToDisconnect = child }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Disconnect Device",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }

        OutlinedButton(
            onClick = { viewModel.signOut() },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Sign Out (${currentUser?.email ?: "Parent"})")
        }
    }
}
