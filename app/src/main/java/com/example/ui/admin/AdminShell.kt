package com.example.ui.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ThemeModePreference
import com.example.core.UiState
import com.example.core.UserAppPreferences
import com.example.core.tr
import com.example.data.model.AppModulePermission
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.ui.components.LanguageToggleChip
import com.example.ui.viewmodel.AdminViewModel

private enum class AdminDestination(
    val titleEn: String,
    val titleHi: String,
    val icon: ImageVector,
    val requiredModule: String?
) {
    DASHBOARD("Home", "होम", Icons.Filled.Dashboard, null),
    ATTENDANCE("Roll-Call", "हाज़िरी", Icons.Filled.FactCheck, AppModulePermission.ATTENDANCE_MARK.name),
    STUDENTS("Students", "छात्र", Icons.Filled.Group, AppModulePermission.STUDENTS_VIEW.name),
    OPERATIONS("Notices", "सूचनाएं", Icons.Filled.Campaign, null),
    MANAGE("Manage", "प्रबंधन", Icons.Filled.Tune, null)
}

private enum class ManageSubTab(val labelEn: String, val labelHi: String) {
    ACCOUNTS("Staff & Parent IDs", "आईडी"),
    SETUP("School & RBAC", "सेटअप"),
    SETTINGS("Settings", "सेटिंग्स")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminShell(
    viewModel: AdminViewModel,
    profile: UserProfile,
    role: UserRole,
    allowedModules: Set<String>,
    preferences: UserAppPreferences,
    onSetLanguage: (String) -> Unit,
    onSetThemeMode: (ThemeModePreference) -> Unit,
    onSetLargeText: (Boolean) -> Unit,
    onSetPinHash: (String?) -> Unit,
    onSelectBranch: (String) -> Unit,
    onSelectWing: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val schoolState by viewModel.schoolState.collectAsStateWithLifecycle()
    val branchesState by viewModel.branchesState.collectAsStateWithLifecycle()
    val classesState by viewModel.classesState.collectAsStateWithLifecycle()
    val studentsState by viewModel.studentsState.collectAsStateWithLifecycle()
    val cachedStudents by viewModel.offlineCachedStudents.collectAsStateWithLifecycle()
    val selectedDateKey by viewModel.selectedDateKey.collectAsStateWithLifecycle()
    val attendanceState by viewModel.attendanceState.collectAsStateWithLifecycle()
    val cachedAttendance by viewModel.offlineCachedAttendance.collectAsStateWithLifecycle()
    val leaveRequestsState by viewModel.leaveRequestsState.collectAsStateWithLifecycle()
    val announcementsState by viewModel.announcementsState.collectAsStateWithLifecycle()
    val pendingActions by viewModel.pendingSyncActions.collectAsStateWithLifecycle()
    val usersState by viewModel.usersState.collectAsStateWithLifecycle()
    val claimsState by viewModel.claimsState.collectAsStateWithLifecycle()
    val rolePermsState by viewModel.rolePermissionsState.collectAsStateWithLifecycle()
    val auditLogsState by viewModel.auditLogsState.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()

    val isHindi = preferences.language == "hi"
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(actionMessage) {
        val msg = actionMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    val destinations = remember(allowedModules) {
        AdminDestination.entries.filter { dest ->
            dest.requiredModule == null || dest.requiredModule in allowedModules
        }
    }
    var currentTab by remember { mutableStateOf(AdminDestination.DASHBOARD) }
    var opsSubTab by remember { mutableIntStateOf(0) } // 0 = Leaves, 1 = Notices
    var manageSubTab by remember { mutableStateOf(ManageSubTab.SETTINGS) }
    var triggerAddStudent by remember { mutableStateOf(false) }
    var triggerCsvImport by remember { mutableStateOf(false) }

    val availableManageTabs = remember(allowedModules) {
        buildList {
            if (AppModulePermission.USERS_MANAGE.name in allowedModules) add(ManageSubTab.ACCOUNTS)
            if (AppModulePermission.SETUP_MANAGE.name in allowedModules) add(ManageSubTab.SETUP)
            add(ManageSubTab.SETTINGS)
        }
    }

    LaunchedEffect(availableManageTabs) {
        if (manageSubTab !in availableManageTabs) {
            manageSubTab = availableManageTabs.first()
        }
    }

    if (currentTab != AdminDestination.DASHBOARD) {
        BackHandler { currentTab = AdminDestination.DASHBOARD }
    }

    val school = (schoolState as? UiState.Success)?.data
    val branches = (branchesState as? UiState.Success)?.data.orEmpty()
    val classes = (classesState as? UiState.Success)?.data.orEmpty()
    val students = (studentsState as? UiState.Success)?.data ?: cachedStudents
    val attendance = (attendanceState as? UiState.Success)?.data ?: cachedAttendance
    val leaveRequests = (leaveRequestsState as? UiState.Success)?.data.orEmpty()
    val announcements = (announcementsState as? UiState.Success)?.data.orEmpty()
    val rolePermissions = (rolePermsState as? UiState.Success)?.data.orEmpty()
    val auditLogs = (auditLogsState as? UiState.Success)?.data.orEmpty()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = tr(currentTab.titleEn, currentTab.titleHi),
                            fontWeight = FontWeight.Bold
                        )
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
                if (!useRail) {
                    NavigationBar {
                        destinations.forEach { dest ->
                            NavigationBarItem(
                                selected = currentTab == dest,
                                onClick = { currentTab = dest },
                                icon = { Icon(dest.icon, contentDescription = tr(dest.titleEn, dest.titleHi)) },
                                label = { Text(tr(dest.titleEn, dest.titleHi), maxLines = 1) },
                                modifier = Modifier.testTag("nav_${dest.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        destinations.forEach { dest ->
                            NavigationRailItem(
                                selected = currentTab == dest,
                                onClick = { currentTab = dest },
                                icon = { Icon(dest.icon, contentDescription = tr(dest.titleEn, dest.titleHi)) },
                                label = { Text(tr(dest.titleEn, dest.titleHi)) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (currentTab) {
                        AdminDestination.DASHBOARD -> AdminDashboardScreen(
                            currentProfile = profile,
                            currentRole = role,
                            allowedModules = allowedModules,
                            schoolState = schoolState,
                            branchesState = branchesState,
                            studentsState = studentsState,
                            cachedStudents = cachedStudents,
                            todayAttendance = attendance,
                            leaveRequests = leaveRequests,
                            pendingActions = pendingActions,
                            usersState = usersState,
                            auditLogsState = auditLogsState,
                            selectedBranchId = preferences.selectedBranchId,
                            selectedWingFilter = preferences.selectedWingFilter,
                            onSelectBranch = onSelectBranch,
                            onSelectWing = onSelectWing,
                            onSyncNow = { viewModel.syncOfflineQueue(profile, isHindi) },
                            onNavigateAttendance = { currentTab = AdminDestination.ATTENDANCE },
                            onNavigateLeaves = {
                                opsSubTab = 0
                                currentTab = AdminDestination.OPERATIONS
                            },
                            onNavigateNotices = {
                                opsSubTab = 1
                                currentTab = AdminDestination.OPERATIONS
                            },
                            onNavigateStudents = { currentTab = AdminDestination.STUDENTS },
                            onNavigateAddStudent = {
                                triggerAddStudent = true
                                currentTab = AdminDestination.STUDENTS
                            },
                            onNavigateCsvImport = {
                                triggerCsvImport = true
                                currentTab = AdminDestination.STUDENTS
                            },
                            onNavigateUsers = {
                                manageSubTab = ManageSubTab.ACCOUNTS
                                currentTab = AdminDestination.MANAGE
                            },
                            onNavigateSetup = {
                                manageSubTab = ManageSubTab.SETUP
                                currentTab = AdminDestination.MANAGE
                            }
                        )

                        AdminDestination.ATTENDANCE -> AttendanceRollCallScreen(
                            selectedDateKey = selectedDateKey,
                            selectedBranchId = preferences.selectedBranchId,
                            students = students,
                            existingRecords = attendance,
                            pendingActions = pendingActions,
                            onChangeDate = { viewModel.setSelectedDateKey(it) },
                            onSyncNow = { viewModel.syncOfflineQueue(profile, isHindi) },
                            onSaveBatch = { recs, queueOffline ->
                                viewModel.saveAttendanceBatch(recs, profile, queueOffline, isHindi)
                            }
                        )

                        AdminDestination.STUDENTS -> StudentDirectoryScreen(
                            allowedModules = allowedModules,
                            studentsState = studentsState,
                            cachedStudents = cachedStudents,
                            classes = classes,
                            pendingActions = pendingActions,
                            selectedBranchId = preferences.selectedBranchId,
                            selectedWingFilter = preferences.selectedWingFilter,
                            openAddDialogTrigger = triggerAddStudent,
                            openCsvDialogTrigger = triggerCsvImport,
                            onConsumeTriggers = {
                                triggerAddStudent = false
                                triggerCsvImport = false
                            },
                            onSelectWing = onSelectWing,
                            onSyncNow = { viewModel.syncOfflineQueue(profile, isHindi) },
                            onSaveStudent = { s, queueOffline ->
                                viewModel.saveStudent(s, profile, queueOffline, isHindi)
                            },
                            onArchiveOrRestore = { s, deleted ->
                                viewModel.archiveOrRestoreStudent(s, deleted, profile, isHindi)
                            },
                            onImportCsv = { list ->
                                viewModel.importCsvStudents(list, profile, isHindi)
                            }
                        )

                        AdminDestination.OPERATIONS -> LeavesAndNoticesScreen(
                            currentProfile = profile,
                            currentRole = role,
                            allowedModules = allowedModules,
                            selectedBranchId = preferences.selectedBranchId,
                            students = students,
                            leaveRequests = leaveRequests,
                            announcements = announcements,
                            initialSubTab = opsSubTab,
                            onReviewLeave = { req, status, note ->
                                viewModel.reviewLeaveRequest(req, status, note, profile, isHindi)
                            },
                            onPostAnnouncement = { t, tHi, b, bHi, aud, br, urg, pin ->
                                viewModel.postAnnouncement(t, tHi, b, bHi, aud, br, urg, pin, profile, isHindi)
                            },
                            onAcknowledgeAnnouncement = { annId ->
                                viewModel.acknowledgeAnnouncement(annId, isHindi)
                            },
                            onDeleteAnnouncement = { annId, title ->
                                viewModel.deleteAnnouncement(annId, title, profile, isHindi)
                            }
                        )

                        AdminDestination.MANAGE -> Column(modifier = Modifier.fillMaxSize()) {
                            if (availableManageTabs.size > 1) {
                                val selectedIdx = availableManageTabs.indexOf(manageSubTab).coerceAtLeast(0)
                                SecondaryTabRow(selectedTabIndex = selectedIdx) {
                                    availableManageTabs.forEach { tab ->
                                        Tab(
                                            selected = manageSubTab == tab,
                                            onClick = { manageSubTab = tab },
                                            text = { Text(tr(tab.labelEn, tab.labelHi), maxLines = 1) }
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                                when (manageSubTab) {
                                    ManageSubTab.ACCOUNTS -> UserAccountsScreen(
                                        school = school,
                                        branches = branches,
                                        students = students,
                                        usersState = usersState,
                                        claimsState = claimsState,
                                        onIssueClaim = { id, pass, name, phone, r, bIds, wing, stuIds, onSuccess ->
                                            viewModel.issueAccountClaim(
                                                schoolUserId = id,
                                                rawPassword = pass,
                                                fullName = name,
                                                phone = phone,
                                                role = r,
                                                branchIds = bIds,
                                                assignedWing = wing,
                                                linkedStudentIds = stuIds,
                                                actor = profile,
                                                isHindi = isHindi,
                                                onIssued = { issuedId -> onSuccess(issuedId, pass) }
                                            )
                                        },
                                        onToggleUserActive = { u, active ->
                                            viewModel.toggleUserActive(u, active, profile, isHindi)
                                        }
                                    )

                                    ManageSubTab.SETUP -> SchoolSetupScreen(
                                        allowedModules = allowedModules,
                                        school = school,
                                        branches = branches,
                                        classes = classes,
                                        rolePermissions = rolePermissions,
                                        auditLogs = auditLogs,
                                        onUpdateSchool = { n, hn, ph, upi, addr, yr, gh, vCode, vName ->
                                            viewModel.updateSchoolProfile(
                                                n, hn, ph, upi, addr, yr, gh, vCode, vName, profile, isHindi
                                            )
                                        },
                                        onCreateBranch = { n, c, city, ph ->
                                            viewModel.createBranch(n, c, city, ph, profile, isHindi)
                                        },
                                        onUpsertClass = { id, bId, w, cName, ord, sec, yr ->
                                            viewModel.upsertClass(id, bId, w, cName, ord, sec, yr, profile, isHindi)
                                        },
                                        onUpdateRolePermission = { rp, mods ->
                                            viewModel.updateRolePermission(rp, mods, profile, isHindi)
                                        },
                                        onReseedDefaults = { viewModel.reseedDefaultSchoolData(isHindi) }
                                    )

                                    ManageSubTab.SETTINGS -> SettingsScreen(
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
                }
            }
        }
    }
}
