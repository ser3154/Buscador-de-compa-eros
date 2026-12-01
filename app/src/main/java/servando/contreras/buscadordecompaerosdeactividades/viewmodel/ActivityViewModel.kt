package servando.contreras.buscadordecompaerosdeactividades.viewmodel

import android.app.Application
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
    private val dao = AppDatabase.get(app).activityDao()

    val activities: StateFlow<List<ActivityItem>> = dao.observeAll()
        .map { list -> list.map { it.toItem() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            if (dao.count() == 0) dao.insertAll(SeedData.activities)
        }
    }

    fun activity(id: Int): Flow<ActivityItem?> = dao.observeById(id).map { it?.toItem() }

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