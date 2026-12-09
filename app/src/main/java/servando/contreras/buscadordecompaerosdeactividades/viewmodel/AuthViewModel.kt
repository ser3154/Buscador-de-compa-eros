package servando.contreras.buscadordecompaerosdeactividades.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import servando.contreras.buscadordecompaerosdeactividades.CoincideApp
import servando.contreras.buscadordecompaerosdeactividades.domain.model.AuthRegistration
import servando.contreras.buscadordecompaerosdeactividades.domain.model.AuthResult
import servando.contreras.buscadordecompaerosdeactividades.domain.model.AuthUser
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.SessionRepository

class AuthViewModel(app: Application) : AndroidViewModel(app) {
    private val authRepository = getApplication<CoincideApp>().authRepository
    private val sessionRepository: SessionRepository = getApplication<CoincideApp>().sessionRepository

    var currentUser by mutableStateOf<AuthUser?>(null)
        private set

    var biometricEnabled by mutableStateOf(authRepository.biometricEnabled)
        private set

    var loginError by mutableStateOf<String?>(null)
        private set

    var registerError by mutableStateOf<String?>(null)
        private set

    var forgotPasswordError by mutableStateOf<String?>(null)
        private set

    var isSubmitting by mutableStateOf(false)
        private set

    fun showLoginError(message: String) {
        loginError = message
    }

    fun clearLoginError() {
        loginError = null
    }

    fun clearRegisterError() {
        registerError = null
    }

    fun clearForgotPasswordError() {
        forgotPasswordError = null
    }

    fun updateBiometric(enabled: Boolean) {
        authRepository.setBiometricEnabled(enabled)
        biometricEnabled = enabled
    }

    fun login(email: String, password: String, onSuccess: () -> Unit) {
        if (isSubmitting) return
        isSubmitting = true
        loginError = null
        viewModelScope.launch {
            try {
                when (val result = authRepository.login(email, password)) {
                    is AuthResult.Success -> completeAuthentication(result.value, onSuccess) { loginError = it }
                    is AuthResult.Failure -> loginError = result.message
                }
            } finally {
                isSubmitting = false
            }
        }
    }

    fun register(
        fullName: String, nickname: String, gender: String, email: String,
        birthDate: String, password: String, photoUri: String?,
        onSuccess: () -> Unit
    ) {
        if (isSubmitting) return
        isSubmitting = true
        registerError = null
        viewModelScope.launch {
            try {
                val registration = AuthRegistration(
                    fullName = fullName,
                    nickname = nickname,
                    gender = gender,
                    email = email,
                    birthDate = birthDate,
                    password = password,
                    photoUri = photoUri
                )
                when (val result = authRepository.register(registration)) {
                    is AuthResult.Success -> completeAuthentication(result.value, onSuccess) { registerError = it }
                    is AuthResult.Failure -> registerError = result.message
                }
            } finally {
                isSubmitting = false
            }
        }
    }

    fun loginWithBiometric(onSuccess: () -> Unit) {
        if (isSubmitting) return
        isSubmitting = true
        loginError = null
        viewModelScope.launch {
            try {
                when (val result = authRepository.loginWithBiometric()) {
                    is AuthResult.Success -> completeAuthentication(result.value, onSuccess) { loginError = it }
                    is AuthResult.Failure -> loginError = result.message
                }
            } finally {
                isSubmitting = false
            }
        }
    }

    fun resetPassword(email: String, onSuccess: () -> Unit) {
        if (isSubmitting) return
        isSubmitting = true
        forgotPasswordError = null
        viewModelScope.launch {
            try {
                when (val result = authRepository.resetPassword(email)) {
                    is AuthResult.Success -> onSuccess()
                    is AuthResult.Failure -> forgotPasswordError = result.message
                }
            } finally {
                isSubmitting = false
            }
        }
    }

    fun logout(onComplete: () -> Unit) {
        viewModelScope.launch {
            try {
                sessionRepository.closeSession()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // La sesión local de autenticación se limpia aunque falle la sincronización del perfil.
            }
            currentUser = null
            clearLoginError()
            clearRegisterError()
            clearForgotPasswordError()
            onComplete()
        }
    }

    private suspend fun completeAuthentication(
        user: AuthUser,
        onSuccess: () -> Unit,
        onSessionError: (String) -> Unit
    ) {
        try {
            sessionRepository.synchronizeAccount(user)
            currentUser = user
            onSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onSessionError("No se pudo sincronizar tu perfil. Intenta de nuevo.")
        }
    }
}
