package servando.contreras.buscadordecompaerosdeactividades.domain.repository

import servando.contreras.buscadordecompaerosdeactividades.domain.model.AuthUser

interface SessionRepository {
    suspend fun synchronizeAccount(user: AuthUser)
    suspend fun closeSession()
}
