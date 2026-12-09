package servando.contreras.buscadordecompaerosdeactividades.domain.model

enum class ParticipationState { VISITOR, PENDING, PARTICIPANT, CREATOR }

data class ActivityItem(
    val id: Int,
    val title: String,
    val category: String,
    val description: String,
    val date: String,
    val time: String,
    val place: String,
    val distance: String,
    val organizerName: String,
    val maxParticipants: Int,
    val confirmed: List<String> = emptyList(),
    val isPublic: Boolean = true,
    val requiresApproval: Boolean = false,
    val priceRange: String = "Gratis",
    val participation: ParticipationState = ParticipationState.VISITOR,
    val imageUri: String? = null,
    val meetingPoint: MeetingPoint? = null,
    val dateTimeMillis: Long = 0L,
    val organizerEmail: String = "",
    val organizerUsername: String = ""
)