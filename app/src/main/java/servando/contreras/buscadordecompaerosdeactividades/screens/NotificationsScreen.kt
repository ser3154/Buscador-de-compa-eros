package servando.contreras.buscadordecompaerosdeactividades.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import servando.contreras.buscadordecompaerosdeactividades.R
import servando.contreras.buscadordecompaerosdeactividades.components.CategoryChip
import servando.contreras.buscadordecompaerosdeactividades.components.PlanningColors
import servando.contreras.buscadordecompaerosdeactividades.components.ProfileAvatar
import servando.contreras.buscadordecompaerosdeactividades.domain.model.EstadoSolicitud
import servando.contreras.buscadordecompaerosdeactividades.domain.model.Notificacion
import servando.contreras.buscadordecompaerosdeactividades.domain.model.TipoNotificacion
import servando.contreras.buscadordecompaerosdeactividades.data.initialsOf
import servando.contreras.buscadordecompaerosdeactividades.ui.theme.BuscadorDeCompañerosDeActividadesTheme
import servando.contreras.buscadordecompaerosdeactividades.utilities.grupoDeFecha
import servando.contreras.buscadordecompaerosdeactividades.utilities.tiempoRelativo
import java.time.LocalDateTime

@Composable
fun NotificationsScreen(
    notificaciones: List<Notificacion>,
    noLeidas: Int,
    onOpen: (Notificacion) -> Unit,
    onRespond: (id: Long, aceptar: Boolean) -> Unit,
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
                        items(delGrupo, key = { it.id }) { notificacion ->
                            NotificationCard(notificacion, onClick = { onOpen(notificacion) }, onRespond = onRespond)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationCard(notificacion: Notificacion, onClick: () -> Unit, onRespond: (Long, Boolean) -> Unit) {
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

                when {
                    notificacion.tipo == TipoNotificacion.AMISTAD && notificacion.estado == EstadoSolicitud.PENDIENTE -> {
                        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onRespond(notificacion.id, true) },
                                modifier = Modifier.weight(1f).height(42.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PlanningColors.primary, contentColor = MaterialTheme.colorScheme.onPrimary)
                            ) { Text("Aceptar", fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
                            OutlinedButton(
                                onClick = { onRespond(notificacion.id, false) },
                                modifier = Modifier.weight(1f).height(42.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, PlanningColors.border),
                                colors = ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.surface, contentColor = PlanningColors.teal)
                            ) { Text("Rechazar", fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
                        }
                    }
                    notificacion.estado == EstadoSolicitud.ACEPTADA ->
                        Text("Ahora son amigos", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = PlanningColors.teal)
                    notificacion.estado == EstadoSolicitud.RECHAZADA ->
                        Text("Solicitud rechazada", fontSize = 15.sp, color = PlanningColors.muted)
                    notificacion.tipo == TipoNotificacion.PARTICIPACION ->
                        Text("Revisar solicitud ›", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = PlanningColors.teal)
                }
            }
            if (noLeida) {
                Box(Modifier.padding(top = 6.dp).size(10.dp).clip(CircleShape).background(PlanningColors.primary))
            }
        }
    }
}

@Composable
private fun iconoDe(tipo: TipoNotificacion): Painter = when (tipo) {
    TipoNotificacion.RECORDATORIO -> rememberVectorPainter(Icons.Outlined.DateRange)
    TipoNotificacion.ESTADISTICAS -> painterResource(R.drawable.stats_trending_up)
    TipoNotificacion.BIENVENIDA -> rememberVectorPainter(Icons.Outlined.Star)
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
            "Aquí verás solicitudes de amistad, quién quiere unirse a tus planes y recordatorios.",
            fontSize = 16.sp, lineHeight = 22.sp, color = PlanningColors.muted, textAlign = TextAlign.Center
        )
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 900)
@Composable
private fun NotificationsScreenPreview() {
    val ahora = LocalDateTime.now()
    val ejemplo = listOf(
        Notificacion(1, TipoNotificacion.AMISTAD, "Carla Núñez te envió una solicitud de amistad",
            "Coincidieron en «Dibuja, charla, repite».", ahora.minusMinutes(10), false, "Carla Núñez", EstadoSolicitud.PENDIENTE),
        Notificacion(2, TipoNotificacion.PARTICIPACION, "Elena Torres quiere unirse a tu plan",
            "«Una vuelta al Retiro, sin prisa»", ahora.minusMinutes(15), false, "Elena Torres"),
        Notificacion(3, TipoNotificacion.RECORDATORIO, "Tu próximo plan: Café, apuntes y foco",
            "Sáb. 17 oct. · 16:30", ahora.minusDays(1), true)
    )
    BuscadorDeCompañerosDeActividadesTheme(darkTheme = false) {
        NotificationsScreen(ejemplo, noLeidas = 2, onOpen = {}, onRespond = { _, _ -> }, onMarkAllRead = {})
    }
}
