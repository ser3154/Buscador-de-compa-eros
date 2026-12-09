package servando.contreras.buscadordecompaerosdeactividades.data.repository

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import servando.contreras.buscadordecompaerosdeactividades.data.local.AvisosLeidos
import servando.contreras.buscadordecompaerosdeactividades.data.local.dao.NotificacionDao
import servando.contreras.buscadordecompaerosdeactividades.data.local.dao.SolicitudFila
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.aDominio
import servando.contreras.buscadordecompaerosdeactividades.domain.model.Notificacion
import servando.contreras.buscadordecompaerosdeactividades.domain.model.ParticipationStatus
import servando.contreras.buscadordecompaerosdeactividades.domain.model.TipoNotificacion
import servando.contreras.buscadordecompaerosdeactividades.domain.model.UpcomingActivity
import servando.contreras.buscadordecompaerosdeactividades.domain.model.UpcomingStatus
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.AjustesRepository
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.MisActividadesRepository
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.NotificacionesRepository
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.SessionRepository
import servando.contreras.buscadordecompaerosdeactividades.utilities.fechaCorta
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import servando.contreras.buscadordecompaerosdeactividades.domain.model.Amistad
import servando.contreras.buscadordecompaerosdeactividades.domain.model.EstadoAmistad
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.AmigosRepository

