package servando.contreras.buscadordecompaerosdeactividades.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import servando.contreras.buscadordecompaerosdeactividades.components.PlanningAction
import servando.contreras.buscadordecompaerosdeactividades.components.PlanningBadge
import servando.contreras.buscadordecompaerosdeactividades.components.PlanningCard
import servando.contreras.buscadordecompaerosdeactividades.components.PlanningColors
import servando.contreras.buscadordecompaerosdeactividades.components.ProfileAvatar
import servando.contreras.buscadordecompaerosdeactividades.data.initialsOf
import servando.contreras.buscadordecompaerosdeactividades.domain.model.Amistad
import servando.contreras.buscadordecompaerosdeactividades.domain.model.EstadoAmistad
import servando.contreras.buscadordecompaerosdeactividades.domain.model.PersonaEncontrada
import servando.contreras.buscadordecompaerosdeactividades.viewmodel.EstadoBusqueda

/**
 * Diálogo reutilizable de perfil público (usado en Amigos y Detalle de actividad).
 * Solo dibuja estado y delega acciones; valida el correo esperado antes de habilitar solicitudes.
 */
@Composable
fun UserProfileDialog(
    username: String,
    expectedEmail: String?,
    search: EstadoBusqueda,
    sending: Boolean,
    busyIds: Set<Int>,
    notice: String?,
    onSendRequest: (PersonaEncontrada) -> Unit,
    onAccept: (Int) -> Unit,
    onDismissNotice: () -> Unit,
    onDismiss: () -> Unit,
    onRetry: (() -> Unit)? = null,
    localFallback: PersonaEncontrada? = null,
    localRelation: Amistad? = null
) {
    val title = if (username.isNotBlank()) "Perfil de @$username" else "Perfil del organizador"
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when {
                    username.isBlank() -> {
                        Text("Perfil no disponible.", color = PlanningColors.muted, fontSize = 15.sp)
                    }
                    search is EstadoBusqueda.Encontrada -> {
                        val coincideCorreo = expectedEmail.isNullOrBlank() ||
                            search.persona.correo.equals(expectedEmail, ignoreCase = true)
                        if (coincideCorreo) {
                            UserProfileCardContent(
                                persona = search.persona,
                                relacion = search.relacion,
                                sending = sending,
                                busyIds = busyIds,
                                onSendRequest = onSendRequest,
                                onAccept = onAccept
                            )
                        } else {
                            // El @usuario fue reasignado a otra cuenta: no exponemos datos ni habilitamos solicitud.
                            Text("Perfil no disponible.", color = PlanningColors.muted, fontSize = 15.sp)
                        }
                    }
                    search is EstadoBusqueda.Mensaje -> {
                        val fallbackValido = localFallback != null &&
                            !expectedEmail.isNullOrBlank() &&
                            localFallback.correo.equals(expectedEmail, ignoreCase = true)
                        if (search.esErrorConexion && fallbackValido) {
                            UserProfileCardContent(
                                persona = localFallback!!,
                                relacion = localRelation,
                                sending = sending,
                                busyIds = busyIds,
                                onSendRequest = onSendRequest,
                                onAccept = onAccept
                            )
                            Text(search.texto, color = PlanningColors.muted, fontSize = 14.sp)
                            onRetry?.let {
                                PlanningAction("Reintentar", it, outlined = true)
                            }
                        } else if (search.esErrorConexion) {
                            Text(search.texto, color = PlanningColors.muted, fontSize = 15.sp)
                            onRetry?.let {
                                PlanningAction("Reintentar", it, outlined = true)
                            }
                        } else {
                            Text("Perfil no disponible.", color = PlanningColors.muted, fontSize = 15.sp)
                        }
                    }
                    else -> {
                        Text("Cargando perfil…", color = PlanningColors.muted, fontSize = 15.sp)
                    }
                }
                if (notice != null) {
                    ProfileNoticeBanner(notice, onDismissNotice)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        }
    )
}

@Composable
internal fun UserProfileCardContent(
    persona: PersonaEncontrada,
    relacion: Amistad?,
    sending: Boolean,
    busyIds: Set<Int>,
    onSendRequest: (PersonaEncontrada) -> Unit,
    onAccept: (Int) -> Unit
) {
    PlanningCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ProfileAvatar(initialsOf(persona.nombre).ifEmpty { "?" }, null, 44.dp)
            Column(Modifier.weight(1f)) {
                Text(
                    persona.nombre,
                    color = PlanningColors.ink,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (persona.usuario.isNotBlank()) {
                    Text(
                        "@${persona.usuario}",
                        color = PlanningColors.muted,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Text(
            persona.ciudad.ifBlank { "Ciudad sin indicar" },
            color = PlanningColors.muted,
            fontSize = 15.sp
        )
        when {
            relacion == null -> PlanningAction(
                label = if (sending) "Enviando..." else "Enviar solicitud de amistad",
                onClick = { onSendRequest(persona) },
                primary = true,
                enabled = !sending
            )
            relacion.estado == EstadoAmistad.ACEPTADA -> PlanningBadge("Ya son amigos")
            relacion.enviadaPorMi -> PlanningBadge("Solicitud enviada · Esperando respuesta")
            else -> {
                Text("Te envió una solicitud de amistad.", color = PlanningColors.muted, fontSize = 15.sp)
                val busy = relacion.id in busyIds
                PlanningAction(
                    label = if (busy) "Guardando..." else "Aceptar solicitud",
                    onClick = { onAccept(relacion.id) },
                    primary = true,
                    enabled = !busy
                )
            }
        }
    }
}

@Composable
internal fun ProfileNoticeBanner(message: String, onDismiss: () -> Unit) {
    val contentColor = MaterialTheme.colorScheme.onErrorContainer
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.errorContainer) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(message, color = contentColor, fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium)
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.End),
                colors = ButtonDefaults.textButtonColors(contentColor = contentColor)
            ) { Text("Entendido") }
        }
    }
}
