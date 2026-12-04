package servando.contreras.buscadordecompaerosdeactividades.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.*
import servando.contreras.buscadordecompaerosdeactividades.componenets.*
import servando.contreras.buscadordecompaerosdeactividades.data.initialsOf
import servando.contreras.buscadordecompaerosdeactividades.data.local.*
import servando.contreras.buscadordecompaerosdeactividades.viewmodel.*

@Composable
fun ParticipationRequestsScreen(
    receivedRequests: List<ParticipationRequestUi>, sentRequests: List<ParticipationRequestUi>, availableActivities: List<AvailableActivityUi>,
    busyRequestIds: Set<Int>, busyActivityIds: Set<Int>, feedback: RequestFeedback?, onDismissFeedback: () -> Unit,
    onRequestParticipation: (Int) -> Unit, onUpdateStatus: (Int, ParticipationStatus) -> Unit,
    onOpenActivity: (Int) -> Unit, onExplore: () -> Unit, onBack: () -> Unit
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var rejectingId by rememberSaveable { mutableStateOf<Int?>(null) }
    val rejectTarget = remember(rejectingId, receivedRequests) { rejectingId?.let { id -> receivedRequests.firstOrNull { it.requestId == id } } }

    Scaffold(
        containerColor = PlanningColors.background, contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { Column(Modifier.statusBarsPadding()) { PlanningHeader("Solicitudes de participación", onBack) } }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Gestiona tus solicitudes", color = PlanningColors.ink, fontSize = 25.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold)
            Text("Acepta solicitudes o únete a nuevas actividades.", color = PlanningColors.muted, fontSize = 13.sp, lineHeight = 19.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TabPill("Recibidas (${receivedRequests.size})", tab == 0, { tab = 0 }, Modifier.weight(1f))
                TabPill("Enviadas (${sentRequests.size})", tab == 1, { tab = 1 }, Modifier.weight(1f))
            }
            feedback?.let { fb ->
                val bg = if (fb.isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer
                val fg = if (fb.isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer
                Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = bg) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(fb.message, color = fg, fontSize = 13.sp, lineHeight = 19.sp, fontWeight = FontWeight.Medium)
                        TextButton(onDismissFeedback, Modifier.align(Alignment.End), colors = ButtonDefaults.textButtonColors(contentColor = fg)) { Text("Entendido") }
                    }
                }
            }
            if (tab == 0) {
                Text("Solicitudes para tus actividades", color = PlanningColors.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                if (receivedRequests.isEmpty()) EmptyCard("No tienes solicitudes recibidas", "Las solicitudes para tus actividades aparecerán aquí.")
                else receivedRequests.forEach { req ->
                    val busy = req.requestId in busyRequestIds
                    PlanningCard {
                        ActivityInfo(req.dateTimeLabel, req.title, req.place, req.occupiedSpots, req.maxParticipants)
                        HorizontalDivider(color = PlanningColors.border)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.size(40.dp).background(PlanningColors.soft, CircleShape), contentAlignment = Alignment.Center) { Text(initialsOf(req.requesterName).ifEmpty { "?" }, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer) }
                            Column(Modifier.weight(1f)) {
                                Text(req.requesterName, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = PlanningColors.ink)
                                if (req.requesterNickname.isNotBlank()) Text("@${req.requesterNickname}", fontSize = 12.sp, color = PlanningColors.muted)
                            }
                        }
                        StatusBadge(req.status)
                        if (req.status == ParticipationStatus.PENDING) {
                            PlanningAction(if (busy) "Guardando..." else "Aceptar", { if (!busy) onUpdateStatus(req.requestId, ParticipationStatus.ACCEPTED) }, primary = true)
                            PlanningAction("Rechazar", { if (!busy) rejectingId = req.requestId }, outlined = true)
                        } else {
                            Text(if (req.status == ParticipationStatus.ACCEPTED) "Se ocupó un lugar y se agregó a su calendario." else "Solicitud rechazada. El cupo no cambió.", color = PlanningColors.muted, fontSize = 12.sp)
                            PlanningAction(if (busy) "Actualizando..." else "Deshacer", { if (!busy) onUpdateStatus(req.requestId, ParticipationStatus.PENDING) }, outlined = true)
                        }
                        PlanningAction("Ver actividad", { onOpenActivity(req.activityId) })
                    }
                }
            } else {
                Text("Tus solicitudes enviadas", color = PlanningColors.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                if (sentRequests.isEmpty()) EmptyCard("Aún no has enviado solicitudes", "Elige una actividad abajo para unirte.")
                else sentRequests.forEach { req -> PlanningCard {
                    ActivityInfo(req.dateTimeLabel, req.title, req.place, req.occupiedSpots, req.maxParticipants, req.organizerName)
                    StatusBadge(req.status)
                    Text(when (req.status) { ParticipationStatus.PENDING -> "El organizador revisará tu solicitud."; ParticipationStatus.ACCEPTED -> "Tu participación fue aceptada y ya aparece en tu calendario."; ParticipationStatus.REJECTED -> "El organizador rechazó esta solicitud." }, color = PlanningColors.muted, fontSize = 12.sp)
                    PlanningAction("Ver actividad", { onOpenActivity(req.activityId) })
                } }
                HorizontalDivider(color = PlanningColors.border)
                Text("Actividades disponibles", color = PlanningColors.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("Actividades a las que puedes unirte.", color = PlanningColors.muted, fontSize = 13.sp)
                if (availableActivities.isEmpty()) EmptyCard("No hay actividades disponibles para solicitar", "No hay actividades futuras de otras personas.", "Explorar actividades", onExplore)
                else availableActivities.forEach { act ->
                    val busy = act.activityId in busyActivityIds
                    PlanningCard {
                        ActivityInfo("${act.category} · ${act.dateTimeLabel}", act.title, if (act.distance.isNotBlank()) "${act.place} · ${act.distance}" else act.place, act.occupiedSpots, act.maxParticipants, act.organizerName)
                        PlanningAction(if (busy) "Enviando solicitud..." else "Solicitar participación", { if (!busy) onRequestParticipation(act.activityId) }, primary = true)
                        PlanningAction("Ver actividad", { onOpenActivity(act.activityId) }, outlined = true)
                    }
                }
            }
            PlanningAction("Volver al calendario", onBack, outlined = true)
            Spacer(Modifier.height(24.dp))
        }
    }
    rejectTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { rejectingId = null }, title = { Text("Rechazar solicitud") },
            text = { Text("¿Deseas rechazar la solicitud de ${target.requesterName} para la actividad «${target.title}»?") },
            confirmButton = { TextButton({ val id = target.requestId; rejectingId = null; onUpdateStatus(id, ParticipationStatus.REJECTED) }) { Text("Rechazar") } },
            dismissButton = { TextButton({ rejectingId = null }) { Text("Cancelar") } }
        )
    }
}

