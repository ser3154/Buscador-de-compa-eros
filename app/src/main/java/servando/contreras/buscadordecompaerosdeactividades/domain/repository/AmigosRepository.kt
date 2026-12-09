package servando.contreras.buscadordecompaerosdeactividades.domain.repository

import kotlinx.coroutines.flow.Flow
import servando.contreras.buscadordecompaerosdeactividades.domain.model.Amistad
import servando.contreras.buscadordecompaerosdeactividades.domain.model.PersonaEncontrada
import servando.contreras.buscadordecompaerosdeactividades.domain.model.ResultadoBusqueda

interface AmigosRepository {
    fun amistades(miId: Int): Flow<List<Amistad>>
    suspend fun buscar(usuario: String): ResultadoBusqueda

    /** Devuelve null si se envió, o el mensaje para mostrar. */
    suspend fun enviarSolicitud(miId: Int, persona: PersonaEncontrada): String?
    suspend fun aceptar(miId: Int, amistadId: Int)

    /** Rechaza o cancela una solicitud, o quita a un amigo. */
    suspend fun eliminar(miId: Int, amistadId: Int)
}
