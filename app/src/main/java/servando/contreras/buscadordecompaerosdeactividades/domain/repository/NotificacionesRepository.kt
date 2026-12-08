package servando.contreras.buscadordecompaerosdeactividades.domain.repository

import kotlinx.coroutines.flow.Flow
import servando.contreras.buscadordecompaerosdeactividades.domain.model.Notificacion

interface NotificacionesRepository {
    val notificaciones: Flow<List<Notificacion>>
    val noLeidas: Flow<Int>
    suspend fun marcarLeida(notificacion: Notificacion)
    suspend fun marcarTodasLeidas()
}
