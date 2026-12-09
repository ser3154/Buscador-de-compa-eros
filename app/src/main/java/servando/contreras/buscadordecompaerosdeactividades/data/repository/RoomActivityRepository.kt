package servando.contreras.buscadordecompaerosdeactividades.data.repository

import servando.contreras.buscadordecompaerosdeactividades.domain.model.MeetingPoint
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import servando.contreras.buscadordecompaerosdeactividades.domain.model.ActivityItem
import servando.contreras.buscadordecompaerosdeactividades.domain.model.ParticipationState
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.ActivityEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.AppDatabase
import servando.contreras.buscadordecompaerosdeactividades.data.local.dao.AvailableActivityRow
import servando.contreras.buscadordecompaerosdeactividades.data.local.dao.CalendarActivityRow
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.ParticipationRequestEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.dao.RequestRow
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.parseConfirmedParticipants
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.toItem
import servando.contreras.buscadordecompaerosdeactividades.domain.model.AvailableActivity
import servando.contreras.buscadordecompaerosdeactividades.domain.model.CalendarActivity
import servando.contreras.buscadordecompaerosdeactividades.domain.model.NewActivityData
import servando.contreras.buscadordecompaerosdeactividades.domain.model.ParticipationRequest
import servando.contreras.buscadordecompaerosdeactividades.domain.model.ParticipationStatus
import servando.contreras.buscadordecompaerosdeactividades.domain.model.RequestFeedback
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.ActivityRepository
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val spanishLocale = Locale.forLanguageTag("es-MX")
private val dateFormatter = DateTimeFormatter.ofPattern("EEE d MMM yyyy", spanishLocale)
private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private fun toLocalDateTime(millis: Long) = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDateTime()
private fun formatDateTime(millis: Long) = toLocalDateTime(millis).let {
    "${it.format(dateFormatter).replaceFirstChar { first -> first.titlecase(spanishLocale) }} · ${it.format(timeFormatter)}"
}

class RoomActivityRepository(private val database: AppDatabase) : ActivityRepository {
    private val activityDao = database.activityDao()
    private val requestDao = database.participationRequestDao()
    private val userDao = database.userDao()
    private val usuarioDao = database.usuarioDao()

    override fun activities(userId: Int?): Flow<List<ActivityItem>> =
        (if (userId == null) activityDao.observePublic() else activityDao.observeVisibleTo(userId))
            .map { rows -> rows.map { it.toItem() } }

    override fun calendarActivities(userId: Int): Flow<List<CalendarActivity>> =
        requestDao.observeCalendarActivities(userId).map { rows -> rows.map { it.toDomain() } }

    override fun receivedRequests(userId: Int): Flow<List<ParticipationRequest>> =
        requestDao.observeReceivedRequests(userId).map { rows -> rows.map { it.toDomain() } }

    override fun sentRequests(userId: Int): Flow<List<ParticipationRequest>> =
        requestDao.observeSentRequests(userId).map { rows -> rows.map { it.toDomain() } }

    override fun availableActivities(userId: Int, nowMillis: Long): Flow<List<AvailableActivity>> =
        requestDao.observeAvailableActivities(userId, nowMillis).map { rows -> rows.map { it.toDomain() } }

    override fun activity(id: Int): Flow<ActivityItem?> =
        activityDao.observeById(id).map { it?.toItem() }

    override fun detail(id: Int, userId: Int?): Flow<ActivityItem?> =
        combine(activityDao.observeById(id), requestDao.observeStatus(id, userId)) { entity, status ->
            if (entity == null) return@combine null
            val creator = entity.creatorId?.let { userDao.findById(it) }
            val creatorEmail = creator?.email?.trim()?.lowercase().orEmpty()
            val localProfile = creatorEmail.takeIf { it.isNotBlank() }?.let { usuarioDao.buscarPorCorreo(it) }
            // Para registros antiguos usamos el nickname como pista; el diálogo valida que el correo coincida.
            val organizerUsername = entity.organizerUsername
                .ifBlank { localProfile?.usuario.orEmpty() }
                .ifBlank { creator?.nickname.orEmpty() }
            entity.toItem().copy(
                organizerEmail = creatorEmail,
                organizerUsername = organizerUsername,
                participation = when {
                    userId != null && entity.creatorId == userId -> ParticipationState.CREATOR
                    status == ParticipationStatus.ACCEPTED.name -> ParticipationState.PARTICIPANT
                    status == ParticipationStatus.PENDING.name -> ParticipationState.PENDING
                    else -> ParticipationState.VISITOR
                }
            )
        }


