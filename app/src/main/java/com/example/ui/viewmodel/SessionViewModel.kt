package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.UiState
import com.example.core.friendlyErrorMessage
import com.example.data.model.AppModulePermission
import com.example.data.model.RolePermission
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.repository.AuthAndSessionRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface SessionResolution {
    data object Loading : SessionResolution
    data object NeedsActivation : SessionResolution
    data class Suspended(val profile: UserProfile) : SessionResolution
    data class Active(
        val profile: UserProfile,
        val role: UserRole,
        val allowedModules: Set<String>
    ) : SessionResolution
    data class Error(val message: String) : SessionResolution
}

@OptIn(ExperimentalCoroutinesApi::class)
class SessionViewModel(
    private val authRepo: AuthAndSessionRepository,
    private val currentUserId: String,
    private val currentUserEmail: String?
) : ViewModel() {

    private val _activationState = MutableStateFlow<UiState<Unit>?>(null)
    val activationState: StateFlow<UiState<Unit>?> = _activationState.asStateFlow()

    init {
        if (currentUserEmail.equals(AuthAndSessionRepository.OWNER_EMAIL, ignoreCase = true)) {
            viewModelScope.launch {
                authRepo.bootstrapOwnerAndDefaultsIfEligible()
            }
        }
    }

    val sessionState: StateFlow<SessionResolution> = authRepo.observeUserProfile(currentUserId)
        .flatMapLatest { profile ->
            if (profile == null) {
                flowOf(SessionResolution.NeedsActivation)
            } else if (!profile.active) {
                flowOf(SessionResolution.Suspended(profile))
            } else {
                val role = UserRole.fromRaw(profile.role)
                authRepo.observeRolePermission(role.name).map { rolePerm: RolePermission? ->
                    val modules = if (role == UserRole.OWNER) {
                        AppModulePermission.entries.map { it.name }.toSet()
                    } else {
                        rolePerm?.allowedModules?.toSet()
                            ?: AppModulePermission.defaultPermissionsFor(role).toSet()
                    }
                    SessionResolution.Active(
                        profile = profile,
                        role = role,
                        allowedModules = modules
                    )
                }
            }
        }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            val root = fsErr ?: error
            Log.w(TAG, "Session observation error", root)
            emit(SessionResolution.Error(root.localizedMessage ?: "Failed to load account profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = SessionResolution.Loading
        )

    fun activateWithCredentials(schoolUserId: String, password: String, isHindi: Boolean) {
        viewModelScope.launch {
            _activationState.value = UiState.Loading
            val res = authRepo.claimAndActivateAccount(schoolUserId, password)
            _activationState.value = res.fold(
                onSuccess = { UiState.Success(Unit) },
                onFailure = { UiState.Error(friendlyErrorMessage(it, isHindi)) }
            )
        }
    }

    fun clearActivationFeedback() {
        _activationState.value = null
    }

    fun syncLanguageToProfile(language: String) {
        viewModelScope.launch {
            authRepo.updatePreferredLanguage(language)
        }
    }

    private companion object {
        const val TAG = "SessionVM"
    }
}
