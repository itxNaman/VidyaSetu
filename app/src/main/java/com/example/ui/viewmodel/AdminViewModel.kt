package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.UiState
import com.example.core.friendlyErrorMessage
import com.example.data.local.PendingSyncActionEntity
import com.example.data.model.AcademicClass
import com.example.data.model.AccountClaim
import com.example.data.model.AuditLog
import com.example.data.model.Branch
import com.example.data.model.Announcement
import com.example.data.model.AnnouncementAudience
import com.example.data.model.AttendanceRecord
import com.example.data.model.LeaveRequest
import com.example.data.model.LeaveStatus
import com.example.data.model.RolePermission
import com.example.data.model.School
import com.example.data.model.SchoolWing
import com.example.data.model.Student
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.repository.AuthAndSessionRepository
import com.example.data.repository.OperationsRepository
import com.example.data.repository.SchoolRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class AdminViewModel(
    private val schoolRepo: SchoolRepository,
    private val authRepo: AuthAndSessionRepository,
    private val opsRepo: OperationsRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _selectedDateKey = MutableStateFlow(OperationsRepository.todayDateKey())
    val selectedDateKey: StateFlow<String> = _selectedDateKey.asStateFlow()

    val schoolState: StateFlow<UiState<School?>> = schoolRepo.observeSchool()
        .asUiState("Failed to load school settings")

    val branchesState: StateFlow<UiState<List<Branch>>> = schoolRepo.observeBranches()
        .asUiState("Failed to load branches")

    val classesState: StateFlow<UiState<List<AcademicClass>>> = schoolRepo.observeAcademicClasses()
        .asUiState("Failed to load classes")

    val studentsState: StateFlow<UiState<List<Student>>> = schoolRepo.observeStudentsForStaff()
        .asUiState("Failed to load students")

    val offlineCachedStudents: StateFlow<List<Student>> = schoolRepo.observeOfflineCachedStudents()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val pendingSyncActions: StateFlow<List<PendingSyncActionEntity>> = schoolRepo.observePendingSyncActions()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val attendanceState: StateFlow<UiState<List<AttendanceRecord>>> = _selectedDateKey
        .flatMapLatest { date -> opsRepo.observeAttendanceByDate(date) }
        .asUiState("Failed to load attendance")

    val offlineCachedAttendance: StateFlow<List<AttendanceRecord>> = _selectedDateKey
        .flatMapLatest { date -> opsRepo.observeOfflineCachedAttendance(date) }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val leaveRequestsState: StateFlow<UiState<List<LeaveRequest>>> = opsRepo.observeLeaveRequestsForStaff()
        .asUiState("Failed to load leave requests")

    val announcementsState: StateFlow<UiState<List<Announcement>>> = opsRepo.observeAnnouncementsForStaff()
        .asUiState("Failed to load announcements")

    val usersState: StateFlow<UiState<List<UserProfile>>> = schoolRepo.observeUsers()
        .asUiState("Failed to load active accounts")

    val claimsState: StateFlow<UiState<List<AccountClaim>>> = schoolRepo.observeAccountClaims()
        .asUiState("Failed to load issued IDs")

    val rolePermissionsState: StateFlow<UiState<List<RolePermission>>> = schoolRepo.observeRolePermissions()
        .asUiState("Failed to load role matrix")

    val auditLogsState: StateFlow<UiState<List<AuditLog>>> = schoolRepo.observeAuditLogs()
        .asUiState("Failed to load audit logs")

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun setSelectedDateKey(dateKey: String) {
        if (dateKey.isNotBlank()) _selectedDateKey.value = dateKey.trim()
    }

    fun saveAttendanceBatch(
        records: List<AttendanceRecord>,
        actor: UserProfile,
        queueOfflineOnly: Boolean,
        isHindi: Boolean
    ) {
        viewModelScope.launch {
            opsRepo.saveAttendanceBatchOfflineCapable(records, actor, queueOfflineOnly).fold(
                onSuccess = { syncedLive ->
                    _actionMessage.value = if (syncedLive) {
                        if (isHindi) "${records.size} छात्रों की उपस्थिति सहेजी गई"
                        else "Saved attendance for ${records.size} student(s)"
                    } else {
                        if (isHindi) "ऑफ़लाइन उपस्थिति सहेजी गई — नेटवर्क पर सिंक होगी"
                        else "Saved offline attendance — will sync automatically"
                    }
                },
                onFailure = { e -> _actionMessage.value = friendlyErrorMessage(e, isHindi) }
            )
        }
    }

    fun reviewLeaveRequest(
        request: LeaveRequest,
        newStatus: LeaveStatus,
        reviewNote: String,
        actor: UserProfile,
        isHindi: Boolean
    ) {
        viewModelScope.launch {
            opsRepo.reviewLeaveRequest(request, newStatus, reviewNote, actor).fold(
                onSuccess = {
                    _actionMessage.value = if (newStatus == LeaveStatus.APPROVED) {
                        if (isHindi) "${request.studentName} का अवकाश स्वीकृत"
                        else "Approved leave for ${request.studentName}"
                    } else {
                        if (isHindi) "${request.studentName} का अवकाश अस्वीकृत"
                        else "Rejected leave for ${request.studentName}"
                    }
                },
                onFailure = { e -> _actionMessage.value = friendlyErrorMessage(e, isHindi) }
            )
        }
    }

    fun postAnnouncement(
        title: String,
        titleHi: String,
        body: String,
        bodyHi: String,
        audience: AnnouncementAudience,
        branchId: String,
        urgent: Boolean,
        pinned: Boolean,
        actor: UserProfile,
        isHindi: Boolean,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            opsRepo.postAnnouncement(title, titleHi, body, bodyHi, audience, branchId, urgent, pinned, actor).fold(
                onSuccess = {
                    _actionMessage.value = if (isHindi) "सूचना प्रकाशित हो गई" else "Notice published"
                    onDone()
                },
                onFailure = { e -> _actionMessage.value = friendlyErrorMessage(e, isHindi) }
            )
        }
    }

    fun acknowledgeAnnouncement(announcementId: String, isHindi: Boolean) {
        viewModelScope.launch {
            opsRepo.acknowledgeAnnouncement(announcementId).fold(
                onSuccess = {
                    _actionMessage.value = if (isHindi) "पढ़े जाने की पुष्टि हुई" else "Notice marked as read"
                },
                onFailure = { e -> _actionMessage.value = friendlyErrorMessage(e, isHindi) }
            )
        }
    }

    fun deleteAnnouncement(announcementId: String, title: String, actor: UserProfile, isHindi: Boolean) {
        viewModelScope.launch {
            opsRepo.deleteAnnouncement(announcementId, title, actor).fold(
                onSuccess = {
                    _actionMessage.value = if (isHindi) "सूचना हटाई गई" else "Notice removed"
                },
                onFailure = { e -> _actionMessage.value = friendlyErrorMessage(e, isHindi) }
            )
        }
    }

    fun saveStudent(
        student: Student,
        actor: UserProfile,
        queueOfflineOnly: Boolean,
        isHindi: Boolean,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = schoolRepo.saveStudentOfflineCapable(student, actor, queueOfflineOnly)
            res.fold(
                onSuccess = { syncedLive ->
                    _actionMessage.value = if (syncedLive) {
                        if (isHindi) "छात्र विवरण सहेजा गया" else "Student record saved"
                    } else {
                        if (isHindi) "ऑफ़लाइन कतार में सहेजा गया — नेटवर्क मिलते ही सिंक होगा"
                        else "Saved to offline queue — will sync automatically"
                    }
                    onDone()
                },
                onFailure = { e -> _actionMessage.value = friendlyErrorMessage(e, isHindi) }
            )
        }
    }

    fun archiveOrRestoreStudent(
        student: Student,
        deleted: Boolean,
        actor: UserProfile,
        isHindi: Boolean
    ) {
        viewModelScope.launch {
            schoolRepo.setStudentSoftDeleted(student, deleted, actor).fold(
                onSuccess = {
                    _actionMessage.value = if (deleted) {
                        if (isHindi) "छात्र को ट्रैश में भेजा गया (रीस्टोर उपलब्ध)"
                        else "Student moved to archive (can be restored)"
                    } else {
                        if (isHindi) "छात्र को पुनः सक्रिय किया गया" else "Student restored"
                    }
                },
                onFailure = { e -> _actionMessage.value = friendlyErrorMessage(e, isHindi) }
            )
        }
    }

    fun importCsvStudents(
        students: List<Student>,
        actor: UserProfile,
        isHindi: Boolean,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            schoolRepo.importStudentsBatch(students, actor).fold(
                onSuccess = { count ->
                    _actionMessage.value = if (isHindi) "$count छात्र सफलतापूर्वक इम्पोर्ट हुए"
                    else "Imported $count students successfully"
                    onDone()
                },
                onFailure = { e -> _actionMessage.value = friendlyErrorMessage(e, isHindi) }
            )
        }
    }

    fun syncOfflineQueue(actor: UserProfile, isHindi: Boolean) {
        viewModelScope.launch {
            schoolRepo.syncPendingQueue(actor).fold(
                onSuccess = { count ->
                    _actionMessage.value = if (isHindi) "$count ऑफ़लाइन बदलाव सिंक हो गए"
                    else "Synced $count offline item(s)"
                },
                onFailure = { e -> _actionMessage.value = friendlyErrorMessage(e, isHindi) }
            )
        }
    }

    fun issueAccountClaim(
        schoolUserId: String,
        rawPassword: String,
        fullName: String,
        phone: String,
        role: UserRole,
        branchIds: List<String>,
        assignedWing: String,
        linkedStudentIds: List<String>,
        actor: UserProfile,
        isHindi: Boolean,
        onIssued: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            schoolRepo.issueAccountClaim(
                rawSchoolUserId = schoolUserId,
                rawPassword = rawPassword,
                fullName = fullName,
                phone = phone,
                role = role,
                branchIds = branchIds,
                assignedWing = assignedWing,
                linkedStudentIds = linkedStudentIds,
                actor = actor
            ).fold(
                onSuccess = { issuedId ->
                    _actionMessage.value = if (isHindi) "लॉगिन आईडी $issuedId सहेजी गई"
                    else "Account ID $issuedId saved"
                    onIssued(issuedId)
                },
                onFailure = { e -> _actionMessage.value = friendlyErrorMessage(e, isHindi) }
            )
        }
    }

    fun toggleUserActive(targetUser: UserProfile, active: Boolean, actor: UserProfile, isHindi: Boolean) {
        viewModelScope.launch {
            schoolRepo.toggleUserActive(targetUser, active, actor).fold(
                onSuccess = {
                    _actionMessage.value = if (active) {
                        if (isHindi) "खाता सक्रिय किया गया" else "Account enabled"
                    } else {
                        if (isHindi) "खाता निलंबित किया गया" else "Account suspended"
                    }
                },
                onFailure = { e -> _actionMessage.value = friendlyErrorMessage(e, isHindi) }
            )
        }
    }

    fun updateRolePermission(
        rolePermission: RolePermission,
        allowedModules: List<String>,
        actor: UserProfile,
        isHindi: Boolean
    ) {
        viewModelScope.launch {
            schoolRepo.updateRolePermission(rolePermission, allowedModules, actor).fold(
                onSuccess = {
                    _actionMessage.value = if (isHindi) "भूमिका अनुमतियाँ अपडेट की गईं"
                    else "Updated ${rolePermission.roleName} permissions"
                },
                onFailure = { e -> _actionMessage.value = friendlyErrorMessage(e, isHindi) }
            )
        }
    }

    fun updateSchoolProfile(
        name: String,
        hindiName: String,
        phone: String,
        upiId: String,
        address: String,
        academicYear: String,
        githubReleaseUrl: String,
        latestApkVersionCode: Long,
        latestApkVersionName: String,
        actor: UserProfile,
        isHindi: Boolean
    ) {
        viewModelScope.launch {
            schoolRepo.updateSchoolProfile(
                name, hindiName, phone, upiId, address, academicYear,
                githubReleaseUrl, latestApkVersionCode, latestApkVersionName, actor
            ).fold(
                onSuccess = {
                    _actionMessage.value = if (isHindi) "स्कूल प्रोफ़ाइल अपडेट हो गई"
                    else "School profile saved"
                },
                onFailure = { e -> _actionMessage.value = friendlyErrorMessage(e, isHindi) }
            )
        }
    }

    fun createBranch(name: String, code: String, city: String, phone: String, actor: UserProfile, isHindi: Boolean) {
        viewModelScope.launch {
            schoolRepo.createBranch(name, code, city, phone, actor).fold(
                onSuccess = {
                    _actionMessage.value = if (isHindi) "नई शाखा जोड़ी गई" else "Branch added"
                },
                onFailure = { e -> _actionMessage.value = friendlyErrorMessage(e, isHindi) }
            )
        }
    }

    fun upsertClass(
        existingId: String?,
        branchId: String,
        wing: SchoolWing,
        className: String,
        sortOrder: Long,
        sectionsCsv: String,
        academicYear: String,
        actor: UserProfile,
        isHindi: Boolean
    ) {
        viewModelScope.launch {
            schoolRepo.upsertAcademicClass(
                existingId, branchId, wing, className, sortOrder, sectionsCsv, academicYear, actor
            ).fold(
                onSuccess = {
                    _actionMessage.value = if (isHindi) "कक्षा सहेजी गई" else "Class saved"
                },
                onFailure = { e -> _actionMessage.value = friendlyErrorMessage(e, isHindi) }
            )
        }
    }

    fun reseedDefaultSchoolData(isHindi: Boolean) {
        viewModelScope.launch {
            authRepo.seedDefaultSchoolStructuresIfMissing(currentUserId).fold(
                onSuccess = {
                    _actionMessage.value = if (isHindi) "डिफ़ॉल्ट कक्षाएं और भूमिकाएं तैयार हैं"
                    else "Default ICSE/CBSE classes & role matrix initialized"
                },
                onFailure = { e -> _actionMessage.value = friendlyErrorMessage(e, isHindi) }
            )
        }
    }

    private fun <T> Flow<T>.asUiState(fallbackError: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                val root = fsErr ?: error
                Log.w(TAG, fallbackError, root)
                emit(UiState.Error(root.localizedMessage ?: fallbackError))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    private companion object {
        const val TAG = "AdminVM"
    }
}
