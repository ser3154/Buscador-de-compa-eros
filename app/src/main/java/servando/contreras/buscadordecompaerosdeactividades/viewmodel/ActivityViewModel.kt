package servando.contreras.buscadordecompaerosdeactividades.viewmodel

import android.app.Application
import androidx.lifecycle.*
import androidx.room.withTransaction
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.*
import servando.contreras.buscadordecompaerosdeactividades.data.*
import servando.contreras.buscadordecompaerosdeactividades.data.local.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale


data class CalendarActivityUi(val activityId: Int, val title: String, val date: LocalDate, val time: String, val dateTimeMillis: Long, val place: String, val distance: String, val isOrganizer: Boolean)
data class ParticipationRequestUi(val requestId: Int, val activityId: Int, val title: String, val dateTimeLabel: String, val place: String, val organizerName: String, val occupiedSpots: Int, val maxParticipants: Int, val requesterName: String, val requesterNickname: String, val status: ParticipationStatus)
data class AvailableActivityUi(val activityId: Int, val title: String, val category: String, val dateTimeLabel: String, val place: String, val distance: String, val organizerName: String, val occupiedSpots: Int, val maxParticipants: Int)

private val esLocale = Locale.forLanguageTag("es-MX")
private val dateFmt = DateTimeFormatter.ofPattern("EEE d MMM yyyy", esLocale)
private val timeFmt = DateTimeFormatter.ofPattern("HH:mm", esLocale)
private fun toLocal(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDateTime()
private fun dateTimeText(ms: Long) = toLocal(ms).let { "${it.format(dateFmt).replaceFirstChar { c -> c.titlecase(esLocale) }} · ${it.format(timeFmt)}" }

@OptIn(ExperimentalCoroutinesApi::class)
class ActivityViewModel(app: Application) : AndroidViewModel(app) {
    private val db = AppDatabase.get(app)
    private val dao = db.activityDao()
    private val requestDao = db.participationRequestDao()
    private val mutex = Mutex()
    private val currentUserId = MutableStateFlow<Int?>(null)
    private val clockMillis = MutableStateFlow(System.currentTimeMillis())
    private val _busyRequestIds = MutableStateFlow<Set<Int>>(emptySet())
    private val _busyActivityIds = MutableStateFlow<Set<Int>>(emptySet())
    private val _requestFeedback = MutableStateFlow<RequestFeedback?>(null)
    val busyRequestIds: StateFlow<Set<Int>> = _busyRequestIds.asStateFlow()
    val busyActivityIds: StateFlow<Set<Int>> = _busyActivityIds.asStateFlow()
    val requestFeedback: StateFlow<RequestFeedback?> = _requestFeedback.asStateFlow()
    val activities: StateFlow<List<ActivityItem>> = dao.observeAll().map { l -> l.map { it.toItem() } }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val calendarActivities = forUser { id -> requestDao.observeCalendarActivities(id).map { l -> l.map { r -> val dt = toLocal(r.dateTimeMillis); CalendarActivityUi(r.activityId, r.title, dt.toLocalDate(), dt.format(timeFmt), r.dateTimeMillis, r.place, r.distance, r.isOrganizer) } } }
    val receivedRequests = forUser { id -> requestDao.observeReceivedRequests(id).map { l -> l.map { it.toUi() } } }
    val sentRequests = forUser { id -> requestDao.observeSentRequests(id).map { l -> l.map { it.toUi() } } }
    val availableActivities = combine(currentUserId, clockMillis) { u, now -> u to now }
        .flatMapLatest { (u, now) -> if (u == null) flowOf(emptyList()) else requestDao.observeAvailableActivities(u, now).map { l -> l.map { AvailableActivityUi(it.activityId, it.title, it.category, dateTimeText(it.dateTimeMillis), it.place, it.distance, it.organizerName, parseConfirmedParticipants(it.confirmed).size, it.maxParticipants) } } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init { viewModelScope.launch { if (dao.count() == 0) dao.insertAll(SeedData.activities) } }

    private fun <T> forUser(q: (Int) -> Flow<List<T>>) = currentUserId.flatMapLatest { if (it == null) flowOf(emptyList()) else q(it) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    private fun RequestRow.toUi() = ParticipationRequestUi(requestId, activityId, title, dateTimeText(dateTimeMillis), place, organizerName, parseConfirmedParticipants(confirmed).size, maxParticipants, fullName, nickname, status)

    fun setCurrentUser(userId: Int?) {
        if (currentUserId.value != userId) { currentUserId.value = userId; _requestFeedback.value = null; _busyRequestIds.value = emptySet(); _busyActivityIds.value = emptySet() }
        if (userId != null) clockMillis.value = System.currentTimeMillis()
    }
    fun refreshAvailableClock() { clockMillis.value = System.currentTimeMillis() }
    fun clearFeedback() { _requestFeedback.value = null }
    fun activity(id: Int): Flow<ActivityItem?> = dao.observeById(id).map { it?.toItem() }

    fun detail(id: Int, userId: Int?): Flow<ActivityItem?> =
        combine(dao.observeById(id), requestDao.observeStatus(id, userId)) { activity, status ->
            activity?.toItem()?.copy(participation = when {
                userId != null && activity.creatorId == userId -> ParticipationState.CREATOR
                status == "ACCEPTED" -> ParticipationState.PARTICIPANT
                status == "PENDING" -> ParticipationState.PENDING
                else -> ParticipationState.VISITOR
            })
        }

    fun join(id: Int, userId: Int, userName: String) {
        viewModelScope.launch {
            db.withTransaction {
                val activity = requestDao.findActivityById(id) ?: return@withTransaction
                if (activity.creatorId == userId) return@withTransaction
                val confirmed = parseConfirmedParticipants(activity.confirmed)
                if (confirmed.size >= activity.maxParticipants) return@withTransaction
                val existing = requestDao.findByActivityAndRequester(id, userId)
                if (existing != null) {
                    if (existing.status != "REJECTED") return@withTransaction
                    requestDao.deleteRequest(existing.id)
                }
                val status = if (activity.requiresApproval) ParticipationStatus.PENDING else ParticipationStatus.ACCEPTED
                requestDao.insertIgnore(ParticipationRequestEntity(activityId = id, requesterId = userId, status = status.name))
                if (status == ParticipationStatus.ACCEPTED) {
                    requestDao.updateActivityConfirmed(id, (confirmed + userName.trim()).joinToString("|"))
                }
            }
        }
    }

    fun leave(id: Int, userId: Int) {
        viewModelScope.launch {
            db.withTransaction {
                val request = requestDao.findByActivityAndRequester(id, userId) ?: return@withTransaction
                if (request.status == "ACCEPTED") {
                    val activity = requestDao.findActivityById(id) ?: return@withTransaction
                    val names = parseConfirmedParticipants(activity.confirmed).toMutableList()
                    val name = requestDao.findUserName(userId)?.trim()
                    val index = names.indexOfLast { it == name }
                    if (index >= 0) names.removeAt(index)
                    requestDao.updateActivityConfirmed(id, names.joinToString("|"))
                }
                requestDao.deleteRequest(request.id)
            }
        }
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

    fun create(title: String, category: String, description: String, dateTime: LocalDateTime, place: String, organizer: String, creatorId: Int?, onDone: () -> Unit) {
        viewModelScope.launch {
            dao.insert(ActivityEntity(title = title, category = category, description = description, dateTimeMillis = dateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), place = place, organizerName = organizer, confirmed = organizer, participation = ParticipationState.CREATOR.name, creatorId = creatorId))
            onDone()
        }
    }

    fun requestParticipation(activityId: Int) { currentUserId.value?.let { u -> runAction(_busyActivityIds, activityId, "No se pudo enviar la solicitud.") { requestDao.requestParticipation(activityId, u) } } }
    fun updateRequestStatus(requestId: Int, status: ParticipationStatus) { currentUserId.value?.let { u -> runAction(_busyRequestIds, requestId, "No se pudo actualizar la solicitud.") { requestDao.changeStatus(requestId, u, status) } } }

    private fun runAction(busy: MutableStateFlow<Set<Int>>, id: Int, err: String, block: suspend () -> RequestFeedback) {
        if (id in busy.value) return
        busy.update { it + id }
        viewModelScope.launch {
            try { _requestFeedback.value = mutex.withLock { block() } }
            catch (_: Exception) { _requestFeedback.value = RequestFeedback("$err Se muestra el estado real guardado.", true) }
            finally { busy.update { it - id } }
        }
    }
}

