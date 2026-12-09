package servando.contreras.buscadordecompaerosdeactividades.data.local.dao

import androidx.room.Embedded
import servando.contreras.buscadordecompaerosdeactividades.domain.model.MeetingPoint
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.ActivityEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.ParticipationRequestEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.parseConfirmedParticipants
import servando.contreras.buscadordecompaerosdeactividades.domain.model.ParticipationStatus
import servando.contreras.buscadordecompaerosdeactividades.domain.model.RequestFeedback

data class PastActivityRow(
    val title: String,
    val category: String,
    val dateTimeMillis: Long,
    val confirmed: String,
    val userName: String,
    val isOrganizer: Boolean
)

data class CalendarActivityRow(
    val activityId: Int,
    val title: String,
    val dateTimeMillis: Long,
    val place: String,
    val distance: String,
    @Embedded val meetingPoint: MeetingPoint?,
    val isOrganizer: Boolean
)

data class RequestRow(
    val requestId: Int,
    val activityId: Int,
    val title: String,
    val dateTimeMillis: Long,
    val place: String,
    val organizerName: String,
    val maxParticipants: Int,
    val confirmed: String,
    val fullName: String,
    val nickname: String,
    val status: ParticipationStatus
)

data class AvailableActivityRow(
    val activityId: Int,
    val title: String,
    val category: String,
    val dateTimeMillis: Long,
    val place: String,
    val distance: String,
    val organizerName: String,
    val maxParticipants: Int,
    val confirmed: String
)

private const val REQUEST_SELECT = """
    SELECT pr.id AS requestId, a.id AS activityId, a.title, a.dateTimeMillis, a.place,
           a.organizerName, a.maxParticipants, a.confirmed, u.fullName, u.nickname, pr.status
    FROM participation_requests pr
    INNER JOIN activities a ON a.id = pr.activityId
    INNER JOIN users u ON u.id = pr.requesterId
"""

@Dao
interface ParticipationRequestDao {

    @Query(
        """
    SELECT a.title, a.category, a.dateTimeMillis, a.confirmed, u.fullName AS userName,
           CASE WHEN a.creatorId = u.id THEN 1 ELSE 0 END AS isOrganizer
    FROM activities a
    INNER JOIN users u ON u.email = :email
    WHERE a.dateTimeMillis <= CAST(strftime('%s', 'now') AS INTEGER) * 1000
      AND (a.creatorId = u.id
           OR a.id IN (SELECT activityId FROM participation_requests
                       WHERE requesterId = u.id AND status = 'ACCEPTED'))
    ORDER BY a.dateTimeMillis DESC
    """
    )
    fun observePastActivities(email: String): Flow<List<PastActivityRow>>

    @Query(
        """
        SELECT id AS activityId, title, dateTimeMillis, place, distance, latitude, longitude,
               CASE WHEN creatorId = :userId THEN 1 ELSE 0 END AS isOrganizer
        FROM activities
        WHERE creatorId = :userId
           OR id IN (
               SELECT activityId FROM participation_requests
               WHERE requesterId = :userId AND status = 'ACCEPTED'
           )
        ORDER BY dateTimeMillis
        """
    )
    fun observeCalendarActivities(userId: Int): Flow<List<CalendarActivityRow>>

    @Query(REQUEST_SELECT + "WHERE a.creatorId = :organizerId ORDER BY pr.status = 'PENDING' DESC, pr.createdAtMillis DESC")
    fun observeReceivedRequests(organizerId: Int): Flow<List<RequestRow>>

    @Query(REQUEST_SELECT + "WHERE pr.requesterId = :userId ORDER BY pr.createdAtMillis DESC")
    fun observeSentRequests(userId: Int): Flow<List<RequestRow>>

    @Query(
        """
        SELECT id AS activityId, title, category, dateTimeMillis, place, distance,
               organizerName, maxParticipants, confirmed
        FROM activities
        WHERE (creatorId IS NULL OR creatorId != :userId)
          AND isPublic = 1
          AND dateTimeMillis > :nowMillis
          AND id NOT IN (SELECT activityId FROM participation_requests WHERE requesterId = :userId)
        ORDER BY dateTimeMillis
        """
    )
    fun observeAvailableActivities(userId: Int, nowMillis: Long): Flow<List<AvailableActivityRow>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(request: ParticipationRequestEntity): Long

    @Query("SELECT * FROM participation_requests WHERE id = :requestId")
    suspend fun findById(requestId: Int): ParticipationRequestEntity?

    @Query("SELECT * FROM participation_requests WHERE activityId = :activityId AND requesterId = :requesterId")
    suspend fun findByActivityAndRequester(activityId: Int, requesterId: Int): ParticipationRequestEntity?

    @Query("SELECT status FROM participation_requests WHERE activityId = :activityId AND requesterId = :requesterId LIMIT 1")
    fun observeStatus(activityId: Int, requesterId: Int?): Flow<String?>

    @Query("DELETE FROM participation_requests WHERE id = :requestId")
    suspend fun deleteRequest(requestId: Int)

