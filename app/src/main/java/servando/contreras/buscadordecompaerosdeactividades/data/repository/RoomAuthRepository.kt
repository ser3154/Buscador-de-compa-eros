package servando.contreras.buscadordecompaerosdeactividades.data.repository

import android.content.Context
import servando.contreras.buscadordecompaerosdeactividades.utilities.PasswordHasher
import servando.contreras.buscadordecompaerosdeactividades.data.local.dao.UserDao
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.UserEntity
import servando.contreras.buscadordecompaerosdeactividades.domain.model.AuthRegistration
import servando.contreras.buscadordecompaerosdeactividades.domain.model.AuthResult
import servando.contreras.buscadordecompaerosdeactividades.domain.model.AuthUser
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.AuthRepository

class RoomAuthRepository(
    context: Context,
    private val userDao: UserDao
) : AuthRepository {
    private val preferences = context.getSharedPreferences("session", Context.MODE_PRIVATE)

    override val biometricEnabled: Boolean
        get() = preferences.getBoolean(KEY_BIOMETRIC_ENABLED, true)

    override fun setBiometricEnabled(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_BIOMETRIC_ENABLED, enabled).apply()
    }

    override suspend fun login(email: String, password: String): AuthResult<AuthUser> {
        val user = userDao.findByEmail(email.trim().lowercase())
        return if (user != null && user.passwordHash == PasswordHasher.hash(password)) {
            preferences.edit().putInt(KEY_LAST_USER_ID, user.id).apply()
            AuthResult.Success(user.toAuthUser())
        } else {
            AuthResult.Failure("Correo o contraseña incorrectos.")
        }
    }

    override suspend fun register(registration: AuthRegistration): AuthResult<AuthUser> {
        val email = registration.email.trim().lowercase()
        if (userDao.findByEmail(email) != null) {
            return AuthResult.Failure("Ya existe una cuenta con ese correo.")
        }

        val user = UserEntity(
            fullName = registration.fullName,
            nickname = registration.nickname,
            gender = registration.gender,
            email = email,
            birthDate = registration.birthDate,
            passwordHash = PasswordHasher.hash(registration.password),
            photoUri = registration.photoUri
        )
        val id = userDao.insert(user).toInt()
        val createdUser = user.copy(id = id)
        preferences.edit().putInt(KEY_LAST_USER_ID, id).apply()
        return AuthResult.Success(createdUser.toAuthUser())
    }

    override suspend fun loginWithBiometric(): AuthResult<AuthUser> {
        val id = preferences.getInt(KEY_LAST_USER_ID, INVALID_USER_ID)
        val user = if (id == INVALID_USER_ID) null else userDao.findById(id)
        return user?.let { AuthResult.Success(it.toAuthUser()) }
            ?: AuthResult.Failure("Inicia sesión una vez con tu contraseña para activar la biometría.")
    }

    override suspend fun resetPassword(email: String, newPassword: String): AuthResult<Unit> {
        val rowsUpdated = userDao.updatePassword(
            email.trim().lowercase(),
            PasswordHasher.hash(newPassword)
        )
        return if (rowsUpdated > 0) AuthResult.Success(Unit)
        else AuthResult.Failure("No existe una cuenta con ese correo.")
    }

    private fun UserEntity.toAuthUser() = AuthUser(
        id = id,
        fullName = fullName,
        nickname = nickname,
        gender = gender,
        email = email,
        birthDate = birthDate,
        photoUri = photoUri
    )

    private companion object {
        const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"
        const val KEY_LAST_USER_ID = "last_user_id"
        const val INVALID_USER_ID = -1
    }
}