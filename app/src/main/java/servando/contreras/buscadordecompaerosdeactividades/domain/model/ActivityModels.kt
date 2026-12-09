package servando.contreras.buscadordecompaerosdeactividades.domain.model

import java.time.LocalDate

data class CalendarActivity(
    val activityId: Int,
    val title: String,
    val date: LocalDate,
    val time: String,
    val dateTimeMillis: Long,
    val place: String,
    val distance: String,
    val isOrganizer: Boolean,
    val meetingPoint: MeetingPoint? = null
)

data class ParticipationRequest(
    val requestId: Int,
    val activityId: Int,
    val title: String,
    val dateTimeLabel: String,
    val place: String,
    val organizerName: String,
    val occupiedSpots: Int,
    val maxParticipants: Int,
    val requesterName: String,
    val requesterNickname: String,
    val status: ParticipationStatus
)

data class AvailableActivity(
    val activityId: Int,
    val title: String,
    val category: String,
    val dateTimeLabel: String,
    val place: String,
    val distance: String,
    val organizerName: String,
    val occupiedSpots: Int,
    val maxParticipants: Int,
    val requiresApproval: Boolean = false
)

enum class SyncStatus(val label: String) {
    LOCAL("Guardado en el dispositivo"),
    PENDING_SYNC("Pendiente de sincronizar"),
    CONFIRMED("Confirmado"),
    REJECTED("Rechazado")
}

data class RequestFeedback(
    val message: String,
    val isError: Boolean = false,
    val syncStatus: SyncStatus = if (isError) SyncStatus.REJECTED else SyncStatus.LOCAL
)