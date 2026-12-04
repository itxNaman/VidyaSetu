package com.example.ui.parent

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ExternalActions
import com.example.core.ThemeModePreference
import com.example.core.UiState
import com.example.core.UserAppPreferences
import com.example.core.tr
import com.example.data.model.School
import com.example.data.model.SchoolWing
import com.example.data.model.Student
import com.example.data.model.UserProfile
import com.example.ui.admin.SettingsScreen
import com.example.ui.components.ApkUpdateBanner
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LanguageToggleChip
import com.example.ui.components.WingBadge
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.viewmodel.ParentViewModel

private enum class ParentTab(val titleEn: String, val titleHi: String) {
    HOME("My Child", "मेरा बच्चा"),
    SETTINGS("Settings", "सेटिंग्स")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ParentShell(
    viewModel: ParentViewModel,
    profile: UserProfile,
    preferences: UserAppPreferences,
    onSetLanguage: (String) -> Unit,
    onSetThemeMode: (ThemeModePreference) -> Unit,
    onSetLargeText: (Boolean) -> Unit,
    onSetPinHash: (String?) -> Unit,
    onSignOut: () -> Unit
) {
    val childrenState by viewModel.childrenState.collectAsStateWithLifecycle()
    val schoolState by viewModel.schoolState.collectAsStateWithLifecycle()
    val selectedChildId by viewModel.selectedStudentId.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(ParentTab.HOME) }
    val school = (schoolState as? UiState.Success)?.data

    if (currentTab != ParentTab.HOME) {
        BackHandler { currentTab = ParentTab.HOME }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = school?.name ?: "VidyaSetu",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Text(
                            text = "${profile.fullName} • ${profile.schoolUserId}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    LanguageToggleChip(
                        currentLanguage = preferences.language,
                        onToggle = onSetLanguage,
                        modifier = Modifier.padding(end = 12.dp)
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = currentTab == ParentTab.HOME,
                    onClick = { currentTab = ParentTab.HOME },
                    icon = { Icon(Icons.Filled.Home, contentDescription = null) },
                    label = { Text(tr(ParentTab.HOME.titleEn, ParentTab.HOME.titleHi)) }
                )
                NavigationBarItem(
                    selected = currentTab == ParentTab.SETTINGS,
                    onClick = { currentTab = ParentTab.SETTINGS },
                    icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                    label = { Text(tr(ParentTab.SETTINGS.titleEn, ParentTab.SETTINGS.titleHi)) }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentTab) {
                ParentTab.HOME -> ParentHomeContent(
                    childrenState = childrenState,
                    school = school,
                    selectedChildId = selectedChildId,
                    onSelectChild = { viewModel.selectChild(it) }
                )

                ParentTab.SETTINGS -> SettingsScreen(
                    profile = profile,
                    school = school,
                    preferences = preferences,
                    onSetLanguage = onSetLanguage,
                    onSetThemeMode = onSetThemeMode,
                    onSetLargeText = onSetLargeText,
                    onSetPinHash = onSetPinHash,
                    onSignOut = onSignOut
                )
            }
        }
    }
}

