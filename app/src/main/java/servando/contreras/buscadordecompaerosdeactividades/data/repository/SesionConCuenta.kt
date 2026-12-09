package servando.contreras.buscadordecompaerosdeactividades.data.repository

import servando.contreras.buscadordecompaerosdeactividades.domain.repository.AuthRepository
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.SessionRepository

class SesionConCuenta(
    private val local: SessionRepository,
    private val cuenta: AuthRepository
) : SessionRepository by local {

    override suspend fun closeSession() {
        local.closeSession()
        cuenta.logout()
    }
}
