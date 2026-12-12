package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.KiranaRepository
import com.example.model.PortalRole
import com.example.model.UiState
import com.example.ui.admin.AdminDashboardShell
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.UnifiedPinLoginScreen
import com.example.ui.auth.signOutUser
import com.example.ui.customer.CustomerPortalScreen
import com.example.ui.theme.AdinathiKiranaTheme
import com.example.viewmodel.AdminViewModel
import com.example.viewmodel.CustomerViewModel
import com.example.viewmodel.SessionViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AdinathiKiranaTheme {
                AppNavigation()
            }
        }
    }
}

@Composable
fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser
    var pendingMobileLogin by remember { mutableStateOf<Pair<String, String>?>(null) }

    if (user == null) {
        AuthScreen(
            onAuthSuccess = {},
            onPendingMobilePinSubmit = { mobile, pin ->
                pendingMobileLogin = mobile to pin
            }
        )
    } else {
        key(user.uid) {
            AuthenticatedRoot(
                currentUserId = user.uid,
                pendingLogin = pendingMobileLogin,
                onConsumePendingLogin = { pendingMobileLogin = null }
            )
        }
    }
}

@Composable
private fun AuthenticatedRoot(
    currentUserId: String,
    pendingLogin: Pair<String, String>?,
    onConsumePendingLogin: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val sessionViewModel: SessionViewModel = viewModel(
        key = "session_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = KiranaRepository.createConfiguredFirestore(app.getString(R.string.firestore_database_id))
                SessionViewModel(KiranaRepository(db), currentUserId)
            }
        }
    )

    val sessionState by sessionViewModel.sessionState.collectAsStateWithLifecycle()
    val activeRole by sessionViewModel.activeRole.collectAsStateWithLifecycle()
    val customerMobile by sessionViewModel.customerMobile.collectAsStateWithLifecycle()
    val actionLoading by sessionViewModel.actionLoading.collectAsStateWithLifecycle()
    val actionError by sessionViewModel.actionError.collectAsStateWithLifecycle()

    val onSignOut: () -> Unit = {
        onConsumePendingLogin()
        signOutUser(credentialManager = credentialManager, scope = scope)
    }

    when (val state = sessionState) {
        is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(state.message)
            }
        }
        is UiState.Success -> {
            val snap = state.data
            LaunchedEffect(snap.userLink, pendingLogin) {
                val pending = pendingLogin
                if (pending != null) {
                    onConsumePendingLogin()
                    sessionViewModel.loginWithMobileAndPin(pending.first, pending.second)
                } else {
                    sessionViewModel.restoreLinkedSessionIfPresent(snap.userLink)
                }
            }

            when (activeRole) {
                PortalRole.NONE -> {
                    UnifiedPinLoginScreen(
                        storeConfig = snap.storeConfig,
                        isBusy = actionLoading,
                        errorMessage = actionError,
                        onLogin = { mobile, pin ->
                            sessionViewModel.loginWithMobileAndPin(mobile, pin)
                        },
                        onSignOut = onSignOut
                    )
                }
                PortalRole.ADMIN -> {
                    val adminViewModel: AdminViewModel = viewModel(
                        key = "admin_$currentUserId",
                        factory = viewModelFactory {
                            initializer {
                                val app = checkNotNull(this[APPLICATION_KEY])
                                val db = KiranaRepository.createConfiguredFirestore(app.getString(R.string.firestore_database_id))
                                AdminViewModel(KiranaRepository(db), currentUserId)
                            }
                        }
                    )
                    AdminDashboardShell(
                        viewModel = adminViewModel,
                        onSwitchPortal = { sessionViewModel.switchRolePortal() },
                        onSignOut = onSignOut
                    )
                }
                PortalRole.CUSTOMER -> {
                    val custViewModel: CustomerViewModel = viewModel(
                        key = "cust_${currentUserId}_$customerMobile",
                        factory = viewModelFactory {
                            initializer {
                                val app = checkNotNull(this[APPLICATION_KEY])
                                val db = KiranaRepository.createConfiguredFirestore(app.getString(R.string.firestore_database_id))
                                CustomerViewModel(KiranaRepository(db), customerMobile)
                            }
                        }
                    )
                    CustomerPortalScreen(
                        viewModel = custViewModel,
                        customerMobile = customerMobile,
                        onSwitchPortal = { sessionViewModel.switchRolePortal() },
                        onSignOut = onSignOut
                    )
                }
            }
        }
    }
}