@Composable private fun EmptyCard(title: String, msg: String, btn: String? = null, onBtn: (() -> Unit)? = null) = PlanningCard {
    Text(title, color = PlanningColors.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    Text(msg, color = PlanningColors.muted, fontSize = 13.sp, lineHeight = 19.sp)
    if (btn != null && onBtn != null) PlanningAction(btn, onBtn)
}

@Composable private fun ActivityInfo(header: String, title: String, place: String, occ: Int, max: Int, org: String? = null) {
    val rem = (max - occ).coerceAtLeast(0)
    val cap = if (rem == 0) "$occ de $max lugares ocupados · Cupo completo" else "$occ de $max lugares ocupados · $rem ${if (rem == 1) "lugar disponible" else "lugares disponibles"}"
    Text(header, color = PlanningColors.teal, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    Text(title, color = PlanningColors.ink, fontSize = 17.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold)
    Text(place, color = PlanningColors.muted, fontSize = 12.sp)
    if (org != null) Text("Organiza: $org", color = PlanningColors.muted, fontSize = 12.sp)
    PlanningBadge(cap)
}

@Composable private fun TabPill(label: String, sel: Boolean, onClick: () -> Unit, modifier: Modifier) {
    Surface(onClick, modifier.heightIn(min = 48.dp), shape = RoundedCornerShape(12.dp), color = if (sel) PlanningColors.primary else MaterialTheme.colorScheme.surface, border = if (sel) null else BorderStroke(1.dp, PlanningColors.border)) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
            Text(label, color = if (sel) MaterialTheme.colorScheme.onPrimary else PlanningColors.ink, fontSize = 13.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, textAlign = TextAlign.Center)
        }
    }
}

@Composable private fun StatusBadge(status: ParticipationStatus) {
    val (bg, fg) = when (status) {
        ParticipationStatus.PENDING -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        ParticipationStatus.ACCEPTED -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        ParticipationStatus.REJECTED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }
    Surface(shape = RoundedCornerShape(16.dp), color = bg) { Text("Estado: ${status.label}", Modifier.padding(horizontal = 12.dp, vertical = 6.dp), color = fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
}

@Preview(showBackground = true, widthDp = 402, heightDp = 874)
@Composable private fun ParticipationRequestsPreview() = servando.contreras.buscadordecompaerosdeactividades.ui.theme.BuscadorDeCompañerosDeActividadesTheme {
    ParticipationRequestsScreen(listOf(ParticipationRequestUi(1, 10, "Caminata", "Vie 4 dic · 10:00", "Parque", "Ana", 1, 8, "Luis", "luisp", ParticipationStatus.PENDING)), emptyList(), emptyList(), emptySet(), emptySet(), null, {}, {}, { _, _ -> }, {}, {}, {})
}
