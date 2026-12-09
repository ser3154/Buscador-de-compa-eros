package servando.contreras.buscadordecompaerosdeactividades.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import servando.contreras.buscadordecompaerosdeactividades.components.*
import servando.contreras.buscadordecompaerosdeactividades.data.initialsOf
import servando.contreras.buscadordecompaerosdeactividades.domain.model.AvailableActivity
import servando.contreras.buscadordecompaerosdeactividades.domain.model.ParticipationRequest
import servando.contreras.buscadordecompaerosdeactividades.domain.model.ParticipationStatus
import servando.contreras.buscadordecompaerosdeactividades.domain.model.RequestFeedback

@Composable
fun ParticipationRequestsScreen(
    receivedRequests: List<ParticipationRequest>,
    sentRequests: List<ParticipationRequest>,
    availableActivities: List<AvailableActivity>,
    busyRequestIds: Set<Int>,
    busyActivityIds: Set<Int>,
    feedback: RequestFeedback?,
    onDismissFeedback: () -> Unit,
    onRequestParticipation: (Int) -> Unit,
    onUpdateStatus: (Int, ParticipationStatus) -> Unit,
    onOpenActivity: (Int) -> Unit,
    onExplore: () -> Unit,
    onBack: () -> Unit,
    onOpenCalendar: () -> Unit = onBack,
    isLoading: Boolean = false,
    errorMessage: String? = null,
    onRetry: () -> Unit = {}
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var rejectingRequestId by rememberSaveable { mutableStateOf<Int?>(null) }
    val pendingReject = remember(rejectingRequestId, receivedRequests) {
        rejectingRequestId?.let { id ->
            receivedRequests.firstOrNull {
                it.requestId == id && it.status == ParticipationStatus.PENDING
            }
        }
    }
    // Si la solicitud desapareció o cambió de estado mientras el diálogo estaba abierto, lo cerramos.
    LaunchedEffect(rejectingRequestId, pendingReject) {
        if (rejectingRequestId != null && pendingReject == null) {
            rejectingRequestId = null
        }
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
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                }
            }

            item(key = "tabs") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    RequestsTabButton("Recibidas (${receivedRequests.size})", selectedTab == 0, { selectedTab = 0 }, Modifier.weight(1f))
                    RequestsTabButton("Enviadas (${sentRequests.size})", selectedTab == 1, { selectedTab = 1 }, Modifier.weight(1f))
                }
            }

            if (feedback != null) {
                item(key = "feedback") {
                    FeedbackBanner(feedback, onDismissFeedback)
                }
            }

            if (errorMessage != null) {
                item(key = "error") {
                    PlanningCard {
                        Text(errorMessage, color = MaterialTheme.colorScheme.error, fontSize = 16.sp)
                        PlanningAction("Reintentar", onRetry, outlined = true)
                    }
                }
            } else if (isLoading) {
                item(key = "loading") {
                    Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = PlanningColors.primary)
                    }
                }
            } else if (selectedTab == 0) {
                item(key = "received-title") {
                    SectionTitle("Solicitudes para tus actividades")
                }
                if (receivedRequests.isEmpty()) {
                    item(key = "received-empty") {
                        EmptyStateCard("No tienes solicitudes recibidas", "Las solicitudes para tus actividades aparecerán aquí.")
                    }
                } else {
                    items(receivedRequests, key = { "rec-${it.requestId}" }) { request ->
                        ReceivedRequestCard(
                            request = request,
                            isBusy = request.requestId in busyRequestIds,
                            onUpdateStatus = onUpdateStatus,
                            onStartReject = { rejectingRequestId = it },
                            onOpenActivity = onOpenActivity
                        )
                    }
                }
            } else {
                item(key = "sent-title") {
                    SectionTitle("Tus solicitudes enviadas")
                }
                if (sentRequests.isEmpty()) {
                    item(key = "sent-empty") {
                        EmptyStateCard("Aún no has enviado solicitudes", "Elige una actividad abajo para unirte.")
                    }
                } else {
                    items(sentRequests, key = { "sent-${it.requestId}" }) { request ->
                        SentRequestCard(request = request, onOpenActivity = onOpenActivity)
                    }
                }

                item(key = "available-header") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HorizontalDivider(color = PlanningColors.border)
                        SectionTitle("Actividades disponibles")
                        Text("Actividades a las que puedes unirte.", color = PlanningColors.muted, fontSize = 16.sp)
                    }
                }

                if (availableActivities.isEmpty()) {
                    item(key = "available-empty") {
                        EmptyStateCard(
                            title = "No hay actividades disponibles para solicitar",
                            message = "No hay actividades futuras de otras personas.",
                            actionLabel = "Explorar actividades",
                            onAction = onExplore
                        )
                    }
                } else {
                    items(availableActivities, key = { "avail-${it.activityId}" }) { activity ->
                        AvailableActivityCard(
                            activity = activity,
                            isBusy = activity.activityId in busyActivityIds,
                            onRequestParticipation = onRequestParticipation,
                            onOpenActivity = onOpenActivity
                        )
                    }
                }
            }

            item(key = "footer") {
                Column {
                    PlanningAction("Volver al calendario", onOpenCalendar, outlined = true)
                    Spacer(Modifier.height(24.dp))
                }
            }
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
private fun ReceivedRequestCard(
    request: ParticipationRequest,
    isBusy: Boolean,
    onUpdateStatus: (Int, ParticipationStatus) -> Unit,
    onStartReject: (Int) -> Unit,
    onOpenActivity: (Int) -> Unit
) {
    val isFull = request.occupiedSpots >= request.maxParticipants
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

        when (request.status) {
            ParticipationStatus.PENDING -> {
                PlanningAction(
                    label = when {
                        isBusy -> "Guardando..."
                        isFull -> "Cupo completo"
                        else -> "Aceptar"
                    },
                    onClick = { onUpdateStatus(request.requestId, ParticipationStatus.ACCEPTED) },
                    primary = true,
                    enabled = !isBusy && !isFull
                )
                PlanningAction(
                    label = "Rechazar",
                    onClick = { onStartReject(request.requestId) },
                    outlined = true,
                    enabled = !isBusy
                )
            }
            ParticipationStatus.ACCEPTED, ParticipationStatus.REJECTED -> {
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
                    onClick = { onUpdateStatus(request.requestId, ParticipationStatus.PENDING) },
                    outlined = true,
                    enabled = !isBusy
                )
            }
            ParticipationStatus.UNKNOWN -> {
                Text(
                    "Esta solicitud tiene un estado desconocido y requiere revisión.",
                    color = PlanningColors.muted,
                    fontSize = 15.sp
                )
            }
        }

        PlanningAction("Ver actividad", { onOpenActivity(request.activityId) })
    }
}

