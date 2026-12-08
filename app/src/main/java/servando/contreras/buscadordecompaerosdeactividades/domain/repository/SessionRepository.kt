package servando.contreras.buscadordecompaerosdeactividades.domain.repository

import kotlinx.coroutines.flow.Flow
import servando.contreras.buscadordecompaerosdeactividades.domain.model.AuthUser

interface SessionRepository {
    /** La cuenta con la sesión abierta, o null si nadie ha iniciado sesión. */
    val currentUser: Flow<AuthUser?>
    suspend fun synchronizeAccount(user: AuthUser)
    suspend fun closeSession()
}
