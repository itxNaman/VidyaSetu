package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.UiState
import com.example.data.model.School
import com.example.data.model.Student
import com.example.data.repository.SchoolRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class ParentViewModel(
    schoolRepo: SchoolRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _selectedStudentId = MutableStateFlow<String?>(null)
    val selectedStudentId: StateFlow<String?> = _selectedStudentId.asStateFlow()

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
        .map<School?, UiState<School?>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(UiState.Error((fsErr ?: error).localizedMessage ?: "School info unavailable"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    fun selectChild(studentId: String) {
        _selectedStudentId.value = studentId
    }

    private companion object {
        const val TAG = "ParentVM"
    }
}
