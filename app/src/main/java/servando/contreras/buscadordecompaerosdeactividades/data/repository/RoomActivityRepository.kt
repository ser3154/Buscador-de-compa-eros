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
            entity?.toItem()?.copy(
                participation = when {
                    userId != null && entity.creatorId == userId -> ParticipationState.CREATOR
                    status == ParticipationStatus.ACCEPTED.name -> ParticipationState.PARTICIPANT
                    status == ParticipationStatus.PENDING.name -> ParticipationState.PENDING
                    else -> ParticipationState.VISITOR
                }
            )
        }


    override suspend fun join(activityId: Int, userId: Int, userName: String) {
        database.withTransaction {
            val activity = requestDao.findActivityById(activityId) ?: return@withTransaction
            if (activity.creatorId == userId) return@withTransaction
            if (activity.dateTimeMillis <= System.currentTimeMillis()) return@withTransaction
            val confirmed = parseConfirmedParticipants(activity.confirmed)
            if (confirmed.size >= activity.maxParticipants) return@withTransaction
            val existing = requestDao.findByActivityAndRequester(activityId, userId)
            if (existing != null) {
                if (existing.status != ParticipationStatus.REJECTED.name) return@withTransaction
                requestDao.deleteRequest(existing.id)
            }
            val status = if (activity.requiresApproval) ParticipationStatus.PENDING else ParticipationStatus.ACCEPTED
            requestDao.insertIgnore(
                ParticipationRequestEntity(
                    activityId = activityId,
                    requesterId = userId,
                    status = status.name
                )
            )
            if (status == ParticipationStatus.ACCEPTED) {
                requestDao.updateActivityConfirmed(activityId, (confirmed + userName.trim()).joinToString("|"))
            }
        }
    }

    override suspend fun leave(activityId: Int, userId: Int) {
        database.withTransaction {
            val request = requestDao.findByActivityAndRequester(activityId, userId) ?: return@withTransaction
            if (request.status == ParticipationStatus.ACCEPTED.name) {
                val activity = requestDao.findActivityById(activityId) ?: return@withTransaction
                val names = parseConfirmedParticipants(activity.confirmed).toMutableList()
                val name = requestDao.findUserName(userId)?.trim()
                val index = names.indexOfLast { it == name }
                if (index >= 0) names.removeAt(index)
                requestDao.updateActivityConfirmed(activityId, names.joinToString("|"))
            }
            requestDao.deleteRequest(request.id)
        }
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
                remoteId = remoteId
            )
        ).toInt()
    }

    override suspend fun requestParticipation(activityId: Int, requesterId: Int): RequestFeedback =
        requestDao.requestParticipation(activityId, requesterId)

    override suspend fun updateRequestStatus(
        requestId: Int,
        organizerId: Int,
        status: ParticipationStatus
    ): RequestFeedback = requestDao.changeStatus(requestId, organizerId, status)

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
        status = status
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
        maxParticipants = maxParticipants
    )
}