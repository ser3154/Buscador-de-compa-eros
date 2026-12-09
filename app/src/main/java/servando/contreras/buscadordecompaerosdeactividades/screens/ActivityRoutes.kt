package servando.contreras.buscadordecompaerosdeactividades.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import servando.contreras.buscadordecompaerosdeactividades.viewmodel.ActivityViewModel
import servando.contreras.buscadordecompaerosdeactividades.viewmodel.CalendarUiState
import servando.contreras.buscadordecompaerosdeactividades.viewmodel.CalendarViewModel
import servando.contreras.buscadordecompaerosdeactividades.viewmodel.ParticipationRequestsViewModel
import servando.contreras.buscadordecompaerosdeactividades.viewmodel.SesionViewModel

/*
 * Rutas de actividades. Cada "Route" toma sus ViewModels y se los conecta a la pantalla.
 * SesionViewModel dice quién tiene la sesión abierta; cada flujo usa su propio ViewModel.
 */

@Composable
fun ExploreRoute(
    onNewActivity: () -> Unit,
    onOpenActivity: (Int) -> Unit,
    sesionViewModel: SesionViewModel = viewModel(factory = SesionViewModel.Factory)
) {
    // Explorar muestra las públicas y también las privadas que creaste tú.
    val activityViewModel = activityViewModelDelUsuario()
    LaunchedEffect(Unit) { activityViewModel.refreshAvailableClock() }
    val activities by activityViewModel.activities.collectAsStateWithLifecycle()
    val perfil by sesionViewModel.perfil.collectAsStateWithLifecycle()
    val usuario by sesionViewModel.usuario.collectAsStateWithLifecycle()
    ExploreScreen(
        activities = activities,
        userName = perfil?.fullName ?: usuario?.fullName.orEmpty(),
        onNewActivity = onNewActivity,
        onActivityClick = onOpenActivity,
        city = perfil?.city.orEmpty()
    )
}

@Composable
fun NewActivityRoute(
    onBack: () -> Unit,
    onPublished: () -> Unit,
    activityViewModel: ActivityViewModel = viewModel(),
    sesionViewModel: SesionViewModel = viewModel(factory = SesionViewModel.Factory)
) {
    val usuario by sesionViewModel.usuario.collectAsStateWithLifecycle()
    val isCreating by activityViewModel.isCreating.collectAsStateWithLifecycle()
    val createError by activityViewModel.createError.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { activityViewModel.clearCreateError() }
    NewActivityScreen(
        onBack = onBack,
        isPublishing = isCreating,
        publishError = createError,
        onPublish = { datos ->
            activityViewModel.create(
                datos,
                organizer = usuario?.fullName ?: "Yo",
                creatorId = usuario?.id,
                onDone = onPublished
            )
        }
    )
}

@Composable
fun CalendarRoute(
    onBack: () -> Unit,
    onExplore: () -> Unit,
    onOpenActivity: (Int) -> Unit,
    onRequests: () -> Unit,
    calendarViewModel: CalendarViewModel = viewModel(),
    sesionViewModel: SesionViewModel = viewModel(factory = SesionViewModel.Factory)
) {
    val usuario by sesionViewModel.usuario.collectAsStateWithLifecycle()
    LaunchedEffect(usuario?.id) { calendarViewModel.setCurrentUser(usuario?.id) }
    val state by calendarViewModel.uiState.collectAsStateWithLifecycle()
    val activities = (state as? CalendarUiState.Content)?.activities.orEmpty()
    CalendarScreen(
        activities = activities,
        onBack = onBack,
        onExplore = onExplore,
        onOpenActivity = onOpenActivity,
        onRequests = onRequests,
        isLoading = state is CalendarUiState.Loading,
        errorMessage = (state as? CalendarUiState.Error)?.message,
        onRetry = calendarViewModel::retry
    )
}

@Composable
fun ParticipationRequestsRoute(
    onOpenActivity: (Int) -> Unit,
    onExplore: () -> Unit,
    onBack: () -> Unit,
    onOpenCalendar: () -> Unit = onBack,
    requestsViewModel: ParticipationRequestsViewModel = viewModel(),
    sesionViewModel: SesionViewModel = viewModel(factory = SesionViewModel.Factory)
) {
    val usuario by sesionViewModel.usuario.collectAsStateWithLifecycle()
    LaunchedEffect(usuario?.id) { requestsViewModel.setCurrentUser(usuario?.id) }
    LaunchedEffect(Unit) { requestsViewModel.refreshAvailableClock() }
    val state by requestsViewModel.uiState.collectAsStateWithLifecycle()
    ParticipationRequestsScreen(
        receivedRequests = state.receivedRequests,
        sentRequests = state.sentRequests,
        availableActivities = state.availableActivities,
        busyRequestIds = state.busyRequestIds,
        busyActivityIds = state.busyActivityIds,
        feedback = state.feedback,
        onDismissFeedback = requestsViewModel::clearFeedback,
        onRequestParticipation = requestsViewModel::requestParticipation,
        onUpdateStatus = requestsViewModel::updateRequestStatus,
        onOpenActivity = onOpenActivity,
        onExplore = onExplore,
        onBack = onBack,
        onOpenCalendar = onOpenCalendar,
        isLoading = state.isLoading,
        errorMessage = state.errorMessage,
        onRetry = requestsViewModel::retry
    )
}

@Composable
fun ActivityDetailRoute(
    activityId: Int,
    onBack: () -> Unit,
    onDeleted: () -> Unit,
    activityViewModel: ActivityViewModel = viewModel(),
    sesionViewModel: SesionViewModel = viewModel(factory = SesionViewModel.Factory)
) {
    val usuario by sesionViewModel.usuario.collectAsStateWithLifecycle()
    val activity by remember(activityId, usuario?.id) {
        activityViewModel.detail(activityId, usuario?.id)
    }.collectAsStateWithLifecycle(initialValue = null)
    val editState by activityViewModel.editState.collectAsStateWithLifecycle()
    ActivityDetailScreen(
        editState = editState,
        onResetEdit = activityViewModel::resetEditState,
        activity = activity,
        onBack = onBack,
        onJoin = { usuario?.let { activityViewModel.join(activityId, it.id, it.fullName) } },
        onLeave = { usuario?.let { activityViewModel.leave(activityId, it.id) } },
        onEdit = { title, description, place, point ->
            activityViewModel.edit(activityId, usuario?.id, title, description, place, point)
        },
        onDelete = { usuario?.let { activityViewModel.delete(activityId, it.id, onDeleted) } }
    )
}

/** ActivityViewModel ya sabe de quién tiene la sesión. */
@Composable
private fun activityViewModelDelUsuario(
    activityViewModel: ActivityViewModel = viewModel(),
    sesionViewModel: SesionViewModel = viewModel(factory = SesionViewModel.Factory)
): ActivityViewModel {
    val usuario by sesionViewModel.usuario.collectAsStateWithLifecycle()
    LaunchedEffect(usuario?.id) { activityViewModel.setCurrentUser(usuario?.id) }
    return activityViewModel
}
