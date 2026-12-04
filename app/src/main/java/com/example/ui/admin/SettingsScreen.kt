package com.example.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.CryptoUtils
import com.example.core.ExternalActions
import com.example.core.ThemeModePreference
import com.example.core.UserAppPreferences
import com.example.core.tr
import com.example.data.model.School
import com.example.data.model.UserProfile
import com.example.ui.components.ApkUpdateBanner

@Composable
fun SettingsScreen(
    profile: UserProfile,
    school: School?,
    preferences: UserAppPreferences,
    onSetLanguage: (String) -> Unit,
    onSetThemeMode: (ThemeModePreference) -> Unit,
    onSetLargeText: (Boolean) -> Unit,
    onSetPinHash: (String?) -> Unit,
    onSignOut: () -> Unit
) {
    var showPinDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ApkUpdateBanner(school = school)
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(profile.fullName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        "${profile.schoolUserId} • ${profile.role}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (profile.email.isNotBlank()) {
                        Text(profile.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(tr("Language & Display", "भाषा और डिस्प्ले"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = preferences.language == "en",
                            onClick = { onSetLanguage("en") },
                            label = { Text("English") }
                        )
                        FilterChip(
                            selected = preferences.language == "hi",
                            onClick = { onSetLanguage("hi") },
                            label = { Text("हिंदी (Hindi)") }
                        )
                    }

                    Text(tr("Theme", "थीम"), style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            ThemeModePreference.SYSTEM to tr("System", "सिस्टम"),
                            ThemeModePreference.LIGHT to tr("Light", "लाइट"),
                            ThemeModePreference.DARK to tr("Dark", "डार्क")
                        ).forEach { (mode, label) ->
                            FilterChip(
                                selected = preferences.themeMode == mode,
                                onClick = { onSetThemeMode(mode) },
                                label = { Text(label) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tr("Large Text Mode", "बड़ा फ़ॉन्ट मोड"), fontWeight = FontWeight.Medium)
                            Text(
                                tr("Easier reading for parents & seniors", "बड़े और स्पष्ट अक्षर"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = preferences.largeText,
                            onCheckedChange = onSetLargeText
                        )
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Lock, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(tr("App Lock (4-Digit PIN)", "ऐप लॉक (4-अंकीय पिन)"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { showPinDialog = true },
                            modifier = Modifier.weight(1f).testTag("configure_pin_button")
                        ) {
                            Text(
                                if (preferences.appLockPinHash == null) tr("Set PIN Lock", "पिन लॉक सेट करें")
                                else tr("Change PIN", "पिन बदलें")
                            )
                        }
                        if (preferences.appLockPinHash != null) {
                            TextButton(onClick = { onSetPinHash(null) }) {
                                Text(tr("Remove PIN", "पिन हटाएं"))
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.PrivacyTip, null, tint = MaterialTheme.colorScheme.tertiary)
                        Spacer(Modifier.width(8.dp))
                        Text(tr("Child Privacy & App Version", "बाल डेटा गोपनीयता और वर्ज़न"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = tr(
                            "Zero ads, zero third-party tracking, masked Aadhaar numbers, and strict server-side parent-child isolation (DPDP aligned). Installed APK v${ExternalActions.currentVersionName()} (Code ${ExternalActions.currentVersionCode()}).",
                            "कोई विज्ञापन नहीं, कोई थर्ड-पार्टी ट्रैकिंग नहीं, मास्क आधार और सर्वर-स्तरीय अभिभावक सुरक्षा। इंस्टॉल वर्ज़न v${ExternalActions.currentVersionName()}।"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Button(
                onClick = onSignOut,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.Filled.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(tr("Sign Out", "लॉगआउट करें"))
            }
        }
    }

    if (showPinDialog) {
        var newPin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text(tr("Set 4-Digit App PIN", "4-अंकीय ऐप पिन सेट करें")) },
            text = {
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { newPin = it.filter { ch -> ch.isDigit() }.take(4) },
                    label = { Text(tr("Enter 4 digits", "4 अंक दर्ज करें")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSetPinHash(CryptoUtils.hashPin(newPin))
                        showPinDialog = false
                    },
                    enabled = newPin.length == 4
                ) { Text(tr("Save PIN", "पिन सहेजें")) }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) { Text(tr("Cancel", "रद्द करें")) }
            }
        )
    }
}
