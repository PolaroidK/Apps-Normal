package de.solvex.store.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.solvex.store.domain.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AdminViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<AdminUiState>(AdminUiState.Idle)
    val uiState: StateFlow<AdminUiState> = _uiState.asStateFlow()

    fun createUser(email: String, password: String, role: String, name: String) {
        if (_uiState.value == AdminUiState.Loading) return
        if (email.isBlank() || password.length < 6) {
            _uiState.value = AdminUiState.Error("Bitte valide E-Mail und Passwort (min. 6 Zeichen) eingeben")
            return
        }

        _uiState.value = AdminUiState.Loading
        viewModelScope.launch {
            val result = authRepository.createUser(email.trim(), password, role, name)
            if (result.isSuccess) {
                _uiState.value = AdminUiState.Success
            } else {
                _uiState.value = AdminUiState.Error(result.exceptionOrNull()?.message ?: "Fehler beim Erstellen des Benutzers")
            }
        }
    }

    fun resetState() {
        _uiState.value = AdminUiState.Idle
    }

    sealed interface AdminUiState {
        data object Idle : AdminUiState
        data object Loading : AdminUiState
        data object Success : AdminUiState
        data class Error(val message: String) : AdminUiState
    }
}
