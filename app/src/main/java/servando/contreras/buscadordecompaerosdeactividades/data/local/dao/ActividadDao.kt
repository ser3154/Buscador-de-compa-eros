package servando.contreras.buscadordecompaerosdeactividades.data.local.dao

import androidx.room.Embedded
import servando.contreras.buscadordecompaerosdeactividades.domain.model.MeetingPoint
import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Una actividad en la que participa el usuario, tal como sale de la base. */
data class MiActividadFila(
    val actividadId: Int,
    val titulo: String,
    val categoria: String,
    val fechaMillis: Long,
    val lugar: String,
    @Embedded val meetingPoint: MeetingPoint?,
    val organizador: String,
    val cupo: Int,
    val confirmados: String,
    /** ORGANIZER si la creó; si no, el estado de su solicitud: ACCEPTED o PENDING. */
    val estado: String
)

/** Lee las actividades reales (tablas de actividades y solicitudes) desde el punto de vista de un usuario. */
@Dao
interface ActividadDao {

    @Query(
        """
        SELECT a.id AS actividadId, a.title AS titulo, a.category AS categoria,
               a.dateTimeMillis AS fechaMillis, a.place AS lugar, a.latitude, a.longitude, a.organizerName AS organizador,
               a.maxParticipants AS cupo, a.confirmed AS confirmados,
               CASE WHEN a.creatorId = :usuarioId THEN 'ORGANIZER' ELSE pr.status END AS estado
        FROM activities a
        LEFT JOIN participation_requests pr ON pr.activityId = a.id AND pr.requesterId = :usuarioId
        WHERE a.creatorId = :usuarioId OR pr.status IN ('ACCEPTED', 'PENDING')
        ORDER BY a.dateTimeMillis
        """
    )
    fun observarMisActividades(usuarioId: Int): Flow<List<MiActividadFila>>
}
