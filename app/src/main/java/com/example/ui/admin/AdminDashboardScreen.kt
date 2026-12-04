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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.UiState
import com.example.core.tr
import com.example.data.local.PendingSyncActionEntity
import com.example.data.model.AppModulePermission
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.AuditLog
import com.example.data.model.Branch
import com.example.data.model.LeaveRequest
import com.example.data.model.LeaveStatus
import com.example.data.model.School
import com.example.data.model.SchoolWing
import com.example.data.model.Student
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.ui.components.ApkUpdateBanner
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.OfflineSyncBanner
import com.example.ui.components.StatMetricCard
import com.example.ui.theme.DayOnBlueContainer
import com.example.ui.theme.DayRoyalBlueContainer
import com.example.ui.theme.HostelOnTealContainer
import com.example.ui.theme.HostelTealContainer

@Composable
fun AdminDashboardScreen(
    currentProfile: UserProfile,
    currentRole: UserRole,
    allowedModules: Set<String>,
    schoolState: UiState<School?>,
    branchesState: UiState<List<Branch>>,
    studentsState: UiState<List<Student>>,
    cachedStudents: List<Student>,
    todayAttendance: List<AttendanceRecord>,
    leaveRequests: List<LeaveRequest>,
    pendingActions: List<PendingSyncActionEntity>,
    usersState: UiState<List<UserProfile>>,
    auditLogsState: UiState<List<AuditLog>>,
    selectedBranchId: String,
    selectedWingFilter: String,
    onSelectBranch: (String) -> Unit,
    onSelectWing: (String) -> Unit,
    onSyncNow: () -> Unit,
    onNavigateAttendance: () -> Unit,
    onNavigateLeaves: () -> Unit,
    onNavigateNotices: () -> Unit,
    onNavigateStudents: () -> Unit,
    onNavigateAddStudent: () -> Unit,
    onNavigateCsvImport: () -> Unit,
    onNavigateUsers: () -> Unit,
    onNavigateSetup: () -> Unit
) {
    val school = (schoolState as? UiState.Success)?.data
    val branches = (branchesState as? UiState.Success)?.data.orEmpty()
    val liveStudents = (studentsState as? UiState.Success)?.data
    val allStudents = liveStudents ?: cachedStudents
    val activeStudents = allStudents.filter {
        !it.deleted && (selectedBranchId == "ALL" || it.branchId == selectedBranchId)
    }
    val hostelCount = activeStudents.count { it.wing == SchoolWing.HOSTEL.name }
    val dayCount = activeStudents.count { it.wing == SchoolWing.DAY_SCHOLAR.name }
    val archivedCount = allStudents.count { it.deleted }
    val users = (usersState as? UiState.Success)?.data.orEmpty()
    val recentLogs = (auditLogsState as? UiState.Success)?.data.orEmpty().take(5)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = school?.let { if (it.hindiName.isNotBlank()) "${it.name} • ${it.hindiName}" else it.name }
                        ?: "VidyaSetu ERP",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${currentProfile.fullName} • ${tr(currentRole.labelEn, currentRole.labelHi)} • ${school?.activeAcademicYear ?: "2026-27"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            ApkUpdateBanner(school = school)
        }

        item {
            OfflineSyncBanner(
                pendingCount = pendingActions.size,
                onSyncNow = onSyncNow
            )
        }

        if (branches.size > 1) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedBranchId == "ALL",
                            onClick = { onSelectBranch("ALL") },
                            label = { Text(tr("All Branches", "सभी शाखाएं")) }
                        )
                    }
                    items(branches, key = { it.id }) { branch ->
                        FilterChip(
                            selected = selectedBranchId == branch.id,
                            onClick = { onSelectBranch(branch.id) },
                            label = { Text(branch.name) }
                        )
                    }
                }
            }
        }

        item {
            val filters = listOf(
                "ALL" to tr("All Wings", "दोनों विंग"),
                SchoolWing.HOSTEL.name to tr("ICSE Hostel", "ICSE हॉस्टल"),
                SchoolWing.DAY_SCHOLAR.name to tr("CBSE Day", "CBSE डे")
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filters) { (key, label) ->
                    FilterChip(
                        selected = selectedWingFilter == key,
                        onClick = { onSelectWing(key) },
                        label = { Text(label) }
                    )
                }
            }
        }

        if (studentsState is UiState.Loading && cachedStudents.isEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                }
            }
        } else {
            item {
                val filteredCount = when (selectedWingFilter) {
                    SchoolWing.HOSTEL.name -> hostelCount
                    SchoolWing.DAY_SCHOLAR.name -> dayCount
                    else -> activeStudents.size
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatMetricCard(
                        title = tr("Active Students", "सक्रिय छात्र"),
                        value = "$filteredCount",
                        subtitle = tr("Nursery – Class 8", "नर्सरी – कक्षा 8"),
                        icon = Icons.Filled.Group,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateStudents
                    )
                    StatMetricCard(
                        title = tr("Accounts", "सक्रिय खाते"),
                        value = "${users.count { it.active }}",
                        subtitle = tr("$archivedCount archived", "$archivedCount संग्रहीत"),
                        icon = Icons.Filled.Badge,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f),
                        onClick = if (AppModulePermission.USERS_MANAGE.name in allowedModules) onNavigateUsers else null
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatMetricCard(
                        title = tr("ICSE Hostel", "ICSE हॉस्टल"),
                        value = "$hostelCount",
                        subtitle = tr("Boarders", "आवासीय छात्र"),
                        icon = Icons.Filled.HomeWork,
                        containerColor = HostelTealContainer,
                        contentColor = HostelOnTealContainer,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onSelectWing(SchoolWing.HOSTEL.name)
                            onNavigateStudents()
                        }
                    )
                    StatMetricCard(
                        title = tr("CBSE Day", "CBSE डे"),
                        value = "$dayCount",
                        subtitle = tr("Day Scholars", "डे-स्कॉलर"),
                        icon = Icons.Filled.School,
                        containerColor = DayRoyalBlueContainer,
                        contentColor = DayOnBlueContainer,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onSelectWing(SchoolWing.DAY_SCHOLAR.name)
                            onNavigateStudents()
                        }
                    )
                }
            }
            item {
                val presentToday = todayAttendance.count { it.status == AttendanceStatus.PRESENT.name }
                val absentToday = todayAttendance.count { it.status == AttendanceStatus.ABSENT.name }
                val pendingLeaves = leaveRequests.count { it.status == LeaveStatus.PENDING.name }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatMetricCard(
                        title = tr("Today's Roll-Call", "आज की हाज़िरी"),
                        value = "$presentToday P",
                        subtitle = tr("$absentToday absent marked", "$absentToday अनुपस्थित"),
                        icon = Icons.Filled.FactCheck,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.weight(1f),
                        onClick = if (AppModulePermission.ATTENDANCE_MARK.name in allowedModules) onNavigateAttendance else null
                    )
                    StatMetricCard(
                        title = tr("Pending Leaves", "लंबित अवकाश"),
                        value = "$pendingLeaves",
                        subtitle = tr("${leaveRequests.size} total requests", "कुल ${leaveRequests.size} अनुरोध"),
                        icon = Icons.Filled.EventBusy,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateLeaves
                    )
                }
            }
        }

        item {
            Text(
                text = tr("Quick Actions", "त्वरित कार्य"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (AppModulePermission.ATTENDANCE_MARK.name in allowedModules) {
                    item {
                        AssistChip(
                            onClick = onNavigateAttendance,
                            label = { Text(tr("Mark Roll-Call", "हाज़िरी दर्ज करें")) },
                            leadingIcon = { Icon(Icons.Filled.FactCheck, null, Modifier.size(18.dp)) },
                            modifier = Modifier.testTag("quick_mark_attendance")
                        )
                    }
                }
                item {
                    AssistChip(
                        onClick = onNavigateLeaves,
                        label = { Text(tr("Leaves & Outings", "अवकाश / आउटिंग")) },
                        leadingIcon = { Icon(Icons.Filled.EventBusy, null, Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("quick_leaves")
                    )
                }
                item {
                    AssistChip(
                        onClick = onNavigateNotices,
                        label = { Text(tr("Notices", "सूचनाएं")) },
                        leadingIcon = { Icon(Icons.Filled.Campaign, null, Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("quick_notices")
                    )
                }
                if (AppModulePermission.STUDENTS_EDIT.name in allowedModules) {
                    item {
                        AssistChip(
                            onClick = onNavigateAddStudent,
                            label = { Text(tr("Enroll Student", "नया छात्र जोड़ें")) },
                            leadingIcon = { Icon(Icons.Filled.PersonAdd, null, Modifier.size(18.dp)) },
                            modifier = Modifier.testTag("quick_add_student")
                        )
                    }
                }
                if (AppModulePermission.EXCEL_IMPORT.name in allowedModules) {
                    item {
                        AssistChip(
                            onClick = onNavigateCsvImport,
                            label = { Text(tr("Import CSV/Excel", "एक्सेल इम्पोर्ट")) },
                            leadingIcon = { Icon(Icons.Filled.UploadFile, null, Modifier.size(18.dp)) },
                            modifier = Modifier.testTag("quick_import_csv")
                        )
                    }
                }
                if (AppModulePermission.USERS_MANAGE.name in allowedModules) {
                    item {
                        AssistChip(
                            onClick = onNavigateUsers,
                            label = { Text(tr("Issue Parent/Staff ID", "यूज़र आईडी बनाएं")) },
                            leadingIcon = { Icon(Icons.Filled.Badge, null, Modifier.size(18.dp)) },
                            modifier = Modifier.testTag("quick_issue_id")
                        )
                    }
                }
                if (AppModulePermission.SETUP_MANAGE.name in allowedModules) {
                    item {
                        AssistChip(
                            onClick = onNavigateSetup,
                            label = { Text(tr("Classes & RBAC", "कक्षाएं व अनुमतियाँ")) },
                            leadingIcon = { Icon(Icons.Filled.Settings, null, Modifier.size(18.dp)) },
                            modifier = Modifier.testTag("quick_setup")
                        )
                    }
                }
            }
        }

        if (currentRole == UserRole.DRIVER) {
            item {
                val routeCount = activeStudents.count { it.transportRouteTag.isNotBlank() }
                EmptyStateCard(
                    icon = Icons.Filled.DirectionsBus,
                    title = tr("Transport Roster Ready", "परिवहन सूची तैयार"),
                    subtitle = tr(
                        "$routeCount students assigned to transport routes. Full route trip tracking arrives in Phase 6.",
                        "$routeCount छात्रों के बस रूट दर्ज हैं। लाइव ट्रिप लॉग अगले चरण में आएगा।"
                    ),
                    actionLabel = tr("View Students", "छात्र देखें"),
                    onAction = onNavigateStudents
                )
            }
        }

        if (AppModulePermission.AUDIT_VIEW.name in allowedModules) {
            item {
                Text(
                    text = tr("Recent Audit Trail", "हाल की गतिविधियाँ"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (recentLogs.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.History,
                        title = tr("No Activity Yet", "अभी कोई गतिविधि नहीं"),
                        subtitle = tr(
                            "Every student enrollment, credential issuance, and permission change is logged here.",
                            "हर छात्र नामांकन, आईडी निर्माण और बदलाव यहाँ रिकॉर्ड होता है।"
                        )
                    )
                }
            } else {
                items(recentLogs, key = { it.id }) { log ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = log.action,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = log.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "${log.actorName} (${log.actorRole})",
                                    style = MaterialTheme.typography.labelSmall,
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
