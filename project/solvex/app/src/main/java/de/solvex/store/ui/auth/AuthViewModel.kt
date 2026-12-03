package de.solvex.store.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.solvex.store.domain.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {

    val authStatus: StateFlow<AuthStatus> = authRepository.isUserLoggedIn
        .map { loggedIn -> if (loggedIn) AuthStatus.Authenticated else AuthStatus.Unauthenticated }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AuthStatus.Loading)

    val isAdmin: StateFlow<Boolean> = authRepository.isAdmin
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val currentUserEmail: String?
        get() = authRepository.currentUserEmail

    val currentUserGreetingName: String?
        get() = greetingNameFromEmail(authRepository.currentUserEmail)

    private val _loginState = MutableStateFlow<LoginState>(LoginState.Idle)
    val loginState: StateFlow<LoginState> = _loginState.asStateFlow()

    private val _changePasswordState = MutableStateFlow<ChangePasswordState>(ChangePasswordState.Idle)
    val changePasswordState: StateFlow<ChangePasswordState> = _changePasswordState.asStateFlow()

    fun login(email: String, password: String) {
        viewModelScope.launch {
            _loginState.value = LoginState.Loading
            val result = authRepository.login(email, password)
            if (result.isSuccess) {
                _loginState.value = LoginState.Success
            } else {
                val error = result.exceptionOrNull()
                val message = translateError(error)
                _loginState.value = LoginState.Error(message)
            }
        }
    }

    private fun translateError(error: Throwable?): String {
        return when (error) {
            is com.google.firebase.auth.FirebaseAuthInvalidCredentialsException,
            is com.google.firebase.auth.FirebaseAuthInvalidUserException -> {
                "E-Mail oder Passwort ist falsch. Bitte überprüfe deine Eingaben."
            }
            is com.google.firebase.FirebaseNetworkException -> {
                "Verbindung zum Server fehlgeschlagen. Bitte prüfe dein Internet."
            }
            else -> {
                "Ein unerwarteter Fehler ist aufgetreten. Bitte versuche es später erneut."
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            authRepository.logout()
        }
    }

    fun changePassword(currentPassword: String, newPassword: String, confirmPassword: String) {
        val validationError = validatePasswordChange(currentPassword, newPassword, confirmPassword)
        if (validationError != null) {
            _changePasswordState.value = ChangePasswordState.Error(validationError)
            return
        }

        viewModelScope.launch {
            _changePasswordState.value = ChangePasswordState.Loading
            val result = authRepository.changePassword(currentPassword, newPassword)
            _changePasswordState.value = if (result.isSuccess) {
                ChangePasswordState.Success
            } else {
                ChangePasswordState.Error(translatePasswordError(result.exceptionOrNull()))
            }
        }
    }

    fun resetChangePasswordState() {
        _changePasswordState.value = ChangePasswordState.Idle
    }

    fun bootstrapAdmin() {
        viewModelScope.launch {
            authRepository.bootstrapAdmin()
        }
    }

    sealed interface LoginState {
        data object Idle : LoginState
        data object Loading : LoginState
        data object Success : LoginState
        data class Error(val message: String) : LoginState
    }

    sealed interface ChangePasswordState {
        data object Idle : ChangePasswordState
        data object Loading : ChangePasswordState
        data object Success : ChangePasswordState
        data class Error(val message: String) : ChangePasswordState
    }

    private fun validatePasswordChange(
        currentPassword: String,
        newPassword: String,
        confirmPassword: String
    ): String? {
        return when {
            currentPassword.isBlank() -> "Bitte gib dein aktuelles Passwort ein."
            newPassword.length < 8 -> "Das neue Passwort muss mindestens 8 Zeichen lang sein."
            !newPassword.any { it.isDigit() } -> "Das neue Passwort muss mindestens eine Zahl enthalten."
            !newPassword.any { it.isLetter() } -> "Das neue Passwort muss mindestens einen Buchstaben enthalten."
            newPassword != confirmPassword -> "Die neuen Passwörter stimmen nicht überein."
            currentPassword == newPassword -> "Das neue Passwort muss sich vom aktuellen unterscheiden."
            else -> null
        }
    }

    private fun translatePasswordError(error: Throwable?): String {
        return when (error) {
            is com.google.firebase.auth.FirebaseAuthInvalidCredentialsException -> {
                "Das aktuelle Passwort ist nicht korrekt."
            }
            is com.google.firebase.auth.FirebaseAuthWeakPasswordException -> {
                "Das neue Passwort ist zu schwach."
            }
            is com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException -> {
                "Deine Sitzung ist abgelaufen. Bitte melde dich erneut an."
            }
            is com.google.firebase.FirebaseNetworkException -> {
                "Netzwerkfehler. Bitte prüfe deine Verbindung."
            }
            else -> {
                "Das Passwort konnte nicht geändert werden. Bitte versuche es erneut."
            }
        }
    }
}

internal fun greetingNameFromEmail(email: String?): String? {
    val firstName = email
        ?.substringBefore('@')
        ?.substringBefore('+')
        ?.split('.', '_', '-')
        ?.firstOrNull()
        ?.takeWhile(Char::isLetter)
        ?.takeIf { it.length >= 2 }
        ?: return null

    return firstName.lowercase().replaceFirstChar { it.titlecase() }
}

sealed interface AuthStatus {
    data object Loading : AuthStatus
    data object Authenticated : AuthStatus
    data object Unauthenticated : AuthStatus
}
