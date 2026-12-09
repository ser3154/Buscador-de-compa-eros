package servando.contreras.buscadordecompaerosdeactividades.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import servando.contreras.buscadordecompaerosdeactividades.R
import servando.contreras.buscadordecompaerosdeactividades.components.CategoryChip
import servando.contreras.buscadordecompaerosdeactividades.components.PlanningColors
import servando.contreras.buscadordecompaerosdeactividades.components.ProfileAvatar
import servando.contreras.buscadordecompaerosdeactividades.domain.model.Notificacion
import servando.contreras.buscadordecompaerosdeactividades.domain.model.TipoNotificacion
import servando.contreras.buscadordecompaerosdeactividades.data.initialsOf
import servando.contreras.buscadordecompaerosdeactividades.ui.theme.BuscadorDeCompañerosDeActividadesTheme
import servando.contreras.buscadordecompaerosdeactividades.utilities.grupoDeFecha
import servando.contreras.buscadordecompaerosdeactividades.utilities.tiempoRelativo
import servando.contreras.buscadordecompaerosdeactividades.viewmodel.NotificacionesViewModel
import java.time.LocalDateTime

/** Conecta el NotificacionesViewModel con la pantalla y decide qué se abre al tocar cada aviso. */
@Composable
fun NotificationsRoute(
    onOpenRequests: () -> Unit,
    onOpenActivity: (Int) -> Unit,
    onOpenStatistics: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenFriends: () -> Unit,
    viewModel: NotificacionesViewModel = viewModel(factory = NotificacionesViewModel.Factory)
) {
    val notificaciones by viewModel.notificaciones.collectAsStateWithLifecycle()
    val noLeidas by viewModel.noLeidas.collectAsStateWithLifecycle()
    NotificationsScreen(
        notificaciones = notificaciones ?: return,
        noLeidas = noLeidas,
        onOpen = { notificacion ->
            viewModel.marcarLeida(notificacion)
            val actividad = notificacion.actividadId
            when {
                notificacion.tipo == TipoNotificacion.PARTICIPACION -> onOpenRequests()
                notificacion.tipo == TipoNotificacion.AMISTAD -> onOpenFriends()
                actividad != null -> onOpenActivity(actividad)
                notificacion.tipo == TipoNotificacion.ESTADISTICAS -> onOpenStatistics()
                notificacion.tipo == TipoNotificacion.BIENVENIDA -> onOpenSettings()
            }
        },
        onMarkAllRead = viewModel::marcarTodasLeidas
    )
}

