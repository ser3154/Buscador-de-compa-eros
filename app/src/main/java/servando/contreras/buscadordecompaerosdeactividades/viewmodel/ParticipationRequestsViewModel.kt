package servando.contreras.buscadordecompaerosdeactividades.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import servando.contreras.buscadordecompaerosdeactividades.CoincideApp
import servando.contreras.buscadordecompaerosdeactividades.domain.model.AvailableActivity
import servando.contreras.buscadordecompaerosdeactividades.domain.model.ParticipationRequest
import servando.contreras.buscadordecompaerosdeactividades.domain.model.ParticipationStatus
import servando.contreras.buscadordecompaerosdeactividades.domain.model.RequestFeedback

data class ParticipationRequestsUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val receivedRequests: List<ParticipationRequest> = emptyList(),
    val sentRequests: List<ParticipationRequest> = emptyList(),
    val availableActivities: List<AvailableActivity> = emptyList(),
    val busyRequestIds: Set<Int> = emptySet(),
    val busyActivityIds: Set<Int> = emptySet(),
    val feedback: RequestFeedback? = null
)

private data class RequestsData(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val received: List<ParticipationRequest> = emptyList(),
    val sent: List<ParticipationRequest> = emptyList(),
    val available: List<AvailableActivity> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
class ParticipationRequestsViewModel(app: Application) : AndroidViewModel(app) {
    private val activityRepository = getApplication<CoincideApp>().activityRepository
    private val mutex = Mutex()
    private val currentUserId = MutableStateFlow<Int?>(null)
    private val clockMillis = MutableStateFlow(System.currentTimeMillis())
    private val reloadTrigger = MutableStateFlow(0)
    private val busyRequestIds = MutableStateFlow<Set<Int>>(emptySet())
    private val busyActivityIds = MutableStateFlow<Set<Int>>(emptySet())
    private val feedback = MutableStateFlow<RequestFeedback?>(null)

    private val dataFlow = combine(currentUserId, clockMillis, reloadTrigger) { userId, now, _ -> userId to now }
        .flatMapLatest { (userId, now) ->
            if (userId == null) {
                flowOf(RequestsData(isLoading = false))
            } else {
                combine(
                    activityRepository.receivedRequests(userId),
                    activityRepository.sentRequests(userId),
                    activityRepository.availableActivities(userId, now)
                ) { received, sent, available ->
                    RequestsData(
                        isLoading = false,
                        received = received,
                        sent = sent,
                        available = available
                    )
                }
                    .onStart { emit(RequestsData(isLoading = true)) }
                    .catch {
                        emit(
                            RequestsData(
                                isLoading = false,
                                errorMessage = "No se pudieron cargar las solicitudes. Intenta de nuevo."
                            )
                        )
                    }
            }
        }

    val uiState: StateFlow<ParticipationRequestsUiState> = combine(
        dataFlow,
        busyRequestIds,
        busyActivityIds,
        feedback
    ) { data, busyReq, busyAct, currentFeedback ->
        ParticipationRequestsUiState(
            isLoading = data.isLoading,
            errorMessage = data.errorMessage,
            receivedRequests = data.received,
            sentRequests = data.sent,
            availableActivities = data.available,
            busyRequestIds = busyReq,
            busyActivityIds = busyAct,
            feedback = currentFeedback
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ParticipationRequestsUiState())

    fun setCurrentUser(userId: Int?) {
        if (currentUserId.value != userId) {
            currentUserId.value = userId
            feedback.value = null
            busyRequestIds.value = emptySet()
            busyActivityIds.value = emptySet()
        }
        if (userId != null) clockMillis.value = System.currentTimeMillis()
    }

    fun refreshAvailableClock() {
        clockMillis.value = System.currentTimeMillis()
    }

    fun retry() {
        clockMillis.value = System.currentTimeMillis()
        reloadTrigger.value++
    }

    fun clearFeedback() {
        feedback.value = null
    }

    fun requestParticipation(activityId: Int) {
        val userId = currentUserId.value ?: return
        runAction(userId, busyActivityIds, activityId, "No se pudo enviar la solicitud.") {
            activityRepository.requestParticipation(activityId, userId)
        }
    }

    fun updateRequestStatus(requestId: Int, status: ParticipationStatus) {
        val userId = currentUserId.value ?: return
        runAction(userId, busyRequestIds, requestId, "No se pudo actualizar la solicitud.") {
            activityRepository.updateRequestStatus(requestId, userId, status)
        }
    }

    private fun runAction(
        accountId: Int,
        busy: MutableStateFlow<Set<Int>>,
        id: Int,
        errorMessage: String,
        block: suspend () -> RequestFeedback
    ) {
        if (id in busy.value) return
        busy.update { it + id }
        viewModelScope.launch {
            try {
                val result = mutex.withLock { block() }
                // Solo mostramos el aviso si sigue activa la misma cuenta que inició la acción.
                if (currentUserId.value == accountId) {
                    feedback.value = result
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (currentUserId.value == accountId) {
                    feedback.value = RequestFeedback(
                        "$errorMessage Se muestra el estado real guardado.",
                        isError = true
                    )
                }
            } finally {
                busy.update { it - id }
            }
        }
    }
}
