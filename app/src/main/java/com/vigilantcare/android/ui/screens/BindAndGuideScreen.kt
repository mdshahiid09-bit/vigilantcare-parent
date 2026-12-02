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

    val qrLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        val contents = result.contents
        if (!contents.isNullOrBlank()) {
            viewModel.bindChildByCodeOrQr(contents) {
                onBoundNavigateDashboard()
            }
        }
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
                            Text("Connect Code")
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
                        Text("Scan QR")
                    }
                }
            }
        }

        // Connected Children Management List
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(child.childName, fontWeight = FontWeight.Bold)
                            Text("${child.deviceModel} • ${child.childEmail}", style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton(onClick = { viewModel.removeChildDevice(child.deviceId) }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Unlink Device",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }

        // Quick Setup Guide Card
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Child Device Setup Checklist", fontWeight = FontWeight.Bold)
                Text("1. Install SafeOrbit on child's phone and sign in with Google.", style = MaterialTheme.typography.bodySmall)
                Text("2. Tap Eye icon to reveal 8-digit code or show QR code.", style = MaterialTheme.typography.bodySmall)
                Text("3. Enable Shizuku + Auto-Grant All, Device Admin & Accessibility.", style = MaterialTheme.typography.bodySmall)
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
