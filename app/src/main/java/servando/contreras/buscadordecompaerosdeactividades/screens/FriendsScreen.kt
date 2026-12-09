package servando.contreras.buscadordecompaerosdeactividades.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import servando.contreras.buscadordecompaerosdeactividades.components.PlanningAction
import servando.contreras.buscadordecompaerosdeactividades.components.PlanningBadge
import servando.contreras.buscadordecompaerosdeactividades.components.PlanningCard
import servando.contreras.buscadordecompaerosdeactividades.components.PlanningColors
import servando.contreras.buscadordecompaerosdeactividades.components.PlanningHeader
import servando.contreras.buscadordecompaerosdeactividades.components.ProfileAvatar
import servando.contreras.buscadordecompaerosdeactividades.data.initialsOf
import servando.contreras.buscadordecompaerosdeactividades.domain.model.Amistad
import servando.contreras.buscadordecompaerosdeactividades.domain.model.EstadoAmistad
import servando.contreras.buscadordecompaerosdeactividades.domain.model.PersonaEncontrada
import servando.contreras.buscadordecompaerosdeactividades.utilities.Filtro
import servando.contreras.buscadordecompaerosdeactividades.viewmodel.AmigosUiState
import servando.contreras.buscadordecompaerosdeactividades.viewmodel.AmigosViewModel
import servando.contreras.buscadordecompaerosdeactividades.viewmodel.EstadoBusqueda

private enum class FriendsTab { FRIENDS, REQUESTS, MET }