/**
 * Junta dos tipos de avisos:
 *  - Guardados en la tabla "notificaciones" (la bienvenida).
 *  - Calculados de lo que pasa en la app: solicitudes a tus planes, respuestas a tus solicitudes,
 *    solicitudes de amistad y recordatorios de tus planes de las próximas 48 horas.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class NotificacionesRepositorio(
    private val notificacionDao: NotificacionDao,
    ajustes: AjustesRepository,
    private val sesion: SessionRepository,
    private val misActividades: MisActividadesRepository,
    private val amigos: AmigosRepository,
    private val avisosLeidos: AvisosLeidos
) : NotificacionesRepository {

    private val perfilActivoId: Flow<Long?> = ajustes.ajustes.map { it.usuarioActivoId }.distinctUntilChanged()

    override val notificaciones: Flow<List<Notificacion>> = perfilActivoId.flatMapLatest { perfilId ->
        if (perfilId == null) flowOf(emptyList())
        else combine(guardadas(perfilId), calculadas(), avisosLeidos.de(perfilId)) { guardadas, calculadas, leidas ->
            (guardadas + calculadas.map { it.copy(leida = it.clave in leidas) })
                .sortedByDescending { it.fechaHora }
        }
    }

    override val noLeidas: Flow<Int> = notificaciones.map { lista -> lista.count { !it.leida } }

    override suspend fun marcarLeida(notificacion: Notificacion) {
        val idGuardada = idEnBase(notificacion)
        if (idGuardada != null) {
            notificacionDao.marcarLeida(idGuardada)
        } else {
            val perfilId = perfilActivoId.first() ?: return
            avisosLeidos.marcar(perfilId, listOf(notificacion.clave))
        }
    }

    override suspend fun marcarTodasLeidas() {
        val perfilId = perfilActivoId.first() ?: return
        notificacionDao.marcarTodasLeidas(perfilId)
        val calculadas = notificaciones.first().filter { idEnBase(it) == null }.map { it.clave }
        avisosLeidos.marcar(perfilId, calculadas)
    }

    private fun guardadas(perfilId: Long): Flow<List<Notificacion>> =
        notificacionDao.observarDe(perfilId).map { filas -> filas.map { it.aDominio() } }

    private fun calculadas(): Flow<List<Notificacion>> = sesion.currentUser.flatMapLatest { cuenta ->
        if (cuenta == null) flowOf(emptyList())
        else combine(
            notificacionDao.observarSolicitudes(cuenta.id), misActividades.proximas, amigos.amistades(cuenta.id)
        ) { solicitudes, proximas, amistades ->
            val ahora = LocalDateTime.now()
            solicitudes.mapNotNull { avisoDe(it) } + proximas.mapNotNull { recordatorioDe(it, ahora) } +
                amistades.mapNotNull { avisoDeAmistad(it) }
        }
    }

    private fun avisoDe(fila: SolicitudFila): Notificacion? {
        val cuando = aFecha(fila.creadaMillis)
        val plan = "«${fila.titulo}» · ${fechaCorta(aFecha(fila.fechaActividadMillis))}"
        val aceptada = fila.estado == ParticipationStatus.ACCEPTED.name
        val pendiente = fila.estado == ParticipationStatus.PENDING.name
        val rechazada = fila.estado == ParticipationStatus.REJECTED.name
        // Usamos claves estables por actividad/correo/estado para evitar avisos repetidos al reconectar.
        val solicitante = fila.solicitanteCorreo.trim().lowercase().ifBlank { fila.solicitudId.toString() }
        return when {
            fila.soyOrganizador && (pendiente || aceptada) -> Notificacion(
                clave = "solicitud-${fila.claveActividad}-$solicitante-${fila.estado.lowercase()}",
                tipo = TipoNotificacion.PARTICIPACION,
                titulo = if (pendiente) "${fila.persona} quiere unirse a tu plan" else "${fila.persona} se unió a tu plan",
                mensaje = plan,
                fechaHora = cuando,
                leida = false,
                persona = fila.persona,
                actividadId = fila.actividadId
            )
            !fila.soyOrganizador && aceptada -> Notificacion(
                clave = "respuesta-${fila.claveActividad}-aceptada",
                tipo = TipoNotificacion.RESPUESTA,
                titulo = "¡Ya estás dentro de «${fila.titulo}»!",
                mensaje = "Organiza ${fila.persona} · ${fechaCorta(aFecha(fila.fechaActividadMillis))}",
                fechaHora = cuando,
                leida = false,
                persona = fila.persona,
                actividadId = fila.actividadId
            )
            !fila.soyOrganizador && rechazada -> Notificacion(
                clave = "respuesta-${fila.claveActividad}-rechazada",
                tipo = TipoNotificacion.RESPUESTA,
                titulo = "Tu solicitud para «${fila.titulo}» no fue aceptada",
                mensaje = "Busca otro plan en Explorar.",
                fechaHora = cuando,
                leida = false,
                actividadId = fila.actividadId
            )
            else -> null
        }
    }

    private fun avisoDeAmistad(amistad: Amistad): Notificacion? {
        val pendiente = amistad.estado == EstadoAmistad.PENDIENTE
        val clavePersona = amistad.correo.trim().lowercase().ifBlank { amistad.id.toString() }
        return when {
            !amistad.enviadaPorMi -> Notificacion(
                clave = "amistad-$clavePersona-${amistad.estado.name.lowercase()}",
                tipo = TipoNotificacion.AMISTAD,
                titulo = if (pendiente) "${amistad.nombre} te envió una solicitud de amistad"
                else "${amistad.nombre} y tú ya son amigos",
                mensaje = if (pendiente) "@${amistad.usuario} · Acéptala o recházala en Amigos." else "@${amistad.usuario}",
                fechaHora = aFecha(amistad.fechaMillis),
                leida = false,
                persona = amistad.nombre
            )
            !pendiente -> Notificacion(
                clave = "amistad-$clavePersona-aceptada",
                tipo = TipoNotificacion.AMISTAD,
                titulo = "${amistad.nombre} aceptó tu solicitud de amistad",
                mensaje = "@${amistad.usuario} ya está en tus amigos.",
                fechaHora = aFecha(amistad.fechaMillis),
                leida = false,
                persona = amistad.nombre
            )
            else -> null
        }
    }

    private fun recordatorioDe(plan: UpcomingActivity, ahora: LocalDateTime): Notificacion? {
        if (plan.status == UpcomingStatus.PENDING || plan.dateTime.isAfter(ahora.plusHours(48))) return null
        return Notificacion(
            clave = "recordatorio-${plan.activityId}",
            tipo = TipoNotificacion.RECORDATORIO,
            titulo = "Tu próximo plan: ${plan.title}",
            mensaje = "${fechaCorta(plan.dateTime)} · ${plan.place}",
            fechaHora = plan.dateTime.minusHours(48),
            leida = false,
            actividadId = plan.activityId
        )
    }

    private fun aFecha(millis: Long): LocalDateTime =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDateTime()

    private fun idEnBase(notificacion: Notificacion): Long? =
        if (notificacion.clave.startsWith("bd-")) notificacion.clave.removePrefix("bd-").toLongOrNull() else null
}
