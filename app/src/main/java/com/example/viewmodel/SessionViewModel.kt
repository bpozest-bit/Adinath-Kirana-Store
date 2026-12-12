package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.KiranaRepository
import com.example.model.AdminCredential
import com.example.model.PortalRole
import com.example.model.StoreConfig
import com.example.model.UiState
import com.example.model.UserLink
import com.example.util.FormatUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SessionSnapshot(
    val storeConfig: StoreConfig?,
    val adminCredential: AdminCredential?,
    val userLink: UserLink?
)

class SessionViewModel(
    private val repository: KiranaRepository,
    private val currentUserId: String
) : ViewModel() {

    val sessionState: StateFlow<UiState<SessionSnapshot>> = combine(
        repository.observeStoreConfig(),
        repository.observeAdminCredential(currentUserId),
        repository.observeUserLink(currentUserId)
    ) { store, admin, link ->
        UiState.Success(SessionSnapshot(storeConfig = store, adminCredential = admin, userLink = link)) as UiState<SessionSnapshot>
    }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(UiState.Error((fsErr ?: error).localizedMessage ?: "Failed to load session"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private val _activeRole = MutableStateFlow(PortalRole.NONE)
    val activeRole: StateFlow<PortalRole> = _activeRole.asStateFlow()

    private val _customerMobile = MutableStateFlow("")
    val customerMobile: StateFlow<String> = _customerMobile.asStateFlow()

    private val _actionLoading = MutableStateFlow(false)
    val actionLoading: StateFlow<Boolean> = _actionLoading.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureDefaultStoreAndAdminInitialized()
        }
    }

    private var suppressAutoRestore = false

    fun loginWithMobileAndPin(mobileRaw: String, pin: String) {
        suppressAutoRestore = true
        _actionLoading.value = true
        _actionError.value = null
        viewModelScope.launch {
            val res = repository.loginWithMobileAndPin(mobileRaw, pin)
            _actionLoading.value = false
            res.onSuccess { (role, normalizedMobile) ->
                suppressAutoRestore = false
                if (role == PortalRole.CUSTOMER) {
                    _customerMobile.value = normalizedMobile
                }
                _activeRole.value = role
            }.onFailure { err ->
                _actionError.value = err.localizedMessage ?: "Login failed"
            }
        }
    }

    fun restoreLinkedSessionIfPresent(link: UserLink?) {
        if (suppressAutoRestore || _actionLoading.value) return
        if (link != null && FormatUtils.isValidIndianMobile(link.mobile) && link.pinHash.length == 64) {
            if (_activeRole.value == PortalRole.NONE) {
                val role = PortalRole.fromWire(link.role)
                if (role == PortalRole.CUSTOMER) {
                    _customerMobile.value = link.mobile
                    _activeRole.value = PortalRole.CUSTOMER
                } else if (role == PortalRole.ADMIN) {
                    _activeRole.value = PortalRole.ADMIN
                }
            }
        }
    }

    fun switchRolePortal() {
        suppressAutoRestore = true
        _actionError.value = null
        _activeRole.value = PortalRole.NONE
    }

    fun clearError() {
        _actionError.value = null
    }
}
