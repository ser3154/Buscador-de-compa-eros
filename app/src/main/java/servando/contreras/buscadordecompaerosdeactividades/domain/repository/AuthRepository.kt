package servando.contreras.buscadordecompaerosdeactividades.domain.repository

import servando.contreras.buscadordecompaerosdeactividades.domain.model.AuthRegistration
import servando.contreras.buscadordecompaerosdeactividades.domain.model.AuthResult
import servando.contreras.buscadordecompaerosdeactividades.domain.model.AuthUser

interface   AuthRepository {
    val biometricEnabled: Boolean

    fun setBiometricEnabled(enabled: Boolean)
    suspend fun login(email: String, password: String): AuthResult<AuthUser>
    suspend fun register(registration: AuthRegistration): AuthResult<AuthUser>
    suspend fun loginWithBiometric(): AuthResult<AuthUser>
    suspend fun resetPassword(email: String, newPassword: String): AuthResult<Unit>
}