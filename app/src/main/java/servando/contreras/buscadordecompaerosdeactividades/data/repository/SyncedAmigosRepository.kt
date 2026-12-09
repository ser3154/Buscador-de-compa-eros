package servando.contreras.buscadordecompaerosdeactividades.data.repository

import kotlinx.coroutines.flow.Flow
import servando.contreras.buscadordecompaerosdeactividades.data.remote.AmigosSync
import servando.contreras.buscadordecompaerosdeactividades.data.remote.PerfilesNubeSync
import servando.contreras.buscadordecompaerosdeactividades.domain.model.Amistad
import servando.contreras.buscadordecompaerosdeactividades.domain.model.PersonaEncontrada
import servando.contreras.buscadordecompaerosdeactividades.domain.model.ResultadoBusqueda
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.AmigosRepository

class SyncedAmigosRepository(
    private val local: RoomAmigosRepository,
    private val sync: AmigosSync,
    private val perfilesNube: PerfilesNubeSync
) : AmigosRepository {

    override fun amistades(miId: Int): Flow<List<Amistad>> = local.amistades(miId)

    override suspend fun buscar(usuario: String): ResultadoBusqueda = perfilesNube.buscar(usuario)

    override suspend fun enviarSolicitud(miId: Int, persona: PersonaEncontrada): String? {
        local.enviarSolicitud(miId, persona)?.let { return it }
        local.idDe(persona.correo)?.let { sync.publicarAmistad(miId, it) }
        return null
    }

    override suspend fun aceptar(miId: Int, amistadId: Int) {
        val (a, b) = local.parDe(amistadId) ?: return
        local.aceptar(miId, amistadId)
        sync.publicarAmistad(a, b)
    }

    override suspend fun eliminar(miId: Int, amistadId: Int) {
        val (a, b) = local.parDe(amistadId) ?: return
        local.eliminar(miId, amistadId)
        sync.publicarAmistad(a, b)
    }
}