    override suspend fun join(activityId: Int, userId: Int, userName: String) {
        requestDao.admitOrRequest(
            activityId = activityId,
            requesterId = userId,
            fallbackName = userName,
            allowRetryAfterRejection = true
        )
    }

    override suspend fun leave(activityId: Int, userId: Int) {
        requestDao.leaveActivity(activityId, userId)
    }

    override suspend fun edit(activityId: Int, userId: Int, title: String, description: String, place: String, meetingPoint: MeetingPoint?): Boolean {
        return activityDao.edit(activityId, userId, title, description, place, meetingPoint?.latitude, meetingPoint?.longitude) == 1
    }

    override suspend fun delete(activityId: Int, userId: Int) {
        activityDao.delete(activityId, userId)
    }

    override suspend fun create(data: NewActivityData, organizer: String, creatorId: Int?) {
        createLocal(data, organizer, creatorId, remoteId = null)
    }

    suspend fun createLocal(
        data: NewActivityData, organizer: String, creatorId: Int?, remoteId: String?
    ): Int {
        val dateTimeMillis = data.dateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val creator = creatorId?.let { userDao.findById(it) }
        val creatorUsername = creator?.email?.trim()?.lowercase()
            ?.let { usuarioDao.buscarPorCorreo(it)?.usuario }
            ?.ifBlank { creator.nickname }
            ?: creator?.nickname.orEmpty()
        return activityDao.insert(
            ActivityEntity(
                title = data.title,
                category = data.category,
                description = data.description,
                dateTimeMillis = dateTimeMillis,
                place = data.place,
                latitude = data.meetingPoint?.latitude,
                longitude = data.meetingPoint?.longitude,
                organizerName = organizer,
                maxParticipants = data.maxParticipants,
                confirmed = organizer,
                participation = ParticipationState.CREATOR.name,
                creatorId = creatorId,
                requiresApproval = data.requiresApproval,
                isPublic = data.isPublic,
                priceRange = data.priceRange,
                imageUri = data.imageUri,
                remoteId = remoteId,
                organizerUsername = creatorUsername
            )
        ).toInt()
    }

    override suspend fun requestParticipation(activityId: Int, requesterId: Int): RequestFeedback =
        requestDao.admitOrRequest(activityId, requesterId, allowRetryAfterRejection = false)

    override suspend fun updateRequestStatus(
        requestId: Int,
        organizerId: Int,
        status: ParticipationStatus
    ): RequestFeedback = requestDao.changeStatus(requestId, organizerId, status)

    suspend fun revertAcceptedTo(activityId: Int, requesterId: Int, fallbackStatus: ParticipationStatus?) {
        requestDao.revertAcceptedTo(activityId, requesterId, fallbackStatus)
    }

    private fun CalendarActivityRow.toDomain() = CalendarActivity(
        activityId = activityId,
        title = title,
        date = toLocalDateTime(dateTimeMillis).toLocalDate(),
        time = toLocalDateTime(dateTimeMillis).format(timeFormatter),
        dateTimeMillis = dateTimeMillis,
        place = place,
        distance = distance,
        isOrganizer = isOrganizer,
        meetingPoint = meetingPoint
    )

    private fun RequestRow.toDomain() = ParticipationRequest(
        requestId = requestId,
        activityId = activityId,
        title = title,
        dateTimeLabel = formatDateTime(dateTimeMillis),
        place = place,
        organizerName = organizerName,
        occupiedSpots = parseConfirmedParticipants(confirmed).size,
        maxParticipants = maxParticipants,
        requesterName = fullName,
        requesterNickname = nickname,
        status = ParticipationStatus.fromStored(status)
    )

    private fun AvailableActivityRow.toDomain() = AvailableActivity(
        activityId = activityId,
        title = title,
        category = category,
        dateTimeLabel = formatDateTime(dateTimeMillis),
        place = place,
        distance = distance,
        organizerName = organizerName,
        occupiedSpots = parseConfirmedParticipants(confirmed).size,
        maxParticipants = maxParticipants,
        requiresApproval = requiresApproval
    )
}