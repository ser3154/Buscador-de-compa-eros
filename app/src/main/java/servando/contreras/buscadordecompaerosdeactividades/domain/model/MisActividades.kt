package servando.contreras.buscadordecompaerosdeactividades.domain.model

import java.time.LocalDate
import java.time.LocalDateTime

/** Un plan que ya pasó y en el que estuviste: lo organizaste o te aceptaron. */
data class PastActivity(
    val activityId: Int,
    val date: LocalDate,
    val title: String,
    val category: String,
    val organized: Boolean,
    val people: List<String>
)

/** Un plan que todavía no llega: lo organizas, ya estás dentro o esperas respuesta. */
data class UpcomingActivity(
    val activityId: Int,
    val title: String,
    val category: String,
    val dateTime: LocalDateTime,
    val place: String,
    val organizerName: String,
    val occupiedSpots: Int,
    val maxParticipants: Int,
    val status: UpcomingStatus,
    val meetingPoint: MeetingPoint? = null
)

enum class UpcomingStatus(val label: String) {
    ORGANIZER("Organizas"),
    CONFIRMED("Confirmado"),
    PENDING("Pendiente")
}