    @Query("UPDATE participation_requests SET status = :newStatus WHERE id = :requestId AND status = :expectedStatus")
    suspend fun updateStatusIfMatches(requestId: Int, expectedStatus: String, newStatus: String): Int

    @Query("SELECT * FROM activities WHERE id = :activityId")
    suspend fun findActivityById(activityId: Int): ActivityEntity?

    @Query("UPDATE activities SET confirmed = :confirmed WHERE id = :activityId")
    suspend fun updateActivityConfirmed(activityId: Int, confirmed: String)

    @Query("SELECT fullName FROM users WHERE id = :userId")
    suspend fun findUserName(userId: Int): String?

    @Query("SELECT * FROM participation_requests")
    suspend fun all(): List<ParticipationRequestEntity>

    @Query("UPDATE participation_requests SET status = :status, createdAtMillis = :createdAt WHERE id = :id")
    suspend fun updateFromRemote(id: Int, status: String, createdAt: Long)

    @Transaction
    suspend fun requestParticipation(activityId: Int, requesterId: Int): RequestFeedback {
        val activity = findActivityById(activityId)
            ?: return RequestFeedback("La actividad ya no está disponible.", isError = true)
        if (activity.creatorId == requesterId) {
            return RequestFeedback(
                "No puedes solicitar participación en una actividad que tú organizas.",
                isError = true
            )
        }
        val nowMillis = System.currentTimeMillis()
        if (activity.dateTimeMillis <= nowMillis) {
            return RequestFeedback(
                "Solo puedes solicitar participación en actividades futuras.",
                isError = true
            )
        }
        val rowId = insertIgnore(
            ParticipationRequestEntity(
                activityId = activityId,
                requesterId = requesterId,
                createdAtMillis = nowMillis
            )
        )
        if (rowId == -1L) {
            val existing = findByActivityAndRequester(activityId, requesterId)
            val status = ParticipationStatus.fromStored(existing?.status ?: ParticipationStatus.PENDING.name)
            return RequestFeedback("Ya tienes una solicitud (${status.label}) para «${activity.title}».")
        }
        return RequestFeedback("Solicitud enviada como Pendiente para «${activity.title}».")
    }

    @Transaction
    suspend fun changeStatus(
        requestId: Int,
        organizerId: Int,
        newStatus: ParticipationStatus
    ): RequestFeedback {
        val request = findById(requestId)
            ?: return RequestFeedback("No se encontró la solicitud.", isError = true)
        val activity = findActivityById(request.activityId)
            ?: return RequestFeedback("La actividad ya no está disponible.", isError = true)
        if (activity.creatorId != organizerId) {
            return RequestFeedback(
                "Solo quien organiza la actividad puede cambiar sus solicitudes.",
                isError = true
            )
        }
        val currentStatus = ParticipationStatus.fromStored(request.status)
        if ((newStatus == ParticipationStatus.PENDING) == (currentStatus == ParticipationStatus.PENDING)) {
            return RequestFeedback(
                "La solicitud ya está en estado ${currentStatus.label}.",
                isError = true
            )
        }

        val confirmed = parseConfirmedParticipants(activity.confirmed).toMutableList()
        if (newStatus == ParticipationStatus.ACCEPTED && confirmed.size >= activity.maxParticipants) {
            return RequestFeedback(
                "El cupo de «${activity.title}» está completo (${confirmed.size} de ${activity.maxParticipants}). No se aceptó la solicitud.",
                isError = true
            )
        }

        if (updateStatusIfMatches(requestId, currentStatus.name, newStatus.name) != 1) {
            return RequestFeedback(
                "La solicitud cambió antes de guardar. Se muestra el estado real.",
                isError = true
            )
        }

        val requesterName = findUserName(request.requesterId)?.trim()?.takeIf { it.isNotBlank() }
            ?: "Participante #${request.requesterId}"
        if (newStatus == ParticipationStatus.ACCEPTED) {
            confirmed.add(requesterName)
            updateActivityConfirmed(activity.id, confirmed.joinToString("|"))
        } else if (currentStatus == ParticipationStatus.ACCEPTED) {
            // La posición 0 pertenece al organizador; se retira la última aparición del participante.
            val minRemaining = if (confirmed.firstOrNull() == activity.organizerName.trim()) 1 else 0
            val index = confirmed.lastIndexOf(requesterName)
            if (index >= minRemaining) {
                confirmed.removeAt(index)
            } else if (confirmed.size > minRemaining) {
                confirmed.removeAt(confirmed.lastIndex)
            }
            updateActivityConfirmed(activity.id, confirmed.joinToString("|"))
        }

        val message = when (newStatus) {
            ParticipationStatus.ACCEPTED -> "Aceptaste la solicitud de $requesterName para «${activity.title}»."
            ParticipationStatus.REJECTED -> "Rechazaste la solicitud de $requesterName para «${activity.title}»."
            ParticipationStatus.PENDING -> "La solicitud de $requesterName volvió a Pendiente."
        }
        return RequestFeedback(message)
    }
}
