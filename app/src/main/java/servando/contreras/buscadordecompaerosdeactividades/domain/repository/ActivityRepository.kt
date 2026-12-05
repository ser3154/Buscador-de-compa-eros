package servando.contreras.buscadordecompaerosdeactividades.domain.repository

import kotlinx.coroutines.flow.Flow
import servando.contreras.buscadordecompaerosdeactividades.domain.model.ActivityItem
import servando.contreras.buscadordecompaerosdeactividades.domain.model.AvailableActivity
import servando.contreras.buscadordecompaerosdeactividades.domain.model.CalendarActivity
import servando.contreras.buscadordecompaerosdeactividades.domain.model.ParticipationRequest
import servando.contreras.buscadordecompaerosdeactividades.domain.model.ParticipationStatus
import servando.contreras.buscadordecompaerosdeactividades.domain.model.RequestFeedback
import java.time.LocalDateTime

interface ActivityRepository {
    val activities: Flow<List<ActivityItem>>

    fun calendarActivities(userId: Int): Flow<List<CalendarActivity>>
    fun receivedRequests(userId: Int): Flow<List<ParticipationRequest>>
    fun sentRequests(userId: Int): Flow<List<ParticipationRequest>>
    fun availableActivities(userId: Int, nowMillis: Long): Flow<List<AvailableActivity>>
    fun activity(id: Int): Flow<ActivityItem?>
    fun detail(id: Int, userId: Int?): Flow<ActivityItem?>

    suspend fun seedActivitiesIfEmpty()
    suspend fun join(activityId: Int, userId: Int, userName: String)
    suspend fun leave(activityId: Int, userId: Int)
    suspend fun edit(activityId: Int, userId: Int, title: String, description: String, place: String)
    suspend fun delete(activityId: Int, userId: Int)
    suspend fun create(
        title: String,
        category: String,
        description: String,
        dateTime: LocalDateTime,
        place: String,
        organizer: String,
        creatorId: Int?
    )
    suspend fun requestParticipation(activityId: Int, requesterId: Int): RequestFeedback
    suspend fun updateRequestStatus(
        requestId: Int,
        organizerId: Int,
        status: ParticipationStatus
    ): RequestFeedback
}