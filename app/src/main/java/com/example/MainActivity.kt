package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import com.example.core.LocalAppLanguage
import com.example.core.PreferencesStore
import com.example.core.ThemeModePreference
import com.example.core.UserAppPreferences
import com.example.core.tr
import com.example.data.local.AppDatabase
import com.example.data.model.UserRole
import com.example.data.repository.AuthAndSessionRepository
import com.example.data.repository.OperationsRepository
import com.example.data.repository.SchoolRepository
import com.example.ui.admin.AdminShell
import com.example.ui.auth.ActivationScreen
import com.example.ui.auth.AppLockScreen
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.CredentialAuthHelper
import com.example.ui.parent.ParentShell
import com.example.ui.theme.VidyaSetuTheme
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.ParentViewModel
import com.example.ui.viewmodel.SessionResolution
import com.example.ui.viewmodel.SessionViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val prefsStore = PreferencesStore(applicationContext)
        val localDb = Room.databaseBuilder(
            applicationContext,
            AppDatabase::class.java,
            "vidyasetu_offline.db"
        ).addMigrations(AppDatabase.MIGRATION_1_2).build()

        val databaseId = getString(R.string.firestore_database_id)
        val firestore = FirebaseFirestore.getInstance(databaseId).apply {
            firestoreSettings = firestoreSettings {
                setLocalCacheSettings(persistentCacheSettings {})
            }
        }

        setContent {
            val prefs by prefsStore.preferences.collectAsStateWithLifecycle(initialValue = UserAppPreferences())
            val isDark = when (prefs.themeMode) {
                ThemeModePreference.SYSTEM -> isSystemInDarkTheme()
                ThemeModePreference.DARK -> true
                ThemeModePreference.LIGHT -> false
            }

            CompositionLocalProvider(LocalAppLanguage provides prefs.language) {
                VidyaSetuTheme(
                    darkTheme = isDark,
                    isHindi = prefs.language == "hi",
                    largeText = prefs.largeText
                ) {
                    VidyaSetuRoot(
                        prefsStore = prefsStore,
                        preferences = prefs,
                        firestore = firestore,
                        localDb = localDb
                    )
                }
            }
        }
    }
}