@Composable
fun FriendsRoute(
    onBack: () -> Unit,
    viewModel: AmigosViewModel = viewModel(factory = AmigosViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val search by viewModel.busqueda.collectAsStateWithLifecycle()
    val sending by viewModel.enviando.collectAsStateWithLifecycle()
    val busyIds by viewModel.ocupados.collectAsStateWithLifecycle()
    val notice by viewModel.aviso.collectAsStateWithLifecycle()
    FriendsScreen(
        state = state,
        search = search,
        sending = sending,
        busyIds = busyIds,
        notice = notice,
        onSearch = viewModel::buscar,
        onClearSearch = viewModel::limpiarBusqueda,
        onSendRequest = viewModel::enviarSolicitud,
        onAccept = viewModel::aceptar,
        onRemove = viewModel::eliminar,
        onDismissNotice = viewModel::cerrarAviso,
        onBack = onBack
    )
}

@Composable
fun FriendsScreen(
    state: AmigosUiState,
    search: EstadoBusqueda,
    sending: Boolean,
    busyIds: Set<Int>,
    notice: String?,
    onSearch: (String) -> Unit,
    onClearSearch: () -> Unit,
    onSendRequest: (PersonaEncontrada) -> Unit,
    onAccept: (Int) -> Unit,
    onRemove: (Int) -> Unit,
    onDismissNotice: () -> Unit,
    onBack: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableStateOf(FriendsTab.FRIENDS) }
    var removing by remember { mutableStateOf<Amistad?>(null) }
    var profileUser by rememberSaveable { mutableStateOf<String?>(null) }
    var expectedEmail by rememberSaveable { mutableStateOf<String?>(null) }
    val openFriend: (Amistad) -> Unit = { friend ->
        profileUser = friend.usuario
        expectedEmail = friend.correo
        onSearch(friend.usuario)
    }
    val focusManager = LocalFocusManager.current
    val runSearch = {
        focusManager.clearFocus()
        onSearch(query)
    }

    Scaffold(
        containerColor = PlanningColors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column(Modifier.statusBarsPadding()) {
                PlanningHeader("Amigos", onBack)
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
            Text("Tus amigos", color = PlanningColors.ink, fontSize = 25.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold)
            Text(
                "Busca a alguien por su nombre de usuario y envíale una solicitud de amistad.",
                color = PlanningColors.muted, fontSize = 16.sp, lineHeight = 23.sp
            )

            OutlinedTextField(
                value = query,
                onValueChange = {
                    query = Filtro.usuario(it)
                    if (search !is EstadoBusqueda.Inactiva) onClearSearch()
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Usuario de tu amigo") },
                prefix = { Text("@") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    imeAction = ImeAction.Search
                ),
                keyboardActions = KeyboardActions(onSearch = { runSearch() }),
                trailingIcon = {
                    IconButton(onClick = runSearch) {
                        Icon(Icons.Outlined.Search, contentDescription = "Buscar", tint = PlanningColors.teal)
                    }
                }
            )

            if (profileUser == null) {
                SearchResult(search, sending, busyIds, onSendRequest, onAccept) { persona ->
                    profileUser = persona.usuario
                    expectedEmail = persona.correo
                }
            }

            if (notice != null) {
                NoticeBanner(notice, onDismissNotice)
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FriendsTabButton("Amigos (${state.amigos.size})", tab == FriendsTab.FRIENDS, Modifier.weight(1f)) {
                    tab = FriendsTab.FRIENDS
                }
                FriendsTabButton("Solicitudes (${state.recibidas.size})", tab == FriendsTab.REQUESTS, Modifier.weight(1f)) {
                    tab = FriendsTab.REQUESTS
                }
                FriendsTabButton("Coincidiste", tab == FriendsTab.MET, Modifier.weight(1f)) {
                    tab = FriendsTab.MET
                }
            }

            when (tab) {
                FriendsTab.FRIENDS -> FriendsList(state.amigos, busyIds, openFriend) { removing = it }
                FriendsTab.REQUESTS -> RequestsList(state.recibidas, state.enviadas, busyIds, onAccept, onRemove, openFriend)
                FriendsTab.MET -> PeopleMetList(state.coincidiste)
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    profileUser?.let { usuario ->
        androidx.compose.runtime.LaunchedEffect(usuario) {
            if (search is EstadoBusqueda.Inactiva) onSearch(usuario)
        }
        val close = { profileUser = null }
        AlertDialog(
            onDismissRequest = close,
            title = { Text("Perfil de @$usuario") },
            text = {
                when (search) {
                    is EstadoBusqueda.Encontrada -> if (search.persona.correo.equals(expectedEmail, true)) {
                        Column {
                            SearchResult(search, sending, busyIds, onSendRequest, onAccept)
                            notice?.let { NoticeBanner(it, onDismissNotice) }
                        }
                    } else Text("Este usuario ya no corresponde a esa persona.")
                    is EstadoBusqueda.Mensaje -> Text(search.texto)
                    else -> Text("Cargando perfil…")
                }
            },
            confirmButton = { TextButton(onClick = close) { Text("Cerrar") } }
        )
    }

    removing?.let { amistad ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("Quitar de amigos") },
            text = { Text("¿Quieres quitar a ${amistad.nombre} de tus amigos?") },
            confirmButton = {
                TextButton(onClick = {
                    removing = null
                    onRemove(amistad.id)
                }) { Text("Quitar") }
            },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Cancelar") } }
        )
    }
}

@Composable
private fun SearchResult(
    search: EstadoBusqueda,
    sending: Boolean,
    busyIds: Set<Int>,
    onSendRequest: (PersonaEncontrada) -> Unit,
    onAccept: (Int) -> Unit,
    onOpen: ((PersonaEncontrada) -> Unit)? = null
) {
    when (search) {
        EstadoBusqueda.Inactiva -> Unit
        EstadoBusqueda.Buscando -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
            Text("Buscando...", color = PlanningColors.muted, fontSize = 16.sp)
        }
        is EstadoBusqueda.Mensaje -> Text(search.texto, color = PlanningColors.muted, fontSize = 16.sp, lineHeight = 23.sp)
        is EstadoBusqueda.Encontrada -> PlanningCard {
            PersonRow(search.persona.nombre, search.persona.usuario)
            if (onOpen != null) {
                TextButton(onClick = { onOpen(search.persona) }) { Text("Ver perfil") }
                return@PlanningCard
            }
            Text(search.persona.ciudad.ifBlank { "Ciudad sin indicar" })
            val relacion = search.relacion
            when {
                relacion == null -> PlanningAction(
                    label = if (sending) "Enviando..." else "Enviar solicitud de amistad",
                    onClick = { if (!sending) onSendRequest(search.persona) },
                    primary = true
                )
                relacion.estado == EstadoAmistad.ACEPTADA -> PlanningBadge("Ya son amigos")
                relacion.enviadaPorMi -> PlanningBadge("Solicitud enviada · Esperando respuesta")
                else -> {
                    Text("Te envió una solicitud de amistad.", color = PlanningColors.muted, fontSize = 15.sp)
                    PlanningAction(
                        label = if (relacion.id in busyIds) "Guardando..." else "Aceptar solicitud",
                        onClick = { onAccept(relacion.id) },
                        primary = true
                    )
                }
            }
        }
    }
}

@Composable
private fun FriendsList(
    friends: List<Amistad>,
    busyIds: Set<Int>,
    onOpen: (Amistad) -> Unit,
    onStartRemove: (Amistad) -> Unit
) {
    if (friends.isEmpty()) {
        EmptyCard("Aún no tienes amigos", "Busca a alguien por su usuario o acepta una solicitud que te llegue.")
        return
    }
    friends.forEach { amistad ->
        PlanningCard {
            PersonRow(amistad.nombre, amistad.usuario)
            TextButton(onClick = { onOpen(amistad) }) { Text("Ver perfil") }
            PlanningAction(
                label = if (amistad.id in busyIds) "Quitando..." else "Quitar de amigos",
                onClick = { if (amistad.id !in busyIds) onStartRemove(amistad) },
                outlined = true
            )
        }
    }
}

@Composable
private fun RequestsList(
    received: List<Amistad>,
    sent: List<Amistad>,
    busyIds: Set<Int>,
    onAccept: (Int) -> Unit,
    onRemove: (Int) -> Unit,
    onOpen: (Amistad) -> Unit
) {
    SectionTitle("Recibidas")
    if (received.isEmpty()) {
        Text("No tienes solicitudes nuevas.", color = PlanningColors.muted, fontSize = 16.sp)
    }
    received.forEach { amistad ->
        val busy = amistad.id in busyIds
        PlanningCard {
            PersonRow(amistad.nombre, amistad.usuario)
            TextButton(onClick = { onOpen(amistad) }) { Text("Ver perfil") }
            PlanningAction(if (busy) "Guardando..." else "Aceptar", { if (!busy) onAccept(amistad.id) }, primary = true)
            PlanningAction("Rechazar", { if (!busy) onRemove(amistad.id) }, outlined = true)
        }
    }

    SectionTitle("Enviadas")
    if (sent.isEmpty()) {
        Text("No tienes solicitudes esperando respuesta.", color = PlanningColors.muted, fontSize = 16.sp)
    }
    sent.forEach { amistad ->
        val busy = amistad.id in busyIds
        PlanningCard {
            PersonRow(amistad.nombre, amistad.usuario)
            TextButton(onClick = { onOpen(amistad) }) { Text("Ver perfil") }
            PlanningBadge("Esperando respuesta")
            PlanningAction(if (busy) "Cancelando..." else "Cancelar solicitud", { if (!busy) onRemove(amistad.id) }, outlined = true)
        }
    }
}

@Composable
private fun PeopleMetList(people: List<String>) {
    Text("Personas con las que coincidiste en tus planes.", color = PlanningColors.muted, fontSize = 16.sp, lineHeight = 23.sp)
    if (people.isEmpty()) {
        EmptyCard("Todavía no hay nadie aquí", "Cuando vayas a tus primeros planes, aquí verás a las personas que conociste.")
        return
    }
    PlanningCard {
        people.forEach { name ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ProfileAvatar(initialsOf(name).ifEmpty { "?" }, null, 36.dp)
                Text(name, color = PlanningColors.ink, fontSize = 16.sp)
            }
        }
    }
}

