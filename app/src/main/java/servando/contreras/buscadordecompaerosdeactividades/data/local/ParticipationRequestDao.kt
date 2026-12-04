package servando.contreras.buscadordecompaerosdeactividades.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow


data class CalendarActivityRow(val activityId: Int, val title: String, val dateTimeMillis: Long, val place: String, val distance: String, val isOrganizer: Boolean)
data class RequestRow(val requestId: Int, val activityId: Int, val title: String, val dateTimeMillis: Long, val place: String, val organizerName: String, val maxParticipants: Int, val confirmed: String, val fullName: String, val nickname: String, val status: ParticipationStatus)
data class AvailableActivityRow(val activityId: Int, val title: String, val category: String, val dateTimeMillis: Long, val place: String, val distance: String, val organizerName: String, val maxParticipants: Int, val confirmed: String)

private const val REQ_SELECT = "SELECT pr.id AS requestId, a.id AS activityId, a.title, a.dateTimeMillis, a.place, a.organizerName, a.maxParticipants, a.confirmed, u.fullName, u.nickname, pr.status FROM participation_requests pr INNER JOIN activities a ON a.id = pr.activityId INNER JOIN users u ON u.id = pr.requesterId "

@Dao
interface ParticipationRequestDao {
    @Query("SELECT id AS activityId, title, dateTimeMillis, place, distance, CASE WHEN creatorId = :userId THEN 1 ELSE 0 END AS isOrganizer FROM activities WHERE creatorId = :userId OR id IN (SELECT activityId FROM participation_requests WHERE requesterId = :userId AND status = 'ACCEPTED') ORDER BY dateTimeMillis")
    fun observeCalendarActivities(userId: Int): Flow<List<CalendarActivityRow>>

    @Query(REQ_SELECT + "WHERE a.creatorId = :organizerId ORDER BY pr.status = 'PENDING' DESC, pr.createdAtMillis DESC")
    fun observeReceivedRequests(organizerId: Int): Flow<List<RequestRow>>

    @Query(REQ_SELECT + "WHERE pr.requesterId = :userId ORDER BY pr.createdAtMillis DESC")
    fun observeSentRequests(userId: Int): Flow<List<RequestRow>>

    @Query("SELECT id AS activityId, title, category, dateTimeMillis, place, distance, organizerName, maxParticipants, confirmed FROM activities WHERE (creatorId IS NULL OR creatorId != :userId) AND dateTimeMillis > :nowMillis AND id NOT IN (SELECT activityId FROM participation_requests WHERE requesterId = :userId) ORDER BY dateTimeMillis")
    fun observeAvailableActivities(userId: Int, nowMillis: Long): Flow<List<AvailableActivityRow>>

    @Query("SELECT status FROM participation_requests WHERE activityId = :activityId AND requesterId = :userId")
    fun observeStatus(activityId: Int, userId: Int?): Flow<String?>

    @Query("DELETE FROM participation_requests WHERE id = :requestId")
    suspend fun deleteRequest(requestId: Int)

    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertIgnore(request: ParticipationRequestEntity): Long
    @Query("SELECT * FROM participation_requests WHERE id = :requestId") suspend fun findById(requestId: Int): ParticipationRequestEntity?
    @Query("SELECT * FROM participation_requests WHERE activityId = :activityId AND requesterId = :requesterId") suspend fun findByActivityAndRequester(activityId: Int, requesterId: Int): ParticipationRequestEntity?
    @Query("UPDATE participation_requests SET status = :newStatus WHERE id = :requestId AND status = :expectedStatus") suspend fun updateStatusIfMatches(requestId: Int, expectedStatus: String, newStatus: String): Int
    @Query("SELECT * FROM activities WHERE id = :activityId") suspend fun findActivityById(activityId: Int): ActivityEntity?
    @Query("UPDATE activities SET confirmed = :confirmed WHERE id = :activityId") suspend fun updateActivityConfirmed(activityId: Int, confirmed: String)
    @Query("SELECT fullName FROM users WHERE id = :userId") suspend fun findUserName(userId: Int): String?

    @Transaction
    suspend fun requestParticipation(activityId: Int, requesterId: Int): RequestFeedback {
        val activity = findActivityById(activityId) ?: return RequestFeedback("La actividad ya no está disponible.", true)
        if (activity.creatorId == requesterId) return RequestFeedback("No puedes solicitar participación en una actividad que tú organizas.", true)
        val now = System.currentTimeMillis()
        if (activity.dateTimeMillis <= now) return RequestFeedback("Solo puedes solicitar participación en actividades futuras.", true)
        if (insertIgnore(ParticipationRequestEntity(activityId = activityId, requesterId = requesterId, createdAtMillis = now)) == -1L) {
            val status = ParticipationStatus.fromStored(findByActivityAndRequester(activityId, requesterId)?.status ?: "PENDING")
            return RequestFeedback("Ya tienes una solicitud (${status.label}) para «${activity.title}».")
        }
        return RequestFeedback("Solicitud enviada como Pendiente para «${activity.title}».")
    }

    @Transaction
    suspend fun changeStatus(requestId: Int, organizerId: Int, newStatus: ParticipationStatus): RequestFeedback {
        val request = findById(requestId) ?: return RequestFeedback("No se encontró la solicitud.", true)
        val activity = findActivityById(request.activityId) ?: return RequestFeedback("La actividad ya no está disponible.", true)
        if (activity.creatorId != organizerId) return RequestFeedback("Solo quien organiza la actividad puede cambiar sus solicitudes.", true)
        val current = ParticipationStatus.fromStored(request.status)
        if ((newStatus == ParticipationStatus.PENDING) == (current == ParticipationStatus.PENDING)) return RequestFeedback("La solicitud ya está en estado ${current.label}.", true)
        val confirmed = parseConfirmedParticipants(activity.confirmed).toMutableList()
        if (newStatus == ParticipationStatus.ACCEPTED && confirmed.size >= activity.maxParticipants) return RequestFeedback("El cupo de «${activity.title}» está completo (${confirmed.size} de ${activity.maxParticipants}). No se aceptó la solicitud.", true)
        if (updateStatusIfMatches(requestId, current.name, newStatus.name) != 1) return RequestFeedback("La solicitud cambió antes de guardar. Se muestra el estado real.", true)
        val name = findUserName(request.requesterId)?.trim()?.takeIf { it.isNotBlank() } ?: "Participante #${request.requesterId}"
        if (newStatus == ParticipationStatus.ACCEPTED) {
            confirmed.add(name); updateActivityConfirmed(activity.id, confirmed.joinToString("|"))
        } else if (current == ParticipationStatus.ACCEPTED) {
            val min = if (confirmed.firstOrNull() == activity.organizerName.trim()) 1 else 0
            val idx = confirmed.lastIndexOf(name)
            if (idx >= min) confirmed.removeAt(idx) else if (confirmed.size > min) confirmed.removeAt(confirmed.lastIndex)
            updateActivityConfirmed(activity.id, confirmed.joinToString("|"))
        }
        val msg = when (newStatus) {
            ParticipationStatus.ACCEPTED -> "Aceptaste la solicitud de $name para «${activity.title}»."
            ParticipationStatus.REJECTED -> "Rechazaste la solicitud de $name para «${activity.title}»."
            ParticipationStatus.PENDING -> "La solicitud de $name volvió a Pendiente."
        }
        return RequestFeedback(msg)
    }
}