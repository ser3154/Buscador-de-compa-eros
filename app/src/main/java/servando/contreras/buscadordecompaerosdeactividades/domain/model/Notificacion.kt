package servando.contreras.buscadordecompaerosdeactividades.domain.model

import java.time.LocalDateTime

enum class TipoNotificacion {
    AMISTAD,
    PARTICIPACION,
    RECORDATORIO,
    ESTADISTICAS,
    BIENVENIDA
}

enum class EstadoSolicitud { PENDIENTE, ACEPTADA, RECHAZADA }

data class Notificacion(
    val id: Long,
    val tipo: TipoNotificacion,
    val titulo: String,
    val mensaje: String,
    val fechaHora: LocalDateTime,
    val leida: Boolean,
    val persona: String? = null,
    val estado: EstadoSolicitud? = null
)
