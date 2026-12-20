package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.BackupManager
import com.example.domain.AppLanguage
import com.example.domain.AppStrings
import com.example.domain.BusinessSettings
import com.example.domain.RentalCalculator
import com.example.ui.GmAppData
import com.example.ui.components.SectionTitle
import com.example.ui.components.SimpleConfirmDialog
import com.example.ui.theme.DangerRed
import com.example.ui.theme.Gold700
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBlue900
import com.example.ui.theme.SuccessGreen

@Composable
fun BackupSettingsScreen(
    data: GmAppData,
    strings: AppStrings,
    isSignedIn: Boolean,
    userEmail: String,
    hasLocalRecordsToUpload: Boolean,
    autoBackupEnabled: Boolean,
    lastAutoBackupTime: String,
    pinEnabled: Boolean,
    onBack: () -> Unit,
    onToggleLanguage: () -> Unit,
    onSaveSettings: (BusinessSettings) -> Unit,
    onToggleAutoBackup: (Boolean) -> Unit,
    onSaveLocalBackupNow: () -> Unit,
    onSaveCloudBackup: (String) -> Unit,
    onRestoreJson: (String) -> Unit,
    onSetPin: (String) -> Unit,
    onDisablePin: () -> Unit,
    onSignInClick: () -> Unit,
    onUploadLocalToCloud: () -> Unit,
    onSignOut: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val isMarathi = strings.language == AppLanguage.MARATHI

    var bizName by remember(data.settings.businessName) { mutableStateOf(data.settings.businessName.ifBlank { "GM ENTERPRISES" }) }
    var ownerName by remember(data.settings.ownerName) { mutableStateOf(data.settings.ownerName) }
    var phone by remember(data.settings.phone) { mutableStateOf(data.settings.phone) }
    var address by remember(data.settings.address) { mutableStateOf(data.settings.address) }
    var gst by remember(data.settings.gstNumber) { mutableStateOf(data.settings.gstNumber) }
    var terms by remember(data.settings.defaultTerms) { mutableStateOf(data.settings.defaultTerms) }

    var showPinDialog by remember { mutableStateOf(false) }
    var pendingRestoreJson by remember { mutableStateOf<String?>(null) }

    // Zero-permission Storage Access Framework JSON Backup Export
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            try {
                val json = BackupManager.serializeToJson(data.toBackupBundle())
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
            } catch (_: Exception) {
            }
        }
    }

    // Zero-permission Storage Access Framework JSON Backup Restore
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val content = context.contentResolver.openInputStream(uri)?.use { inp ->
                    inp.bufferedReader().readText()
                }
                if (!content.isNullOrBlank()) {
                    pendingRestoreJson = content
                }
            } catch (_: Exception) {
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(RoyalBlue900)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = PureWhite)
            }
            Text(strings.backupSecurityTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = PureWhite)
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Account & Language
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (isSignedIn) {
                            Text(userEmail.ifBlank { "Signed-in Owner" }, fontWeight = FontWeight.Bold)
                            Text(
                                text = if (isMarathi) "क्लाउड सिंक सुरू आहे" else "Cloud sync active",
                                style = MaterialTheme.typography.bodySmall,
                                color = SuccessGreen
                            )
                            if (hasLocalRecordsToUpload) {
                                Button(
                                    onClick = onUploadLocalToCloud,
                                    colors = ButtonDefaults.buttonColors(containerColor = Gold700, contentColor = PureWhite),
                                    modifier = Modifier.fillMaxWidth().testTag("upload_local_to_cloud_button")
                                ) {
                                    Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (isMarathi) "स्थानिक डेटा क्लाउडवर सेव्ह करा" else "Upload Local Data to Cloud")
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = onToggleLanguage, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isMarathi) "English" else "मराठी")
                                }
                                OutlinedButton(
                                    onClick = onSignOut,
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed),
                                    modifier = Modifier.weight(1f).testTag("sign_out_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.signOut)
                                }
                            }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CloudOff, contentDescription = null, tint = Gold700, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = if (isMarathi) "ऑफलाइन मोड (फोनवर सुरक्षित)" else "Offline Mode (Saved on phone)",
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (isMarathi) "क्लाउड बॅकअपसाठी नंतर कधीही गुगलने लॉगिन करा." else "Sign in with Google anytime later for cloud backup & sync.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Button(
                                onClick = onSignInClick,
                                colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue900, contentColor = PureWhite),
                                modifier = Modifier.fillMaxWidth().testTag("settings_sign_in_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(strings.signInWithGoogle)
                            }
                            OutlinedButton(onClick = onToggleLanguage, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isMarathi) "English" else "मराठी")
                            }
                        }
                    }
                }
            }

            // Security - Admin PIN Lock
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = Gold700, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.adminPinLock, fontWeight = FontWeight.Bold)
                            }
                            Text(
                                if (pinEnabled) "Enabled (protects app launch)" else "Optional extra lock for staff devices",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (pinEnabled) {
                            TextButton(onClick = onDisablePin) { Text("Disable", color = DangerRed) }
                        } else {
                            Button(onClick = { showPinDialog = true }, colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue900)) {
                                Text("Set PIN")
                            }
                        }
                    }
                }
            }

            // Backup & Restore Actions
            item { SectionTitle("Backup & Restore") }
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Automatic Local Backup", fontWeight = FontWeight.SemiBold)
                                Text(
                                    if (lastAutoBackupTime.isNotBlank()) "Last: $lastAutoBackupTime" else "Saves automatically after changes",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = autoBackupEnabled, onCheckedChange = onToggleAutoBackup)
                        }

                        Button(
                            onClick = {
                                if (isSignedIn) {
                                    onSaveCloudBackup("Cloud Snapshot ${RentalCalculator.todayIso()}")
                                } else {
                                    onSignInClick()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue900),
                            modifier = Modifier.fillMaxWidth().testTag("cloud_backup_button")
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (isSignedIn) strings.cloudBackup
                                else if (isMarathi) "क्लाउड बॅकअपसाठी लॉगिन करा"
                                else "Sign in for Cloud Backup"
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onSaveLocalBackupNow, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.autoBackupNow, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { exportLauncher.launch("gm_enterprises_backup_${RentalCalculator.todayIso()}.json") },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Export", maxLines = 1)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.restoreBackup, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    BackupManager.readAutoLocalBackup(context)?.let { pendingRestoreJson = it }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Local Auto", maxLines = 1)
                            }
                        }
                    }
                }
            }

            if (data.backups.isNotEmpty()) {
                item { SectionTitle("Cloud Snapshots (${data.backups.size})") }
                items(data.backups.take(8), key = { it.id }) { bkp ->
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(bkp.label, fontWeight = FontWeight.Bold)
                                Text(
                                    "Cust: ${bkp.customerCount} • Mat: ${bkp.materialCount} • Bills: ${bkp.rentalCount} • Pay: ${bkp.paymentCount}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (bkp.payloadJson.isNotBlank()) {
                                TextButton(onClick = { pendingRestoreJson = bkp.payloadJson }) {
                                    Text("Restore", color = SuccessGreen)
                                }
                            }
                        }
                    }
                }
            }

            // Business Profile for PDF Bills
            item { SectionTitle(strings.businessProfile) }
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(value = bizName, onValueChange = { bizName = it }, label = { Text("Business Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = ownerName, onValueChange = { ownerName = it }, label = { Text("Owner Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Business Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text(strings.address) }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = gst, onValueChange = { gst = it }, label = { Text("GST Number (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = terms, onValueChange = { terms = it }, label = { Text("PDF Bill Terms") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                        Button(
                            onClick = {
                                onSaveSettings(
                                    data.settings.copy(
                                        businessName = bizName,
                                        ownerName = ownerName,
                                        phone = phone,
                                        address = address,
                                        gstNumber = gst,
                                        defaultTerms = terms
                                    )
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue900),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(strings.save) }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showPinDialog) {
        var newPin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("Set 4-Digit Admin PIN", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) newPin = it },
                    label = { Text("Enter 4 digits") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = newPin.length == 4,
                    onClick = {
                        onSetPin(newPin)
                        showPinDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue900)
                ) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showPinDialog = false }) { Text(strings.cancel) } }
        )
    }

    pendingRestoreJson?.let { json ->
        SimpleConfirmDialog(
            title = "Restore Backup?",
            message = "This will merge/restore business settings, customers, materials, rental bills, returns, and payments from the selected backup snapshot.",
            confirmText = strings.confirm,
            dismissText = strings.cancel,
            onConfirm = {
                pendingRestoreJson = null
                onRestoreJson(json)
            },
            onDismiss = { pendingRestoreJson = null }
        )
    }
}
