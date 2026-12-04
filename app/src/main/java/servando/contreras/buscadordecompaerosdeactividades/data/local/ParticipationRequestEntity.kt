package servando.contreras.buscadordecompaerosdeactividades.data.local

import androidx.room.*

enum class ParticipationStatus(val label: String) {
    PENDING("Pendiente"), ACCEPTED("Aceptada"), REJECTED("Rechazada");
    companion object { fun fromStored(value: String) = entries.firstOrNull { it.name == value } ?: PENDING }
}

@Entity(
    tableName = "participation_requests",
    indices = [Index("activityId", "requesterId", unique = true), Index("activityId"), Index("requesterId")],
    foreignKeys = [
        ForeignKey(ActivityEntity::class, ["id"], ["activityId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(UserEntity::class, ["id"], ["requesterId"], onDelete = ForeignKey.CASCADE)
    ]
)
data class ParticipationRequestEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val activityId: Int, val requesterId: Int,
    val status: String = ParticipationStatus.PENDING.name,
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class RequestFeedback(val message: String, val isError: Boolean = false)

fun parseConfirmedParticipants(confirmed: String) = confirmed.split("|").map { it.trim() }.filter { it.isNotBlank() }
