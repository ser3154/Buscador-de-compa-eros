package servando.contreras.buscadordecompaerosdeactividades.domain.model

import java.time.LocalDateTime

data class NewActivityData(
    val title: String,
    val category: String,
    val description: String,
    val dateTime: LocalDateTime,
    val place: String,
    val maxParticipants: Int,
    val requiresApproval: Boolean,
    val isPublic: Boolean,
    val priceRange: String,
    val imageUri: String? = null,
    val meetingPoint: MeetingPoint? = null
)