@Composable
private fun PersonRow(name: String, username: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ProfileAvatar(initialsOf(name).ifEmpty { "?" }, null, 44.dp)
        Column(Modifier.weight(1f)) {
            Text(
                name, color = PlanningColors.ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            if (username.isNotBlank()) {
                Text("@$username", color = PlanningColors.muted, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, color = PlanningColors.ink, fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun EmptyCard(title: String, message: String) {
    PlanningCard {
        Text(title, color = PlanningColors.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(message, color = PlanningColors.muted, fontSize = 16.sp, lineHeight = 23.sp)
    }
}

@Composable
private fun NoticeBanner(message: String, onDismiss: () -> Unit) {
    val contentColor = MaterialTheme.colorScheme.onErrorContainer
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.errorContainer) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(message, color = contentColor, fontSize = 16.sp, lineHeight = 23.sp, fontWeight = FontWeight.Medium)
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.End),
                colors = ButtonDefaults.textButtonColors(contentColor = contentColor)
            ) { Text("Entendido") }
        }
    }
}

@Composable
private fun FriendsTabButton(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) PlanningColors.primary else MaterialTheme.colorScheme.surface,
        border = if (selected) null else BorderStroke(1.dp, PlanningColors.border)
    ) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
            Text(
                label,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else PlanningColors.ink,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                textAlign = TextAlign.Center
            )
        }
    }
}
