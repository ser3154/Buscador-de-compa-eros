package servando.contreras.buscadordecompaerosdeactividades.domain.model

import java.time.LocalDateTime

enum class TipoNotificacion {
    /** Alguien te envió una solicitud de amistad o aceptó la tuya. */
    AMISTAD,

    /** Ya no se crean: se quedan para poder leer filas viejas de la base. */
    ESTADISTICAS,

    /** Alguien quiere unirse (o se unió) a un plan que organizas. */
    PARTICIPACION,

    /** El organizador respondió a tu solicitud. */
    RESPUESTA,

    /** Tienes un plan en las próximas 48 horas. */
    RECORDATORIO,
    BIENVENIDA
}

enum class EstadoSolicitud { PENDIENTE, ACEPTADA, RECHAZADA }

data class Notificacion(
    /** Identifica el aviso para saber si ya se leyó: "bd-3", "solicitud-7", "recordatorio-2"... */
    val clave: String,
    val tipo: TipoNotificacion,
    val titulo: String,
    val mensaje: String,
    val fechaHora: LocalDateTime,
    val leida: Boolean,
    val persona: String? = null,
    val actividadId: Int? = null
)
