package servando.contreras.buscadordecompaerosdeactividades.data.local.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Relation

@Entity(
    tableName = "activity_participation",
    primaryKeys = ["activityId", "userId"],
    foreignKeys = [ForeignKey(
        entity = ActivityEntity::class,
        parentColumns = ["id"], childColumns = ["activityId"],
        onDelete = ForeignKey.CASCADE
    )]
)
data class ActivityParticipation(
    val activityId: Int,
    val userId: Int,
    val name: String,
    val state: String
)

data class ActivityWithParticipants(
    @Embedded val activity: ActivityEntity,
    @Relation(parentColumn = "id", entityColumn = "activityId")
    val participants: List<ActivityParticipation>
)
