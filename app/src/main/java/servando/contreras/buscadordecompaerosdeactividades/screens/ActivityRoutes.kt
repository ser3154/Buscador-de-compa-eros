package servando.contreras.buscadordecompaerosdeactividades.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import servando.contreras.buscadordecompaerosdeactividades.viewmodel.ActivityViewModel
import servando.contreras.buscadordecompaerosdeactividades.viewmodel.SesionViewModel

/*
 * Rutas de actividades. Cada "Route" toma sus ViewModels y se los conecta a la pantalla.
 * SesionViewModel dice quién tiene la sesión abierta; ActivityViewModel maneja las actividades.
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
        city = perfil?.city.orEmpty(),
        photoUri = perfil?.photoUri ?: usuario?.photoUri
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
    NewActivityScreen(
        onBack = onBack,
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
    onRequests: () -> Unit
) {
    val activityViewModel = activityViewModelDelUsuario()
    val calendarActivities by activityViewModel.calendarActivities.collectAsStateWithLifecycle()
    CalendarScreen(
        activities = calendarActivities,
        onBack = onBack,
        onExplore = onExplore,
        onOpenActivity = onOpenActivity,
        onRequests = onRequests
    )
}

@Composable
fun ParticipationRequestsRoute(
    onOpenActivity: (Int) -> Unit,
    onExplore: () -> Unit,
    onBack: () -> Unit
) {
    val activityViewModel = activityViewModelDelUsuario()
    val received by activityViewModel.receivedRequests.collectAsStateWithLifecycle()
    val sent by activityViewModel.sentRequests.collectAsStateWithLifecycle()
    val available by activityViewModel.availableActivities.collectAsStateWithLifecycle()
    val busyRequests by activityViewModel.busyRequestIds.collectAsStateWithLifecycle()
    val busyActivities by activityViewModel.busyActivityIds.collectAsStateWithLifecycle()
    val feedback by activityViewModel.requestFeedback.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { activityViewModel.refreshAvailableClock() }
    ParticipationRequestsScreen(
        receivedRequests = received,
        sentRequests = sent,
        availableActivities = available,
        busyRequestIds = busyRequests,
        busyActivityIds = busyActivities,
        feedback = feedback,
        onDismissFeedback = activityViewModel::clearFeedback,
        onRequestParticipation = activityViewModel::requestParticipation,
        onUpdateStatus = activityViewModel::updateRequestStatus,
        onOpenActivity = onOpenActivity,
        onExplore = onExplore,
        onBack = onBack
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

/** ActivityViewModel ya avisado de quién tiene la sesión (lo necesitan el calendario y las solicitudes). */
@Composable
private fun activityViewModelDelUsuario(
    activityViewModel: ActivityViewModel = viewModel(),
    sesionViewModel: SesionViewModel = viewModel(factory = SesionViewModel.Factory)
): ActivityViewModel {
    val usuario by sesionViewModel.usuario.collectAsStateWithLifecycle()
    LaunchedEffect(usuario?.id) { activityViewModel.setCurrentUser(usuario?.id) }
    return activityViewModel
}
