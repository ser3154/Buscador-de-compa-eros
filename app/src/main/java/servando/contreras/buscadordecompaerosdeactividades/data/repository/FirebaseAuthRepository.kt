package servando.contreras.buscadordecompaerosdeactividades.data.repository

import android.content.Context
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.UserProfileChangeRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import servando.contreras.buscadordecompaerosdeactividades.data.local.dao.UserDao
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.UserEntity
import servando.contreras.buscadordecompaerosdeactividades.data.remote.FirestoreSync
import servando.contreras.buscadordecompaerosdeactividades.domain.model.AuthRegistration
import servando.contreras.buscadordecompaerosdeactividades.domain.model.AuthResult
import servando.contreras.buscadordecompaerosdeactividades.domain.model.AuthUser
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.AuthRepository
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import servando.contreras.buscadordecompaerosdeactividades.utilities.PasswordHasher

class FirebaseAuthRepository(
    context: Context,
    private val userDao: UserDao,
    private val sync: FirestoreSync? = null,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : AuthRepository {

    private val preferences = context.getSharedPreferences("session", Context.MODE_PRIVATE)

    private val appContext = context.applicationContext

    private fun hayInternet(): Boolean {
        val cm = appContext.getSystemService(ConnectivityManager::class.java) ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    override val biometricEnabled: Boolean
        get() = preferences.getBoolean(KEY_BIOMETRIC_ENABLED, true)

    override fun setBiometricEnabled(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_BIOMETRIC_ENABLED, enabled).apply()
    }

    override suspend fun login(email: String, password: String): AuthResult<AuthUser> {
        val correo = email.trim().lowercase()
        if (!hayInternet()) return loginSinInternet(correo, password)
        return try {
            val fbUser = auth.signInWithEmailAndPassword(correo, password).await().user
            val local = usuarioLocal(correo) {
                val base = correo.substringBefore("@")
                UserEntity(
                    fullName = fbUser?.displayName ?: base,
                    nickname = base,
                    gender = "",
                    email = correo,
                    birthDate = "",
                    passwordHash = "",
                    photoUri = null
                )
            }
            userDao.updatePassword(correo, PasswordHasher.hash(password))
            AuthResult.Success(local.toAuthUser())
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthInvalidUserException) {
            AuthResult.Failure("Correo o contraseña incorrectos.")
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            AuthResult.Failure("Correo o contraseña incorrectos.")
        } catch (e: Exception) {
            Log.w("AuthRepo", "login online falló, probando modo sin internet", e)
            loginSinInternet(correo, password)
        }
    }

    private suspend fun loginSinInternet(correo: String, password: String): AuthResult<AuthUser> {
        val sesionFirebase = auth.currentUser?.email?.trim()?.lowercase()
        if (sesionFirebase != correo) {
            return AuthResult.Failure("Sin conexión. Conéctate a internet para iniciar sesión con esta cuenta.")
        }
        val local = userDao.findByEmail(correo)
        return if (local != null && local.passwordHash.isNotEmpty() &&
            local.passwordHash == PasswordHasher.hash(password)
        ) {
            AuthResult.Success(local.toAuthUser())
        } else {
            AuthResult.Failure("Correo o contraseña incorrectos.")
        }
    }

    override suspend fun register(registration: AuthRegistration): AuthResult<AuthUser> {
        val correo = registration.email.trim().lowercase()
        return try {
            val fbUser = auth.createUserWithEmailAndPassword(correo, registration.password).await().user
            runCatching {
                fbUser?.updateProfile(
                    UserProfileChangeRequest.Builder().setDisplayName(registration.fullName).build()
                )?.await()
            }
            val passwordHash = PasswordHasher.hash(registration.password)
            val existente = userDao.findByEmail(correo)
            val local = if (existente != null) {
                // Si la sincronización creó un registro mínimo antes del registro local, completamos sus datos reales.
                userDao.updateRegistrationDetails(
                    email = correo,
                    fullName = registration.fullName,
                    nickname = registration.nickname,
                    gender = registration.gender,
                    birthDate = registration.birthDate,
                    photoUri = registration.photoUri
                )
                userDao.updatePassword(correo, passwordHash)
                existente.copy(
                    fullName = registration.fullName,
                    nickname = registration.nickname,
                    gender = registration.gender,
                    birthDate = registration.birthDate,
                    passwordHash = passwordHash,
                    photoUri = registration.photoUri ?: existente.photoUri
                )
            } else {
                val nuevo = UserEntity(
                    fullName = registration.fullName,
                    nickname = registration.nickname,
                    gender = registration.gender,
                    email = correo,
                    birthDate = registration.birthDate,
                    passwordHash = passwordHash,
                    photoUri = registration.photoUri
                )
                nuevo.copy(id = userDao.insert(nuevo).toInt())
            }
            sync?.publicarUsuario(local.toAuthUser())
            AuthResult.Success(local.toAuthUser())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AuthResult.Failure(mensajeDe(e, "No se pudo crear la cuenta."))
        }
    }

    override suspend fun loginWithBiometric(): AuthResult<AuthUser> {
        val correo = auth.currentUser?.email?.trim()?.lowercase()
        val local = correo?.let { userDao.findByEmail(it) }
        return local?.let { AuthResult.Success(it.toAuthUser()) }
            ?: AuthResult.Failure("Inicia sesión una vez con tu contraseña para activar la biometría.")
    }

    override suspend fun resetPassword(email: String): AuthResult<Unit> {
        return try {
            auth.sendPasswordResetEmail(email.trim().lowercase()).await()
            AuthResult.Success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AuthResult.Failure(mensajeDe(e, "No se pudo enviar el correo. Revisa la dirección."))
        }
    }

    override fun logout() {
        auth.signOut()
    }

    private suspend fun usuarioLocal(correo: String, crear: () -> UserEntity): UserEntity {
        userDao.findByEmail(correo)?.let { return it }
        val nuevo = crear()
        return nuevo.copy(id = userDao.insert(nuevo).toInt())
    }

    private fun mensajeDe(e: Exception, predeterminado: String) = when (e) {
        is FirebaseAuthUserCollisionException -> "Ya existe una cuenta con ese correo."
        is FirebaseAuthWeakPasswordException -> "La contraseña es muy débil."
        is FirebaseNetworkException -> "Sin conexión a internet. Intenta de nuevo."
        else -> predeterminado
    }

    private fun UserEntity.toAuthUser() = AuthUser(
        id = id, fullName = fullName, nickname = nickname, gender = gender,
        email = email, birthDate = birthDate, photoUri = photoUri
    )

    private companion object {
        const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"
    }
}