@Composable
private fun VidyaSetuRoot(
    prefsStore: PreferencesStore,
    preferences: UserAppPreferences,
    firestore: FirebaseFirestore,
    localDb: AppDatabase
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            currentLanguage = preferences.language,
            onToggleLanguage = { lang -> scope.launch { prefsStore.setLanguage(lang) } },
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        val uid = user.uid
        var pinUnlocked by remember(uid, preferences.appLockPinHash) {
            mutableStateOf(preferences.appLockPinHash == null)
        }

        val handleSignOut: () -> Unit = {
            CredentialAuthHelper.signOut(credentialManager, scope) {
                currentUser = null
            }
        }

        if (!pinUnlocked && preferences.appLockPinHash != null) {
            AppLockScreen(
                expectedPinHash = preferences.appLockPinHash,
                onUnlocked = { pinUnlocked = true },
                onSignOut = handleSignOut
            )
        } else {
            key(uid) {
                AuthenticatedAppContent(
                    uid = uid,
                    email = user.email,
                    firestore = firestore,
                    localDb = localDb,
                    prefsStore = prefsStore,
                    preferences = preferences,
                    onSignOut = handleSignOut
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedAppContent(
    uid: String,
    email: String?,
    firestore: FirebaseFirestore,
    localDb: AppDatabase,
    prefsStore: PreferencesStore,
    preferences: UserAppPreferences,
    onSignOut: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val authRepo = remember(firestore) { AuthAndSessionRepository(firestore) }
    val schoolRepo = remember(firestore, localDb) { SchoolRepository(firestore, localDb.schoolDao()) }
    val opsRepo = remember(firestore, localDb) { OperationsRepository(firestore, localDb.schoolDao()) }

    val sessionViewModel: SessionViewModel = viewModel(
        key = "session_$uid",
        factory = viewModelFactory {
            initializer {
                checkNotNull(this[APPLICATION_KEY])
                SessionViewModel(authRepo, uid, email)
            }
        }
    )

    val sessionState by sessionViewModel.sessionState.collectAsStateWithLifecycle()
    val activationState by sessionViewModel.activationState.collectAsStateWithLifecycle()

    val updateLanguage: (String) -> Unit = { lang ->
        scope.launch {
            prefsStore.setLanguage(lang)
            sessionViewModel.syncLanguageToProfile(lang)
        }
    }

    when (val state = sessionState) {
        is SessionResolution.Loading -> {
            Box(
                modifier = Modifier.fillMaxSize().systemBarsPadding(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(12.dp))
                    Text(tr("Loading your school workspace...", "आपका स्कूल डैशबोर्ड लोड हो रहा है..."))
                }
            }
        }

        is SessionResolution.NeedsActivation -> {
            ActivationScreen(
                signedInEmail = email,
                activationState = activationState,
                currentLanguage = preferences.language,
                onToggleLanguage = { lang -> scope.launch { prefsStore.setLanguage(lang) } },
                onActivate = { schoolUserId, password, isHindi ->
                    sessionViewModel.activateWithCredentials(schoolUserId, password, isHindi)
                },
                onSignOut = onSignOut
            )
        }

        is SessionResolution.Suspended -> {
            Box(
                modifier = Modifier.fillMaxSize().systemBarsPadding().padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = tr("Account Suspended", "खाता निलंबित"),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = tr(
                            "Your access (${state.profile.schoolUserId}) has been paused by the school administration.",
                            "स्कूल प्रशासन द्वारा आपका खाता (${state.profile.schoolUserId}) अस्थायी रूप से रोका गया है।"
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Button(onClick = onSignOut) {
                        Text(tr("Sign Out", "लॉगआउट"))
                    }
                }
            }
        }

        is SessionResolution.Error -> {
            Box(
                modifier = Modifier.fillMaxSize().systemBarsPadding().padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = tr("Unable to Load Profile", "प्रोफ़ाइल लोड नहीं हो सकी"),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(state.message, style = MaterialTheme.typography.bodyMedium)
                    OutlinedButton(onClick = onSignOut) {
                        Text(tr("Sign Out", "लॉगआउट"))
                    }
                }
            }
        }

        is SessionResolution.Active -> {
            if (state.role == UserRole.PARENT) {
                val parentViewModel: ParentViewModel = viewModel(
                    key = "parent_$uid",
                    factory = viewModelFactory {
                        initializer {
                            ParentViewModel(schoolRepo, opsRepo, uid)
                        }
                    }
                )
                ParentShell(
                    viewModel = parentViewModel,
                    profile = state.profile,
                    preferences = preferences,
                    onSetLanguage = updateLanguage,
                    onSetThemeMode = { mode -> scope.launch { prefsStore.setThemeMode(mode) } },
                    onSetLargeText = { enabled -> scope.launch { prefsStore.setLargeText(enabled) } },
                    onSetPinHash = { hash -> scope.launch { prefsStore.setAppLockPinHash(hash) } },
                    onSignOut = onSignOut
                )
            } else {
                val adminViewModel: AdminViewModel = viewModel(
                    key = "admin_$uid",
                    factory = viewModelFactory {
                        initializer {
                            AdminViewModel(schoolRepo, authRepo, opsRepo, uid)
                        }
                    }
                )
                AdminShell(
                    viewModel = adminViewModel,
                    profile = state.profile,
                    role = state.role,
                    allowedModules = state.allowedModules,
                    preferences = preferences,
                    onSetLanguage = updateLanguage,
                    onSetThemeMode = { mode -> scope.launch { prefsStore.setThemeMode(mode) } },
                    onSetLargeText = { enabled -> scope.launch { prefsStore.setLargeText(enabled) } },
                    onSetPinHash = { hash -> scope.launch { prefsStore.setAppLockPinHash(hash) } },
                    onSelectBranch = { bId -> scope.launch { prefsStore.setSelectedBranch(bId) } },
                    onSelectWing = { w -> scope.launch { prefsStore.setSelectedWingFilter(w) } },
                    onSignOut = onSignOut
                )
            }
        }
    }
}
