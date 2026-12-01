package servando.contreras.buscadordecompaerosdeactividades.viewmodel

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import servando.contreras.buscadordecompaerosdeactividades.data.local.AppDatabase
import servando.contreras.buscadordecompaerosdeactividades.data.local.PasswordHasher
import servando.contreras.buscadordecompaerosdeactividades.data.local.UserEntity

class AuthViewModel(app: Application) : AndroidViewModel(app) {
    private val userDao = AppDatabase.get(app).userDao()
    private val prefs = app.getSharedPreferences("session", Context.MODE_PRIVATE)

    var currentUser by mutableStateOf<UserEntity?>(null)
        private set

    var biometricEnabled by mutableStateOf(prefs.getBoolean("biometric_enabled", true))
        private set

    fun updateBiometric(enabled: Boolean) {
        biometricEnabled = enabled
        prefs.edit().putBoolean("biometric_enabled", enabled).apply()
    }

    fun login(email: String, password: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            val user = userDao.findByEmail(email.trim().lowercase())
            if (user != null && user.passwordHash == PasswordHasher.hash(password)) {
                currentUser = user
                prefs.edit().putInt("last_user_id", user.id).apply()
                onSuccess()
            } else {
                onError("Correo o contraseña incorrectos.")
            }
        }
    }

    fun register(
        fullName: String, nickname: String, gender: String, email: String,
        birthDate: String, password: String, photoUri: String?,
        onSuccess: () -> Unit, onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val normalizedEmail = email.trim().lowercase()
            if (userDao.findByEmail(normalizedEmail) != null) {
                onError("Ya existe una cuenta con ese correo.")
                return@launch
            }
            val user = UserEntity(
                fullName = fullName, nickname = nickname, gender = gender,
                email = normalizedEmail, birthDate = birthDate,
                passwordHash = PasswordHasher.hash(password), photoUri = photoUri
            )
            val id = userDao.insert(user)
            currentUser = user.copy(id = id.toInt())
            prefs.edit().putInt("last_user_id", id.toInt()).apply()
            onSuccess()
        }
    }


    fun loginWithBiometric(onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            val id = prefs.getInt("last_user_id", -1)
            val user = if (id == -1) null else userDao.findById(id)
            if (user != null) {
                currentUser = user
                onSuccess()
            } else {
                onError("Inicia sesión una vez con tu contraseña para activar la biometría.")
            }
        }
    }

    fun resetPassword(email: String, newPassword: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            val updated = userDao.updatePassword(email.trim().lowercase(), PasswordHasher.hash(newPassword))
            if (updated > 0) onSuccess() else onError("No existe una cuenta con ese correo.")
        }
    }

    fun logout() { currentUser = null }
}