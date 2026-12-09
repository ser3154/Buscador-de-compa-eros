package servando.contreras.buscadordecompaerosdeactividades.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import servando.contreras.buscadordecompaerosdeactividades.CoincideApp
import servando.contreras.buscadordecompaerosdeactividades.domain.model.MeetingPoint
import servando.contreras.buscadordecompaerosdeactividades.domain.model.NewActivityData

sealed interface ActivityEditState {
    data object Idle : ActivityEditState
    data object Saving : ActivityEditState
    data object Saved : ActivityEditState
    data class Error(val message: String) : ActivityEditState
}

/** Administra el flujo de Explorar, Crear, Editar, Eliminar y Detalle de actividades. */
@OptIn(ExperimentalCoroutinesApi::class)
class ActivityViewModel(app: Application) : AndroidViewModel(app) {
    private val activityRepository = getApplication<CoincideApp>().activityRepository
    private val currentUserId = MutableStateFlow<Int?>(null)
    private val clockMillis = MutableStateFlow(System.currentTimeMillis())

    val activities = combine(currentUserId, clockMillis) { userId, now -> userId to now }
        .flatMapLatest { (userId, now) ->
            activityRepository.activities(userId).map { lista -> lista.filter { it.dateTimeMillis > now } }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _editState = MutableStateFlow<ActivityEditState>(ActivityEditState.Idle)
    val editState = _editState.asStateFlow()

    private val _isCreating = MutableStateFlow(false)
    val isCreating: StateFlow<Boolean> = _isCreating.asStateFlow()

    private val _createError = MutableStateFlow<String?>(null)
    val createError: StateFlow<String?> = _createError.asStateFlow()

    fun setCurrentUser(userId: Int?) {
        if (currentUserId.value != userId) {
            currentUserId.value = userId
        }
        if (userId != null) clockMillis.value = System.currentTimeMillis()
    }

    fun refreshAvailableClock() {
        clockMillis.value = System.currentTimeMillis()
    }

    fun clearCreateError() {
        _createError.value = null
    }

    fun activity(id: Int) = activityRepository.activity(id)

    fun detail(id: Int, userId: Int?) = activityRepository.detail(id, userId)

    fun join(id: Int, userId: Int, userName: String) {
        viewModelScope.launch { activityRepository.join(id, userId, userName) }
    }

    fun leave(id: Int, userId: Int) {
        viewModelScope.launch { activityRepository.leave(id, userId) }
    }

    fun resetEditState() {
        if (_editState.value != ActivityEditState.Saving) _editState.value = ActivityEditState.Idle
    }

    fun edit(id: Int, userId: Int?, title: String, description: String, place: String, meetingPoint: MeetingPoint?) {
        if (_editState.value == ActivityEditState.Saving) return
        if (userId == null) {
            _editState.value = ActivityEditState.Error("Inicia sesión para guardar los cambios.")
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
                ActivityEditState.Error("No se pudo guardar en el dispositivo. Inténtalo de nuevo.")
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
        if (_isCreating.value) return
        if (creatorId == null) {
            _createError.value = "Inicia sesión para publicar una actividad."
            return
        }
        _createError.value = null
        _isCreating.value = true
        viewModelScope.launch {
            try {
                activityRepository.create(data, organizer, creatorId)
                onDone()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _createError.value = "No se pudo publicar la actividad. Inténtalo de nuevo."
            } finally {
                _isCreating.value = false
            }
        }
    }
}