@Composable
private fun ParentHomeContent(
    childrenState: UiState<List<Student>>,
    school: School?,
    selectedChildId: String?,
    onSelectChild: (String) -> Unit
) {
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ApkUpdateBanner(school = school)
        }

        when (childrenState) {
            is UiState.Loading -> {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }

            is UiState.Error -> {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Shield,
                        title = tr("Unable to Load Child Data", "छात्र जानकारी लोड नहीं हो सकी"),
                        subtitle = childrenState.message
                    )
                }
            }

            is UiState.Success -> {
                val children = childrenState.data
                if (children.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.ChildCare,
                            title = tr("No Child Linked Yet", "अभी कोई बच्चा लिंक नहीं है"),
                            subtitle = tr(
                                "Ask the school office to link your child's admission profile to your User ID.",
                                "अपने बच्चे का प्रोफ़ाइल अपनी यूज़र आईडी से लिंक करने के लिए स्कूल कार्यालय से संपर्क करें।"
                            )
                        )
                    }
                } else {
                    if (children.size > 1) {
                        item {
                            Column {
                                Text(
                                    text = tr("Switch Child (${children.size})", "बच्चा बदलें (${children.size})"),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(6.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(children, key = { it.id }) { child ->
                                        FilterChip(
                                            selected = child.id == selectedChildId,
                                            onClick = { onSelectChild(child.id) },
                                            label = {
                                                Text("${child.fullName} (${child.board} ${child.className})")
                                            },
                                            modifier = Modifier.testTag("child_switch_${child.id}")
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val selectedChild = children.firstOrNull { it.id == selectedChildId } ?: children.first()

                    // Hero Card
                    item {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            shape = RoundedCornerShape(22.dp)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = selectedChild.fullName,
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${selectedChild.className} • ${tr("Section", "सेक्शन")} ${selectedChild.section}" +
                                                if (selectedChild.rollNo.isNotBlank()) " • Roll ${selectedChild.rollNo}" else "",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                    WingBadge(wing = selectedChild.wing)
                                }

                                Spacer(Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${tr("Adm No", "प्रवेश सं.")}: ${selectedChild.admissionNo}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontFamily = JetBrainsMonoFamily
                                    )
                                    if (selectedChild.houseName.isNotBlank()) {
                                        Text(
                                            text = "${tr("House", "हाउस")}: ${selectedChild.houseName}",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Wing-specific Card (Hostel vs Transport)
                    item {
                        val isHostel = selectedChild.wing == SchoolWing.HOSTEL.name
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isHostel) Icons.Filled.HomeWork else Icons.Filled.DirectionsBus,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(30.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = if (isHostel) tr("Boarding & Hostel Details (ICSE)", "हॉस्टल विवरण (ICSE)")
                                        else tr("Day Scholar Transport (CBSE)", "डे-स्कॉलर परिवहन (CBSE)"),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (isHostel) {
                                            selectedChild.hostelRoomTag.ifBlank {
                                                tr("Room assignment pending from Warden", "वार्डन द्वारा कमरा आवंटन लंबित")
                                            }
                                        } else {
                                            selectedChild.transportRouteTag.ifBlank {
                                                tr("Self / Parent drop & pickup", "स्वयं आना-जाना")
                                            }
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Health & Emergency Info Card
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.LocalHospital, null, tint = MaterialTheme.colorScheme.tertiary)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = tr("Health & Guardian Record", "स्वास्थ्य और अभिभावक विवरण"),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "${tr("Guardian", "अभिभावक")}: ${selectedChild.parentName} (${selectedChild.parentPhone})",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = "${tr("Emergency Contact", "आपातकालीन नंबर")}: ${selectedChild.emergencyContact}" +
                                        if (selectedChild.bloodGroup.isNotBlank()) " • ${tr("Blood", "ब्लड")}: ${selectedChild.bloodGroup}" else "",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (selectedChild.maskedAadhaar.isNotBlank()) {
                                    Text(
                                        text = "${tr("Aadhaar", "आधार")}: ${selectedChild.maskedAadhaar}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = JetBrainsMonoFamily
                                    )
                                }
                                if (selectedChild.allergies.isNotBlank()) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Filled.Warning, null, Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = "${tr("Allergy Alert", "एलर्जी चेतावनी")}: ${selectedChild.allergies}",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Emergency Call School Button
                    item {
                        Button(
                            onClick = { ExternalActions.dialPhone(context, school?.phone.orEmpty()) },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("emergency_call_school_button")
                        ) {
                            Icon(Icons.Filled.Call, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = tr("Emergency Call School", "आपातकालीन स्कूल कॉल"),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    // Privacy & Upcoming Modules Info Card (no dead buttons)
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Badge, null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = tr("Phase 1 Active • Next Updates", "चरण 1 सक्रिय • आगामी सुविधाएं"),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = tr(
                                        "Your account is strictly isolated to your linked child(ren). Upcoming phases will unlock Daily & Hostel Attendance, Zero-Fee UPI Receipts, Homework & ICSE/CBSE Report Cards, and Hostel Pocket-Money Wallet.",
                                        "आपका खाता केवल आपके जुड़े बच्चों तक सीमित है। अगले चरणों में दैनिक/हॉस्टल उपस्थिति, UPI शुल्क रसीद, होमवर्क, रिपोर्ट कार्ड और हॉस्टल वॉलेट जुड़ेंगे।"
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