@Composable
fun NotificationsScreen(
    notificaciones: List<Notificacion>,
    noLeidas: Int,
    onOpen: (Notificacion) -> Unit,
    onMarkAllRead: () -> Unit
) {
    var soloSinLeer by rememberSaveable { mutableStateOf(false) }
    val visibles = if (soloSinLeer) notificaciones.filter { !it.leida } else notificaciones
    val grupos = visibles.groupBy { grupoDeFecha(it.fechaHora) }

    Scaffold(
        containerColor = PlanningColors.background,
        topBar = {
            Column(Modifier.statusBarsPadding().padding(start = 20.dp, end = 12.dp, top = 12.dp)) {
                Text("Notificaciones", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = PlanningColors.ink)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        when (noLeidas) {
                            0 -> "Estás al día"
                            1 -> "Tienes 1 sin leer"
                            else -> "Tienes $noLeidas sin leer"
                        },
                        Modifier.weight(1f), fontSize = 16.sp, color = PlanningColors.muted
                    )
                    if (noLeidas > 0) {
                        TextButton(onClick = onMarkAllRead) {
                            Text("Marcar como leídas", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = PlanningColors.teal)
                        }
                    }
                }
                Row(Modifier.padding(top = 4.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CategoryChip("Todas", selected = !soloSinLeer) { soloSinLeer = false }
                    CategoryChip(if (noLeidas > 0) "Sin leer ($noLeidas)" else "Sin leer", selected = soloSinLeer) { soloSinLeer = true }
                }
            }
        }
    ) { padding ->
        if (visibles.isEmpty()) {
            EmptyNotifications(soloSinLeer, Modifier.padding(padding))
        } else {
            LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                listOf("Hoy", "Ayer", "Anteriores").forEach { grupo ->
                    val delGrupo = grupos[grupo].orEmpty()
                    if (delGrupo.isNotEmpty()) {
                        item(key = "titulo-$grupo") {
                            Text(
                                grupo, Modifier.padding(top = 8.dp),
                                fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PlanningColors.ink
                            )
                        }
                        items(delGrupo, key = { it.clave }) { notificacion ->
                            NotificationCard(notificacion, onClick = { onOpen(notificacion) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationCard(notificacion: Notificacion, onClick: () -> Unit) {
    val noLeida = !notificacion.leida
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().semantics {
            contentDescription = (if (noLeida) "Sin leer. " else "") + notificacion.titulo
        },
        shape = RoundedCornerShape(18.dp),
        color = if (noLeida) PlanningColors.soft.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, PlanningColors.border)
    ) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val persona = notificacion.persona
            if (persona != null) {
                ProfileAvatar(initialsOf(persona), null, 48.dp)
            } else {
                Box(Modifier.size(48.dp).clip(CircleShape).background(PlanningColors.soft), contentAlignment = Alignment.Center) {
                    Icon(iconoDe(notificacion.tipo), null, Modifier.size(24.dp), tint = PlanningColors.teal)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    notificacion.titulo, fontSize = 16.sp, lineHeight = 21.sp, color = PlanningColors.ink,
                    fontWeight = if (noLeida) FontWeight.Bold else FontWeight.Medium
                )
                Text(notificacion.mensaje, fontSize = 15.sp, lineHeight = 20.sp, color = PlanningColors.muted)
                Text(tiempoRelativo(notificacion.fechaHora), fontSize = 14.sp, color = PlanningColors.muted)

                accionDe(notificacion.tipo)?.let { accion ->
                    Text(accion, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = PlanningColors.teal)
                }
            }
            if (noLeida) {
                Box(Modifier.padding(top = 6.dp).size(10.dp).clip(CircleShape).background(PlanningColors.primary))
            }
        }
    }
}

private fun accionDe(tipo: TipoNotificacion): String? = when (tipo) {
    TipoNotificacion.PARTICIPACION -> "Revisar solicitudes ›"
    TipoNotificacion.RESPUESTA, TipoNotificacion.RECORDATORIO -> "Ver actividad ›"
    TipoNotificacion.BIENVENIDA -> "Completar perfil ›"
    TipoNotificacion.ESTADISTICAS -> "Ver estadísticas ›"
    TipoNotificacion.AMISTAD -> "Ver amigos ›"
}

@Composable
private fun iconoDe(tipo: TipoNotificacion): Painter = when (tipo) {
    TipoNotificacion.RESPUESTA -> rememberVectorPainter(Icons.Outlined.CheckCircle)
    TipoNotificacion.RECORDATORIO -> rememberVectorPainter(Icons.Outlined.DateRange)
    TipoNotificacion.ESTADISTICAS -> painterResource(R.drawable.stats_trending_up)
    TipoNotificacion.BIENVENIDA -> rememberVectorPainter(Icons.Outlined.Star)
    TipoNotificacion.AMISTAD -> painterResource(R.drawable.profile_group)
    else -> rememberVectorPainter(Icons.Outlined.Notifications)
}

@Composable
private fun EmptyNotifications(soloSinLeer: Boolean, modifier: Modifier) {
    Column(
        modifier.fillMaxSize().padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Outlined.Notifications, null, Modifier.size(96.dp), tint = PlanningColors.primary.copy(alpha = 0.8f))
        Spacer(Modifier.height(16.dp))
        Text(
            if (soloSinLeer) "No tienes notificaciones sin leer" else "No tienes notificaciones",
            fontSize = 20.sp, fontWeight = FontWeight.Bold, color = PlanningColors.ink, textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Aquí verás quién quiere unirse a tus planes, las respuestas a tus solicitudes y recordatorios.",
            fontSize = 16.sp, lineHeight = 22.sp, color = PlanningColors.muted, textAlign = TextAlign.Center
        )
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 900)
@Composable
private fun NotificationsScreenPreview() {
    val ahora = LocalDateTime.now()
    val ejemplo = listOf(
        Notificacion("solicitud-1", TipoNotificacion.PARTICIPACION, "Elena Torres quiere unirse a tu plan",
            "«Una vuelta al Retiro, sin prisa» · Sáb 24 oct · 10:00", ahora.minusMinutes(15), false, "Elena Torres", 1),
        Notificacion("respuesta-2-aceptada", TipoNotificacion.RESPUESTA, "¡Ya estás dentro de «Club de lectura»!",
            "Organiza Laura Gil · Mañana · 18:00", ahora.minusHours(2), false, "Laura Gil", 2),
        Notificacion("recordatorio-3", TipoNotificacion.RECORDATORIO, "Tu próximo plan: Café, apuntes y foco",
            "Mañana · 16:30 · Café La Bicicleta", ahora.minusDays(1), true, actividadId = 3)
    )
    BuscadorDeCompañerosDeActividadesTheme(darkTheme = false) {
        NotificationsScreen(ejemplo, noLeidas = 2, onOpen = {}, onMarkAllRead = {})
    }
}
