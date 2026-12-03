package servando.contreras.buscadordecompaerosdeactividades.viewmodel

import android.app.Application
import androidx.room.withTransaction
import servando.contreras.buscadordecompaerosdeactividades.data.local.ActivityWithParticipants
import servando.contreras.buscadordecompaerosdeactividades.data.local.ActivityParticipation
import servando.contreras.buscadordecompaerosdeactividades.data.local.UserEntity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import servando.contreras.buscadordecompaerosdeactividades.data.ActivityItem
import servando.contreras.buscadordecompaerosdeactividades.data.ParticipationState
import servando.contreras.buscadordecompaerosdeactividades.data.local.ActivityEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.AppDatabase
import servando.contreras.buscadordecompaerosdeactividades.data.local.SeedData
import servando.contreras.buscadordecompaerosdeactividades.data.local.toItem
import java.time.LocalDateTime
import java.time.ZoneId

class ActivityViewModel(app: Application) : AndroidViewModel(app) {
    private val database = AppDatabase.get(app)
    private val dao = database.activityDao()

    val activities: StateFlow<List<ActivityItem>> = dao.observeAll()
        .map { list -> list.map { it.toItem() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            if (dao.count() == 0) dao.insertAll(SeedData.activities)
        }
    }

    fun detail(id: Int, userId: Int?): Flow<ActivityItem?> = dao.observeDetail(id).map { detail ->
        detail?.let { detailItem(it, userId) }
    }

    private fun detailItem(detail: ActivityWithParticipants, userId: Int?): ActivityItem {
        val item = detail.activity.toItem()
        val membership = detail.participants.find { it.userId == userId }
        val state = when {
            userId != null && userId == detail.activity.creatorId -> ParticipationState.CREATOR
            membership != null -> ParticipationState.valueOf(membership.state)
            else -> ParticipationState.VISITOR
        }
        val confirmed = detail.participants.filter { it.state == ParticipationState.PARTICIPANT.name }
        return item.copy(
            participation = state,
            confirmed = item.confirmed + confirmed.map { it.name }
        )
    }

    fun join(id: Int, user: UserEntity) {
        viewModelScope.launch {
            database.withTransaction {
                val detail = dao.getDetail(id) ?: return@withTransaction
                val item = detailItem(detail, user.id)
                if (item.participation != ParticipationState.VISITOR ||
                    item.confirmed.size >= item.maxParticipants) return@withTransaction
                val state = if (item.requiresApproval) ParticipationState.PENDING else ParticipationState.PARTICIPANT
                dao.join(ActivityParticipation(id, user.id, user.fullName, state.name))
            }
        }
    }

    fun leave(id: Int, userId: Int) {
        viewModelScope.launch { dao.leave(id, userId) }
    }

    fun edit(id: Int, userId: Int, title: String, description: String, place: String) {
        viewModelScope.launch { dao.edit(id, userId, title, description, place) }
    }

    fun delete(id: Int, userId: Int, onDone: () -> Unit) {
        viewModelScope.launch {
            dao.delete(id, userId)
            onDone()
        }
    }

    fun create(
        title: String, category: String, description: String,
        dateTime: LocalDateTime, place: String,
        organizer: String, creatorId: Int?, onDone: () -> Unit
    ) {
        viewModelScope.launch {
            dao.insert(
                ActivityEntity(
                    title = title, category = category, description = description,
                    dateTimeMillis = dateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                    place = place, organizerName = organizer,
                    confirmed = organizer,
                    participation = ParticipationState.CREATOR.name,
                    creatorId = creatorId
                )
            )
            onDone()
        }
    }
}