package servando.contreras.buscadordecompaerosdeactividades.viewmodel

import servando.contreras.buscadordecompaerosdeactividades.domain.model.MeetingPoint
import android.app.Application
import kotlinx.coroutines.CancellationException
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.update
import servando.contreras.buscadordecompaerosdeactividades.CoincideApp
import servando.contreras.buscadordecompaerosdeactividades.domain.model.ActivityItem
import servando.contreras.buscadordecompaerosdeactividades.domain.model.AvailableActivity
import servando.contreras.buscadordecompaerosdeactividades.domain.model.CalendarActivity
import servando.contreras.buscadordecompaerosdeactividades.domain.model.NewActivityData
import servando.contreras.buscadordecompaerosdeactividades.domain.model.ParticipationRequest
import servando.contreras.buscadordecompaerosdeactividades.domain.model.ParticipationStatus
import servando.contreras.buscadordecompaerosdeactividades.domain.model.RequestFeedback
import java.time.LocalDateTime

sealed interface ActivityEditState {
    data object Idle : ActivityEditState
    data object Saving : ActivityEditState
    data object Saved : ActivityEditState
    data class Error(val message: String) : ActivityEditState
}

@OptIn(ExperimentalCoroutinesApi::class)
class ActivityViewModel(app: Application) : AndroidViewModel(app) {
    private val activityRepository = getApplication<CoincideApp>().activityRepository
    private val mutex = Mutex()
    private val currentUserId = MutableStateFlow<Int?>(null)
    private val clockMillis = MutableStateFlow(System.currentTimeMillis())
    private val _busyRequestIds = MutableStateFlow<Set<Int>>(emptySet())
    private val _busyActivityIds = MutableStateFlow<Set<Int>>(emptySet())
    private val _requestFeedback = MutableStateFlow<RequestFeedback?>(null)

    val busyRequestIds: StateFlow<Set<Int>> = _busyRequestIds.asStateFlow()
    val busyActivityIds: StateFlow<Set<Int>> = _busyActivityIds.asStateFlow()
    val requestFeedback: StateFlow<RequestFeedback?> = _requestFeedback.asStateFlow()

    val activities = combine(currentUserId, clockMillis) { userId, now -> userId to now }
        .flatMapLatest { (userId, now) ->
            activityRepository.activities(userId).map { lista -> lista.filter { it.dateTimeMillis > now } }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val calendarActivities = forCurrentUser(activityRepository::calendarActivities)
    val receivedRequests = forCurrentUser(activityRepository::receivedRequests)
    val sentRequests = forCurrentUser(activityRepository::sentRequests)

    val availableActivities = combine(currentUserId, clockMillis) { userId, now -> userId to now }
        .flatMapLatest { (userId, now) ->
            if (userId == null) flowOf(emptyList())
            else activityRepository.availableActivities(userId, now)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())


    private fun <T> forCurrentUser(query: (Int) -> kotlinx.coroutines.flow.Flow<List<T>>) =
        currentUserId.flatMapLatest { userId ->
            if (userId == null) flowOf(emptyList()) else query(userId)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setCurrentUser(userId: Int?) {
        if (currentUserId.value != userId) {
            currentUserId.value = userId
            _requestFeedback.value = null
            _busyRequestIds.value = emptySet()
            _busyActivityIds.value = emptySet()
        }
        if (userId != null) clockMillis.value = System.currentTimeMillis()
    }

    fun refreshAvailableClock() { clockMillis.value = System.currentTimeMillis() }

    fun clearFeedback() { _requestFeedback.value = null }

    fun activity(id: Int) = activityRepository.activity(id)

    fun detail(id: Int, userId: Int?) = activityRepository.detail(id, userId)

    fun join(id: Int, userId: Int, userName: String) {
        viewModelScope.launch { activityRepository.join(id, userId, userName) }
    }

    fun leave(id: Int, userId: Int) {
        viewModelScope.launch { activityRepository.leave(id, userId) }
    }

    private val _editState = MutableStateFlow<ActivityEditState>(ActivityEditState.Idle)
    val editState = _editState.asStateFlow()

    fun resetEditState() {
        if (_editState.value != ActivityEditState.Saving) _editState.value = ActivityEditState.Idle
    }

    fun edit(id: Int, userId: Int?, title: String, description: String, place: String, meetingPoint: MeetingPoint?) {
        if (_editState.value == ActivityEditState.Saving) return
        if (userId == null) {
            _editState.value = ActivityEditState.Error("Inicia sesion para guardar los cambios.")
            return
        }
        _editState.value = ActivityEditState.Saving
        viewModelScope.launch {
            _editState.value = try {
                if (activityRepository.edit(id, userId, title, description, place, meetingPoint)) ActivityEditState.Saved
                else ActivityEditState.Error("La actividad ya no existe o ya no puedes editarla.")
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ActivityEditState.Error("No se pudo guardar en el dispositivo. Intentalo de nuevo.")
            }
        }
    }

    fun delete(id: Int, userId: Int, onDone: () -> Unit) {
        viewModelScope.launch {
            activityRepository.delete(id, userId)
            onDone()
        }
    }

    fun create(data: NewActivityData, organizer: String, creatorId: Int?, onDone: () -> Unit) {
        viewModelScope.launch {
            activityRepository.create(data, organizer, creatorId)
            onDone()
        }
    }

    fun requestParticipation(activityId: Int) {
        currentUserId.value?.let { userId ->
            runAction(_busyActivityIds, activityId, "No se pudo enviar la solicitud.") {
                activityRepository.requestParticipation(activityId, userId)
            }
        }
    }

    fun updateRequestStatus(requestId: Int, status: ParticipationStatus) {
        currentUserId.value?.let { userId ->
            runAction(_busyRequestIds, requestId, "No se pudo actualizar la solicitud.") {
                activityRepository.updateRequestStatus(requestId, userId, status)
            }
        }
    }

    private fun runAction(
        busy: MutableStateFlow<Set<Int>>,
        id: Int,
        errorMessage: String,
        block: suspend () -> RequestFeedback
    ) {
        if (id in busy.value) return
        busy.update { it + id }
        viewModelScope.launch {
            try {
                _requestFeedback.value = mutex.withLock { block() }
            } catch (_: Exception) {
                _requestFeedback.value = RequestFeedback(
                    "$errorMessage Se muestra el estado real guardado.",
                    isError = true
                )
            } finally {
                busy.update { it - id }
            }
        }
    }
}