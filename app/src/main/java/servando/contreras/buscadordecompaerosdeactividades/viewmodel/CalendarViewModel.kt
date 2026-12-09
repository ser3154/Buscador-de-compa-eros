package servando.contreras.buscadordecompaerosdeactividades.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import servando.contreras.buscadordecompaerosdeactividades.CoincideApp
import servando.contreras.buscadordecompaerosdeactividades.domain.model.CalendarActivity

sealed interface CalendarUiState {
    data object Loading : CalendarUiState
    data class Content(val activities: List<CalendarActivity>) : CalendarUiState
    data class Error(val message: String) : CalendarUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModel(app: Application) : AndroidViewModel(app) {
    private val activityRepository = getApplication<CoincideApp>().activityRepository
    private val currentUserId = MutableStateFlow<Int?>(null)
    private val reloadTrigger = MutableStateFlow(0)

    val uiState: StateFlow<CalendarUiState> = combine(currentUserId, reloadTrigger) { userId, _ -> userId }
        .flatMapLatest { userId ->
            if (userId == null) {
                flowOf(CalendarUiState.Content(emptyList()))
            } else {
                activityRepository.calendarActivities(userId)
                    .map<List<CalendarActivity>, CalendarUiState> { CalendarUiState.Content(it) }
                    .onStart { emit(CalendarUiState.Loading) }
                    .catch { emit(CalendarUiState.Error("No se pudo cargar tu calendario. Intenta de nuevo.")) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CalendarUiState.Loading)

    fun setCurrentUser(userId: Int?) {
        if (currentUserId.value != userId) {
            currentUserId.value = userId
        }
    }

    fun retry() {
        reloadTrigger.value++
    }
}
