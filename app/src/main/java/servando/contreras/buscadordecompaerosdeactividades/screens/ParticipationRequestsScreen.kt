package servando.contreras.buscadordecompaerosdeactividades.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import servando.contreras.buscadordecompaerosdeactividades.componenets.*
import servando.contreras.buscadordecompaerosdeactividades.data.initialsOf
import servando.contreras.buscadordecompaerosdeactividades.data.local.ParticipationStatus
import servando.contreras.buscadordecompaerosdeactividades.data.local.RequestFeedback
import servando.contreras.buscadordecompaerosdeactividades.viewmodel.AvailableActivityUi
import servando.contreras.buscadordecompaerosdeactividades.viewmodel.ParticipationRequestUi

@Composable
fun ParticipationRequestsScreen(
    receivedRequests: List<ParticipationRequestUi>,
    sentRequests: List<ParticipationRequestUi>,
    availableActivities: List<AvailableActivityUi>,
    busyRequestIds: Set<Int>,
    busyActivityIds: Set<Int>,
    feedback: RequestFeedback?,
    onDismissFeedback: () -> Unit,
    onRequestParticipation: (Int) -> Unit,
    onUpdateStatus: (Int, ParticipationStatus) -> Unit,
    onOpenActivity: (Int) -> Unit,
    onExplore: () -> Unit,
    onBack: () -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var rejectingRequestId by rememberSaveable { mutableStateOf<Int?>(null) }
    val pendingReject = remember(rejectingRequestId, receivedRequests) {
        rejectingRequestId?.let { id -> receivedRequests.firstOrNull { it.requestId == id } }
    }

    Scaffold(
        containerColor = PlanningColors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column(Modifier.statusBarsPadding()) {
                PlanningHeader("Solicitudes de participación", onBack)
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                "Gestiona tus solicitudes",
                color = PlanningColors.ink,
                fontSize = 25.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Acepta solicitudes o únete a nuevas actividades.",
                color = PlanningColors.muted,
                fontSize = 16.sp,
                lineHeight = 23.sp
            )

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RequestsTabButton("Recibidas (${receivedRequests.size})", selectedTab == 0, { selectedTab = 0 }, Modifier.weight(1f))
                RequestsTabButton("Enviadas (${sentRequests.size})", selectedTab == 1, { selectedTab = 1 }, Modifier.weight(1f))
            }

            if (feedback != null) {
                FeedbackBanner(feedback, onDismissFeedback)
            }

            if (selectedTab == 0) {
                ReceivedRequestsSection(
                    requests = receivedRequests,
                    busyRequestIds = busyRequestIds,
                    onUpdateStatus = onUpdateStatus,
                    onStartReject = { rejectingRequestId = it },
                    onOpenActivity = onOpenActivity
                )
            } else {
                SentAndAvailableSection(
                    sentRequests = sentRequests,
                    availableActivities = availableActivities,
                    busyActivityIds = busyActivityIds,
                    onRequestParticipation = onRequestParticipation,
                    onOpenActivity = onOpenActivity,
                    onExplore = onExplore
                )
            }

            PlanningAction("Volver al calendario", onBack, outlined = true)
            Spacer(Modifier.height(24.dp))
        }
    }

    if (pendingReject != null) {
        AlertDialog(
            onDismissRequest = { rejectingRequestId = null },
            title = { Text("Rechazar solicitud") },
            text = {
                Text("¿Deseas rechazar la solicitud de ${pendingReject.requesterName} para la actividad «${pendingReject.title}»?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val requestId = pendingReject.requestId
                        rejectingRequestId = null
                        onUpdateStatus(requestId, ParticipationStatus.REJECTED)
                    }
                ) {
                    Text("Rechazar")
                }
            },
            dismissButton = {
                TextButton(onClick = { rejectingRequestId = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

private fun formatCapacity(occupiedSpots: Int, maxParticipants: Int): String {
    val remaining = (maxParticipants - occupiedSpots).coerceAtLeast(0)
    return if (remaining == 0) {
        "$occupiedSpots de $maxParticipants lugares ocupados · Cupo completo"
    } else {
        val label = if (remaining == 1) "lugar disponible" else "lugares disponibles"
        "$occupiedSpots de $maxParticipants lugares ocupados · $remaining $label"
    }
}

@Composable
private fun ReceivedRequestsSection(
    requests: List<ParticipationRequestUi>,
    busyRequestIds: Set<Int>,
    onUpdateStatus: (Int, ParticipationStatus) -> Unit,
    onStartReject: (Int) -> Unit,
    onOpenActivity: (Int) -> Unit
) {
    SectionTitle("Solicitudes para tus actividades")
    if (requests.isEmpty()) {
        EmptyStateCard("No tienes solicitudes recibidas", "Las solicitudes para tus actividades aparecerán aquí.")
        return
    }

    requests.forEach { request ->
        val isBusy = request.requestId in busyRequestIds
        PlanningCard {
            ActivitySummary(
                headerText = request.dateTimeLabel,
                title = request.title,
                place = request.place,
                occupiedSpots = request.occupiedSpots,
                maxParticipants = request.maxParticipants
            )
            HorizontalDivider(color = PlanningColors.border)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier.size(40.dp).background(PlanningColors.soft, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        initialsOf(request.requesterName).ifEmpty { "?" },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(request.requesterName, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, color = PlanningColors.ink)
                    if (request.requesterNickname.isNotBlank()) {
                        Text("@${request.requesterNickname}", fontSize = 15.sp, color = PlanningColors.muted)
                    }
                }
            }

            StatusBadge(request.status)

            if (request.status == ParticipationStatus.PENDING) {
                PlanningAction(
                    label = if (isBusy) "Guardando..." else "Aceptar",
                    onClick = { if (!isBusy) onUpdateStatus(request.requestId, ParticipationStatus.ACCEPTED) },
                    primary = true
                )
                PlanningAction(
                    label = "Rechazar",
                    onClick = { if (!isBusy) onStartReject(request.requestId) },
                    outlined = true
                )
            } else {
                Text(
                    if (request.status == ParticipationStatus.ACCEPTED) {
                        "Se ocupó un lugar y se agregó a su calendario."
                    } else {
                        "Solicitud rechazada. El cupo no cambió."
                    },
                    color = PlanningColors.muted,
                    fontSize = 15.sp
                )
                PlanningAction(
                    label = if (isBusy) "Actualizando..." else "Deshacer",
                    onClick = { if (!isBusy) onUpdateStatus(request.requestId, ParticipationStatus.PENDING) },
                    outlined = true
                )
            }

            PlanningAction("Ver actividad", { onOpenActivity(request.activityId) })
        }
    }
}

@Composable
private fun SentAndAvailableSection(
    sentRequests: List<ParticipationRequestUi>,
    availableActivities: List<AvailableActivityUi>,
    busyActivityIds: Set<Int>,
    onRequestParticipation: (Int) -> Unit,
    onOpenActivity: (Int) -> Unit,
    onExplore: () -> Unit
) {
    SectionTitle("Tus solicitudes enviadas")
    if (sentRequests.isEmpty()) {
        EmptyStateCard("Aún no has enviado solicitudes", "Elige una actividad abajo para unirte.")
    } else {
        sentRequests.forEach { request ->
            PlanningCard {
                ActivitySummary(
                    headerText = request.dateTimeLabel,
                    title = request.title,
                    place = request.place,
                    organizerName = request.organizerName,
                    occupiedSpots = request.occupiedSpots,
                    maxParticipants = request.maxParticipants
                )
                StatusBadge(request.status)
                Text(
                    when (request.status) {
                        ParticipationStatus.PENDING -> "El organizador revisará tu solicitud."
                        ParticipationStatus.ACCEPTED -> "Tu participación fue aceptada y ya aparece en tu calendario."
                        ParticipationStatus.REJECTED -> "El organizador rechazó esta solicitud."
                    },
                    color = PlanningColors.muted,
                    fontSize = 15.sp
                )
                PlanningAction("Ver actividad", { onOpenActivity(request.activityId) })
            }
        }
    }

    HorizontalDivider(color = PlanningColors.border)
    SectionTitle("Actividades disponibles")
    Text("Actividades a las que puedes unirte.", color = PlanningColors.muted, fontSize = 16.sp)

    if (availableActivities.isEmpty()) {
        EmptyStateCard(
            title = "No hay actividades disponibles para solicitar",
            message = "No hay actividades futuras de otras personas.",
            actionLabel = "Explorar actividades",
            onAction = onExplore
        )
    } else {
        availableActivities.forEach { activity ->
            val isBusy = activity.activityId in busyActivityIds
            PlanningCard {
                ActivitySummary(
                    headerText = "${activity.category} · ${activity.dateTimeLabel}",
                    title = activity.title,
                    place = if (activity.distance.isNotBlank()) "${activity.place} · ${activity.distance}" else activity.place,
                    organizerName = activity.organizerName,
                    occupiedSpots = activity.occupiedSpots,
                    maxParticipants = activity.maxParticipants
                )
                PlanningAction(
                    label = if (isBusy) "Enviando solicitud..." else "Solicitar participación",
                    onClick = { if (!isBusy) onRequestParticipation(activity.activityId) },
                    primary = true
                )
                PlanningAction("Ver actividad", { onOpenActivity(activity.activityId) }, outlined = true)
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, color = PlanningColors.ink, fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun EmptyStateCard(
    title: String,
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    PlanningCard {
        Text(title, color = PlanningColors.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(message, color = PlanningColors.muted, fontSize = 16.sp, lineHeight = 23.sp)
        if (actionLabel != null && onAction != null) {
            PlanningAction(actionLabel, onAction)
        }
    }
}

@Composable
private fun ActivitySummary(
    headerText: String,
    title: String,
    place: String,
    occupiedSpots: Int,
    maxParticipants: Int,
    organizerName: String? = null
) {
    Text(headerText, color = PlanningColors.teal, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    Text(title, color = PlanningColors.ink, fontSize = 19.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold)
    Text(place, color = PlanningColors.muted, fontSize = 15.sp)
    if (organizerName != null) {
        Text("Organiza: $organizerName", color = PlanningColors.muted, fontSize = 15.sp)
    }
    PlanningBadge(formatCapacity(occupiedSpots, maxParticipants))
}

@Composable
private fun RequestsTabButton(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) PlanningColors.primary else MaterialTheme.colorScheme.surface,
        border = if (selected) null else BorderStroke(1.dp, PlanningColors.border)
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                label,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else PlanningColors.ink,
                fontSize = 16.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun StatusBadge(status: ParticipationStatus) {
    val (containerColor, contentColor) = when (status) {
        ParticipationStatus.PENDING -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        ParticipationStatus.ACCEPTED -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        ParticipationStatus.REJECTED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }
    Surface(shape = RoundedCornerShape(16.dp), color = containerColor) {
        Text(
            "Estado: ${status.label}",
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            color = contentColor,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun FeedbackBanner(feedback: RequestFeedback, onDismiss: () -> Unit) {
    val containerColor = if (feedback.isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer
    val contentColor = if (feedback.isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer
    Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = containerColor) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(feedback.message, color = contentColor, fontSize = 16.sp, lineHeight = 23.sp, fontWeight = FontWeight.Medium)
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.End),
                colors = ButtonDefaults.textButtonColors(contentColor = contentColor)
            ) {
                Text("Entendido")
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 402, heightDp = 874)
@Composable
private fun ParticipationRequestsPreview() {
    servando.contreras.buscadordecompaerosdeactividades.ui.theme.BuscadorDeCompañerosDeActividadesTheme {
        ParticipationRequestsScreen(
            receivedRequests = listOf(
                ParticipationRequestUi(1, 10, "Caminata por el parque", "Vie 4 dic 2026 · 10:00", "Entrada principal", "Ana García", 1, 8, "Luis Pérez", "luisp", ParticipationStatus.PENDING)
            ),
            sentRequests = emptyList(),
            availableActivities = emptyList(),
            busyRequestIds = emptySet(),
            busyActivityIds = emptySet(),
            feedback = null,
            onDismissFeedback = {},
            onRequestParticipation = {},
            onUpdateStatus = { _, _ -> },
            onOpenActivity = {},
            onExplore = {},
            onBack = {}
        )
    }
}
