package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.UserProfile
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.BrandBlueContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.RoseDanger

@Composable
fun ProfileSettingsDialog(
    isGuestMode: Boolean,
    firebaseConfigured: Boolean,
    email: String,
    profile: UserProfile?,
    onDismiss: () -> Unit,
    onSave: (shopName: String, ownerName: String, phone: String, address: String, upiNote: String) -> Unit,
    onRequestSignIn: () -> Unit,
    onLoadSampleData: () -> Unit,
    onResetDemoData: () -> Unit,
    onSignOut: () -> Unit
) {
    var shopName by remember(profile) { mutableStateOf(profile?.shopName ?: "Ma Tara Digital Seva") }
    var ownerName by remember(profile) { mutableStateOf(profile?.ownerName ?: "") }
    var phone by remember(profile) { mutableStateOf(profile?.phone ?: "") }
    var address by remember(profile) { mutableStateOf(profile?.address ?: "") }
    var upiNote by remember(profile) { mutableStateOf(profile?.upiNote ?: "") }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Shop Profile & Branding", style = MaterialTheme.typography.titleLarge)
                        Text(
                            if (isGuestMode) "Stored locally on this device" else email,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "Close") }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isGuestMode) BrandBlueContainer.copy(alpha = 0.65f) else EmeraldContainer,
                    border = BorderStroke(1.dp, if (isGuestMode) BrandBlue.copy(alpha = 0.25f) else EmeraldOnContainer.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            if (isGuestMode) Icons.Rounded.CloudOff else Icons.Rounded.CloudDone,
                            null,
                            tint = if (isGuestMode) BrandBlue else EmeraldOnContainer
                        )
                        Text(
                            text = if (isGuestMode) {
                                "100% Local Mode: Your shop branding, Khata, expenses & Auto-Fill Vault stay private on this device."
                            } else {
                                "Cloud sync is active for your shop branding, Khata, expenses & Auto-Fill Vault."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isGuestMode) BrandBlue else EmeraldOnContainer
                        )
                    }
                }

                OutlinedTextField(value = shopName, onValueChange = { shopName = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Shop / Cafe Name *") }, singleLine = true)
                OutlinedTextField(value = ownerName, onValueChange = { ownerName = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Owner Name") }, singleLine = true)
                OutlinedTextField(value = phone, onValueChange = { phone = it.filter { c -> c.isDigit() || c == '+' }.take(14) }, modifier = Modifier.fillMaxWidth(), label = { Text("Shop Contact Phone") }, singleLine = true)
                OutlinedTextField(value = address, onValueChange = { address = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Shop Address / Market") }, singleLine = true)
                OutlinedTextField(value = upiNote, onValueChange = { upiNote = it }, modifier = Modifier.fillMaxWidth(), label = { Text("UPI ID / QR Payment Note") }, singleLine = true)

                Button(
                    onClick = {
                        onSave(shopName, ownerName, phone, address, upiNote)
                        onDismiss()
                    },
                    enabled = shopName.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) { Text(if (isGuestMode) "Save Locally" else "Save Shop Branding") }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                if (isGuestMode) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                onLoadSampleData()
                                onDismiss()
                            },
                            modifier = Modifier.weight(1f).height(48.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) { Text("Load Sample Data", style = MaterialTheme.typography.labelMedium) }
                        OutlinedButton(
                            onClick = {
                                onResetDemoData()
                                onDismiss()
                            },
                            modifier = Modifier.weight(1f).height(48.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) { Text("Reset Demo", style = MaterialTheme.typography.labelMedium) }
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onSignOut()
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = RoseDanger)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sign Out (Return to Demo Mode)")
                    }
                }
            }
        }
    }
}
