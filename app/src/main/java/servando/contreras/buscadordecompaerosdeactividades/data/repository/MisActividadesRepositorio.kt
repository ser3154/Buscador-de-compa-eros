package servando.contreras.buscadordecompaerosdeactividades.data.repository

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import servando.contreras.buscadordecompaerosdeactividades.data.local.dao.ActividadDao
import servando.contreras.buscadordecompaerosdeactividades.data.local.dao.MiActividadFila
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.parseConfirmedParticipants
import servando.contreras.buscadordecompaerosdeactividades.domain.model.PastActivity
import servando.contreras.buscadordecompaerosdeactividades.domain.model.UpcomingActivity
import servando.contreras.buscadordecompaerosdeactividades.domain.model.UpcomingStatus
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.MisActividadesRepository
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.SessionRepository
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Historial y próximas del usuario con sesión. No guarda nada propio: lee las actividades
 * que se crean en "Nueva actividad" y las solicitudes de participación.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MisActividadesRepositorio(
    private val actividadDao: ActividadDao,
    sesion: SessionRepository
) : MisActividadesRepository {

    private data class MisPlanes(val miNombre: String, val filas: List<MiActividadFila>)

    // Reloj por minuto para mover actividades de «próximas» a «pasadas» aunque la pantalla siga abierta.
    private val relojActual: Flow<LocalDateTime> = flow {
        while (true) {
            emit(LocalDateTime.now())
            delay(60_000L)
        }
    }

    private val misPlanes: Flow<MisPlanes?> = sesion.currentUser.flatMapLatest { cuenta ->
        if (cuenta == null) flowOf(null)
        else actividadDao.observarMisActividades(cuenta.id).map { MisPlanes(cuenta.fullName, it) }
    }

    override val historial: Flow<List<PastActivity>> = combine(misPlanes, relojActual) { planes, ahora ->
        if (planes == null) return@combine emptyList()
        planes.filas
            .filter {
                (it.estado == ESTADO_ORGANIZADOR || it.estado == ESTADO_ACEPTADA) &&
                    fechaDe(it).isBefore(ahora)
            }
            .map { fila ->
                PastActivity(
                    activityId = fila.actividadId,
                    date = fechaDe(fila).toLocalDate(),
                    title = fila.titulo,
                    category = fila.categoria,
                    organized = fila.estado == ESTADO_ORGANIZADOR,
                    people = otrasPersonas(fila.confirmados, planes.miNombre)
                )
            }
            .sortedByDescending { it.date }
    }

    override val proximas: Flow<List<UpcomingActivity>> = combine(misPlanes, relojActual) { planes, ahora ->
        if (planes == null) return@combine emptyList()
        planes.filas
            .filter { !fechaDe(it).isBefore(ahora) }
            .map { fila ->
                UpcomingActivity(
                    activityId = fila.actividadId,
                    title = fila.titulo,
                    category = fila.categoria,
                    dateTime = fechaDe(fila),
                    place = fila.lugar,
                    meetingPoint = fila.meetingPoint,
                    organizerName = fila.organizador,
                    occupiedSpots = parseConfirmedParticipants(fila.confirmados).size,
                    maxParticipants = fila.cupo,
                    status = when (fila.estado) {
                        ESTADO_ORGANIZADOR -> UpcomingStatus.ORGANIZER
                        ESTADO_PENDIENTE -> UpcomingStatus.PENDING
                        else -> UpcomingStatus.CONFIRMED
                    }
                )
            }
    }

    private fun fechaDe(fila: MiActividadFila): LocalDateTime =
        Instant.ofEpochMilli(fila.fechaMillis).atZone(ZoneId.systemDefault()).toLocalDateTime()

    /** Las personas confirmadas del plan, sin contarme a mí. */
    private fun otrasPersonas(confirmados: String, miNombre: String): List<String> {
        val personas = parseConfirmedParticipants(confirmados).toMutableList()
        personas.remove(miNombre.trim())
        return personas
    }

    private companion object {
        const val ESTADO_ORGANIZADOR = "ORGANIZER"
        const val ESTADO_ACEPTADA = "ACCEPTED"
        const val ESTADO_PENDIENTE = "PENDING"
    }
}