@Composable
private fun SentRequestCard(
    request: ParticipationRequest,
    onOpenActivity: (Int) -> Unit
) {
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
                ParticipationStatus.UNKNOWN -> "Esta solicitud requiere revisión."
            },
            color = PlanningColors.muted,
            fontSize = 15.sp
        )
        PlanningAction("Ver actividad", { onOpenActivity(request.activityId) })
    }
}

@Composable
private fun AvailableActivityCard(
    activity: AvailableActivity,
    isBusy: Boolean,
    onRequestParticipation: (Int) -> Unit,
    onOpenActivity: (Int) -> Unit
) {
    val isFull = activity.occupiedSpots >= activity.maxParticipants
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
            label = when {
                isBusy -> if (activity.requiresApproval) "Enviando solicitud..." else "Uniéndote..."
                isFull -> "Cupo completo"
                activity.requiresApproval -> "Solicitar participación"
                else -> "Unirme"
            },
            onClick = { onRequestParticipation(activity.activityId) },
            primary = true,
            enabled = !isBusy && !isFull
        )
        PlanningAction("Ver actividad", { onOpenActivity(activity.activityId) }, outlined = true)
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
        ParticipationStatus.UNKNOWN -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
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
                ParticipationRequest(1, 10, "Caminata por el parque", "Vie 4 dic 2026 · 10:00", "Entrada principal", "Ana García", 1, 8, "Luis Pérez", "luisp", ParticipationStatus.PENDING)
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
