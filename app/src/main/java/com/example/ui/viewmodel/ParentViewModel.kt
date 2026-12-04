package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.UiState
import com.example.core.friendlyErrorMessage
import com.example.data.model.Announcement
import com.example.data.model.AttendanceRecord
import com.example.data.model.LeaveRequest
import com.example.data.model.LeaveType
import com.example.data.model.School
import com.example.data.model.Student
import com.example.data.model.UserProfile
import com.example.data.repository.OperationsRepository
import com.example.data.repository.SchoolRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ParentViewModel(
    schoolRepo: SchoolRepository,
    private val opsRepo: OperationsRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _selectedStudentId = MutableStateFlow<String?>(null)
    val selectedStudentId: StateFlow<String?> = _selectedStudentId.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    val childrenState: StateFlow<UiState<List<Student>>> = schoolRepo.observeStudentsForParent(currentUserId)
        .map<List<Student>, UiState<List<Student>>> { children ->
            if (_selectedStudentId.value == null || children.none { it.id == _selectedStudentId.value }) {
                _selectedStudentId.value = children.firstOrNull()?.id
            }
            UiState.Success(children)
        }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            val root = fsErr ?: error
            Log.w(TAG, "Error observing parent's children", root)
            emit(UiState.Error(root.localizedMessage ?: "Unable to load linked child profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val schoolState: StateFlow<UiState<School?>> = schoolRepo.observeSchool()
        .asUiState("School info unavailable")

    val attendanceState: StateFlow<UiState<List<AttendanceRecord>>> =
        opsRepo.observeAttendanceForParent(currentUserId)
            .asUiState("Unable to load attendance history")

    val leaveRequestsState: StateFlow<UiState<List<LeaveRequest>>> =
        opsRepo.observeLeaveRequestsForParent(currentUserId)
            .asUiState("Unable to load leave requests")

    val announcementsState: StateFlow<UiState<List<Announcement>>> =
        opsRepo.observeAnnouncementsForParent()
            .asUiState("Unable to load notices")

    fun selectChild(studentId: String) {
        _selectedStudentId.value = studentId
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun submitLeaveRequest(
        student: Student,
        leaveType: LeaveType,
        startDate: String,
        endDate: String,
        reason: String,
        outingEscortName: String,
        actor: UserProfile,
        isHindi: Boolean,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            opsRepo.submitLeaveRequest(
                student = student,
                leaveType = leaveType,
                startDate = startDate,
                endDate = endDate,
                reason = reason,
                outingEscortName = outingEscortName,
                actor = actor
            ).fold(
                onSuccess = {
                    _actionMessage.value = if (isHindi) "अवकाश अनुरोध भेजा गया"
                    else "Leave request submitted for approval"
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
                    _actionMessage.value = if (isHindi) "सूचना पढ़ी गई"
                    else "Marked notice as read"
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
                emit(UiState.Error((fsErr ?: error).localizedMessage ?: fallbackError))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    private companion object {
        const val TAG = "ParentVM"
    }
}
