package servando.contreras.buscadordecompaerosdeactividades.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import servando.contreras.buscadordecompaerosdeactividades.domain.model.ParticipationStatus

/** El índice único impide que un usuario tenga más de una solicitud para la misma actividad. */
@Entity(
    tableName = "participation_requests",
    indices = [
        Index(value = ["activityId", "requesterId"], unique = true),
        Index("activityId"),
        Index("requesterId")
    ],
    foreignKeys = [
        ForeignKey(
            entity = ActivityEntity::class,
            parentColumns = ["id"],
            childColumns = ["activityId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["requesterId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class ParticipationRequestEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val activityId: Int,
    val requesterId: Int,
    val status: String = ParticipationStatus.PENDING.name,
    val createdAtMillis: Long = System.currentTimeMillis()
)

fun parseConfirmedParticipants(confirmed: String): List<String> =
    confirmed.split("|").map { it.trim() }.filter { it.isNotBlank() }