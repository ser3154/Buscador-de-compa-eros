package servando.contreras.buscadordecompaerosdeactividades.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import servando.contreras.buscadordecompaerosdeactividades.CoincideApp
import servando.contreras.buscadordecompaerosdeactividades.domain.model.AuthRegistration
import servando.contreras.buscadordecompaerosdeactividades.domain.model.AuthResult
import servando.contreras.buscadordecompaerosdeactividades.domain.model.AuthUser

class AuthViewModel(app: Application) : AndroidViewModel(app) {
    private val authRepository = getApplication<CoincideApp>().authRepository

    var currentUser by mutableStateOf<AuthUser?>(null)
        private set

    var biometricEnabled by mutableStateOf(authRepository.biometricEnabled)
        private set

    fun updateBiometric(enabled: Boolean) {
        authRepository.setBiometricEnabled(enabled)
        biometricEnabled = enabled
    }

    fun login(email: String, password: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            when (val result = authRepository.login(email, password)) {
                is AuthResult.Success -> {
                    currentUser = result.value
                    onSuccess()
                }
                is AuthResult.Failure -> onError(result.message)
            }
        }
    }

    fun register(
        fullName: String, nickname: String, gender: String, email: String,
        birthDate: String, password: String, photoUri: String?,
        onSuccess: () -> Unit, onError: (String) -> Unit
    ) {
        viewModelScope.launch {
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
                is AuthResult.Success -> {
                    currentUser = result.value
                    onSuccess()
                }
                is AuthResult.Failure -> onError(result.message)
            }
        }
    }

    fun loginWithBiometric(onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            when (val result = authRepository.loginWithBiometric()) {
                is AuthResult.Success -> {
                    currentUser = result.value
                    onSuccess()
                }
                is AuthResult.Failure -> onError(result.message)
            }
        }
    }

    fun resetPassword(email: String, newPassword: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            when (val result = authRepository.resetPassword(email, newPassword)) {
                is AuthResult.Success -> onSuccess()
                is AuthResult.Failure -> onError(result.message)
            }
        }
    }

    fun logout() {
        currentUser = null
    }
}