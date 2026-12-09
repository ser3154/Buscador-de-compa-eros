package servando.contreras.buscadordecompaerosdeactividades.data.local.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.ActivityEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.ActivityParticipation
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.ParticipationRequestEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.parseConfirmedParticipants
import servando.contreras.buscadordecompaerosdeactividades.domain.model.MeetingPoint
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
    // Se lee como texto para que un valor antiguo o remoto desconocido no rompa toda la lista.
    val status: String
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
    val confirmed: String,
    val requiresApproval: Boolean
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
               organizerName, maxParticipants, confirmed, requiresApproval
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

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertParticipation(participation: ActivityParticipation)

    @Query("SELECT * FROM activity_participation WHERE activityId = :activityId AND userId = :userId LIMIT 1")
    suspend fun findParticipation(activityId: Int, userId: Int): ActivityParticipation?

    @Query("SELECT * FROM activity_participation WHERE activityId = :activityId")
    suspend fun findParticipationsForActivity(activityId: Int): List<ActivityParticipation>

    @Query("DELETE FROM activity_participation WHERE activityId = :activityId AND userId = :userId")
    suspend fun deleteParticipation(activityId: Int, userId: Int)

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

    /**
     * Regla unificada de admisión usada por Detalle y Solicitudes.
     * El estado, la lista de confirmados y activity_participation se actualizan en la misma transacción.
     */
    @Transaction
    suspend fun admitOrRequest(
        activityId: Int,
        requesterId: Int,
        fallbackName: String = "",
        allowRetryAfterRejection: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ): RequestFeedback {
        val activity = findActivityById(activityId)
            ?: return RequestFeedback("La actividad ya no está disponible.", isError = true)
        if (activity.creatorId == requesterId) {
            return RequestFeedback(
                "No puedes solicitar participación en una actividad que tú organizas.",
                isError = true
            )
        }
        if (!activity.isPublic) {
            return RequestFeedback("Esta actividad es privada.", isError = true)
        }
        if (activity.dateTimeMillis <= nowMillis) {
            return RequestFeedback(
                "Solo puedes solicitar participación en actividades futuras.",
                isError = true
            )
        }

        val confirmed = parseConfirmedParticipants(activity.confirmed).toMutableList()
        val existing = findByActivityAndRequester(activityId, requesterId)
        if (existing != null) {
            val status = ParticipationStatus.fromStored(existing.status)
            if (allowRetryAfterRejection && status == ParticipationStatus.REJECTED) {
                deleteRequest(existing.id)
            } else {
                return RequestFeedback("Ya tienes una solicitud (${status.label}) para «${activity.title}».")
            }
        }

        if (confirmed.size >= activity.maxParticipants) {
            return RequestFeedback(
                "El cupo de «${activity.title}» está completo (${confirmed.size} de ${activity.maxParticipants}).",
                isError = true
            )
        }

        val targetStatus = if (activity.requiresApproval) ParticipationStatus.PENDING else ParticipationStatus.ACCEPTED
        val rowId = insertIgnore(
            ParticipationRequestEntity(
                activityId = activityId,
                requesterId = requesterId,
                status = targetStatus.name,
                createdAtMillis = nowMillis
            )
        )
        if (rowId == -1L) {
            val latest = findByActivityAndRequester(activityId, requesterId)
            val status = ParticipationStatus.fromStored(latest?.status)
            return RequestFeedback("Ya tienes una solicitud (${status.label}) para «${activity.title}».")
        }

        if (targetStatus == ParticipationStatus.ACCEPTED) {
            val requesterName = resolveRequesterName(requesterId, fallbackName)
            confirmed.add(requesterName)
            updateActivityConfirmed(activity.id, confirmed.joinToString("|"))
            upsertParticipation(
                ActivityParticipation(
                    activityId = activity.id,
                    userId = requesterId,
                    name = requesterName,
                    state = "PARTICIPANT"
                )
            )
            return RequestFeedback("Te uniste a «${activity.title}». Ya aparece en tu calendario.")
        }

        return RequestFeedback("Solicitud enviada como Pendiente para «${activity.title}».")
    }

    @Transaction
    suspend fun requestParticipation(activityId: Int, requesterId: Int): RequestFeedback =
        admitOrRequest(activityId, requesterId, allowRetryAfterRejection = false)

    @Transaction
    suspend fun leaveActivity(activityId: Int, userId: Int) {
        val request = findByActivityAndRequester(activityId, userId) ?: return
        if (request.status == ParticipationStatus.ACCEPTED.name) {
            val activity = findActivityById(activityId)
            if (activity != null) {
                releaseSpot(activity, userId)
            }
        }
        deleteParticipation(activityId, userId)
        deleteRequest(request.id)
    }

    @Transaction
    suspend fun changeStatus(
        requestId: Int,
        organizerId: Int,
        newStatus: ParticipationStatus,
        nowMillis: Long = System.currentTimeMillis()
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
        if (currentStatus == ParticipationStatus.UNKNOWN || newStatus == ParticipationStatus.UNKNOWN) {
            return RequestFeedback(
                "Esta solicitud requiere revisión antes de cambiar su estado.",
                isError = true
            )
        }
        if ((newStatus == ParticipationStatus.PENDING) == (currentStatus == ParticipationStatus.PENDING)) {
            return RequestFeedback(
                "La solicitud ya está en estado ${currentStatus.label}.",
                isError = true
            )
        }
        if (newStatus == ParticipationStatus.ACCEPTED && activity.dateTimeMillis <= nowMillis) {
            return RequestFeedback(
                "No puedes aceptar solicitudes de una actividad que ya inició.",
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

        val requesterName = resolveRequesterName(request.requesterId)
        if (newStatus == ParticipationStatus.ACCEPTED) {
            confirmed.add(requesterName)
            updateActivityConfirmed(activity.id, confirmed.joinToString("|"))
            // Guardamos el nombre con el que se aceptó para liberar el lugar exacto si luego cambia su perfil.
            upsertParticipation(
                ActivityParticipation(
                    activityId = activity.id,
                    userId = request.requesterId,
                    name = requesterName,
                    state = "PARTICIPANT"
                )
            )
        } else if (currentStatus == ParticipationStatus.ACCEPTED) {
            releaseSpot(activity, request.requesterId)
        }

        val message = when (newStatus) {
            ParticipationStatus.ACCEPTED -> "Aceptaste la solicitud de $requesterName para «${activity.title}»."
            ParticipationStatus.REJECTED -> "Rechazaste la solicitud de $requesterName para «${activity.title}»."
            ParticipationStatus.PENDING -> "La solicitud de $requesterName volvió a Pendiente."
            ParticipationStatus.UNKNOWN -> "La solicitud requiere revisión."
        }
        return RequestFeedback(message)
    }

    /** Revierte una admisión local si el servidor rechazó el último lugar por concurrencia. */
    @Transaction
    suspend fun revertAcceptedTo(activityId: Int, requesterId: Int, fallbackStatus: ParticipationStatus?) {
        val existing = findByActivityAndRequester(activityId, requesterId) ?: return
        val activity = findActivityById(activityId)
        if (existing.status == ParticipationStatus.ACCEPTED.name && activity != null) {
            releaseSpot(activity, requesterId)
        }
        if (fallbackStatus == null) {
            deleteRequest(existing.id)
        } else {
            updateStatusIfMatches(existing.id, existing.status, fallbackStatus.name)
        }
    }

    private suspend fun resolveRequesterName(requesterId: Int, fallbackName: String = ""): String =
        findUserName(requesterId)?.trim()?.takeIf { it.isNotBlank() }
            ?: fallbackName.trim().takeIf { it.isNotBlank() }
            ?: "Participante #$requesterId"

    /**
     * Libera el lugar exacto de un participante sin afectar a otras personas.
     * Primero usa el nombre guardado en activity_participation; solo para registros antiguos
     * sin entrada en esa tabla busca por nombre actual dentro de los lugares no protegidos.
     */
    private suspend fun releaseSpot(activity: ActivityEntity, userId: Int) {
        val confirmed = parseConfirmedParticipants(activity.confirmed).toMutableList()
        val minRemaining = if (confirmed.firstOrNull() == activity.organizerName.trim()) 1 else 0
        val tracked = findParticipation(activity.id, userId)
        val currentName = findUserName(userId)?.trim()?.takeIf { it.isNotBlank() }

        val targetName = tracked?.name?.trim()?.takeIf { it.isNotBlank() } ?: currentName
        var removed = false
        if (targetName != null) {
            val index = (confirmed.lastIndex downTo minRemaining).firstOrNull { confirmed[it] == targetName }
            if (index != null) {
                confirmed.removeAt(index)
                removed = true
            }
        }
        if (!removed && currentName != null && currentName != targetName) {
            val index = (confirmed.lastIndex downTo minRemaining).firstOrNull { confirmed[it] == currentName }
            if (index != null) {
                confirmed.removeAt(index)
                removed = true
            }
        }
        if (!removed) {
            // Registro antiguo ambiguo: si solo hay un lugar no reclamado por otros usuarios rastreados, lo retiramos.
            val otherTrackedNames = findParticipationsForActivity(activity.id)
                .filter { it.userId != userId }
                .map { it.name.trim() }
                .toMutableList()
            val unclaimedIndices = mutableListOf<Int>()
            for (i in minRemaining until confirmed.size) {
                val entry = confirmed[i]
                if (!otherTrackedNames.remove(entry)) {
                    unclaimedIndices.add(i)
                }
            }
            if (unclaimedIndices.size == 1) {
                confirmed.removeAt(unclaimedIndices.single())
            }
        }

        deleteParticipation(activity.id, userId)
        updateActivityConfirmed(activity.id, confirmed.joinToString("|"))
    }
}
