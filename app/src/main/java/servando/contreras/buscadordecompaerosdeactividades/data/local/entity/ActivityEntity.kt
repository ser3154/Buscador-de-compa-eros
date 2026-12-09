package servando.contreras.buscadordecompaerosdeactividades.data.local.entity

import servando.contreras.buscadordecompaerosdeactividades.domain.model.MeetingPoint
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import servando.contreras.buscadordecompaerosdeactividades.domain.model.ActivityItem
import servando.contreras.buscadordecompaerosdeactividades.domain.model.ParticipationState
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Entity(
    tableName = "activities",
    indices = [Index(value = ["remoteId"], unique = true)]
)
data class ActivityEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val category: String,
    val description: String,
    val dateTimeMillis: Long,
    val place: String,
    val distance: String = "Cerca de ti",
    val organizerName: String,
    val maxParticipants: Int = 8,
    val confirmed: String = "",
    val participation: String = ParticipationState.VISITOR.name,
    val creatorId: Int? = null,
    @ColumnInfo(defaultValue = "0") val requiresApproval: Boolean = false,
    @ColumnInfo(defaultValue = "1") val isPublic: Boolean = true,
    @ColumnInfo(defaultValue = "''") val priceRange: String = "",
    val imageUri: String? = null,
    val remoteId: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    @ColumnInfo(defaultValue = "''") val organizerUsername: String = ""
)

private val dateFormatter = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.forLanguageTag("es-ES"))
private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")

fun ActivityEntity.toItem(): ActivityItem {
    val dt = Instant.ofEpochMilli(dateTimeMillis).atZone(ZoneId.systemDefault()).toLocalDateTime()
    return ActivityItem(
        id = id,
        title = title,
        category = category,
        description = description,
        date = dt.format(dateFormatter).replaceFirstChar { it.uppercase() },
        time = dt.format(timeFormatter),
        place = place,
        distance = distance,
        organizerName = organizerName,
        maxParticipants = maxParticipants,
        confirmed = confirmed.split("|").filter { it.isNotBlank() },
        requiresApproval = requiresApproval,
        isPublic = isPublic,
        priceRange = priceRange.ifBlank { "Gratis" },
        participation = ParticipationState.valueOf(participation),
        meetingPoint = if (latitude != null && longitude != null) MeetingPoint(latitude, longitude) else null,
        imageUri = imageUri,
        dateTimeMillis = dateTimeMillis,
        organizerUsername = organizerUsername
    )
}