package servando.contreras.buscadordecompaerosdeactividades.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import servando.contreras.buscadordecompaerosdeactividades.R
import servando.contreras.buscadordecompaerosdeactividades.components.*
import servando.contreras.buscadordecompaerosdeactividades.data.initialsOf
import servando.contreras.buscadordecompaerosdeactividades.domain.model.PastActivity
import servando.contreras.buscadordecompaerosdeactividades.domain.model.UpcomingActivity
import servando.contreras.buscadordecompaerosdeactividades.domain.model.UpcomingStatus
import servando.contreras.buscadordecompaerosdeactividades.domain.model.UserProfile
import servando.contreras.buscadordecompaerosdeactividades.ui.theme.BuscadorDeCompañerosDeActividadesTheme
import servando.contreras.buscadordecompaerosdeactividades.utilities.fechaCorta
import servando.contreras.buscadordecompaerosdeactividades.viewmodel.PerfilViewModel
import java.time.LocalDate
import java.time.LocalDateTime

private enum class ProfileTab(val label: String) { HISTORY("Historial"), UPCOMING("Próximas") }

private val shortMonths = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic")

private const val HISTORY_PREVIEW = 4

/** Conecta el PerfilViewModel con la pantalla. */
@Composable
fun ProfileRoute(
    onSettings: () -> Unit,
    onStatistics: () -> Unit,
    onCalendar: () -> Unit,
    onNewActivity: () -> Unit,
    onExplore: () -> Unit,
    onOpenActivity: (Int) -> Unit,
    onLoggedOut: () -> Unit,
    viewModel: PerfilViewModel = viewModel(factory = PerfilViewModel.Factory)
) {
    val estado by viewModel.uiState.collectAsStateWithLifecycle()
    val actual = estado ?: return
    ProfileScreen(
        profile = actual.perfil,
        history = actual.historialReciente,
        upcoming = actual.proximas,
        people = actual.personas,
        onEditProfile = onSettings,
        onSettings = onSettings,
        onStatistics = onStatistics,
        onCalendar = onCalendar,
        onNewActivity = onNewActivity,
        onExplore = onExplore,
        onOpenActivity = onOpenActivity,
        onLogout = { viewModel.cerrarSesion(onLoggedOut) }
    )
}

@Composable
fun ProfileScreen(
    profile: UserProfile,
    history: List<PastActivity>,
    upcoming: List<UpcomingActivity>,
    people: List<String>,
    onEditProfile: () -> Unit,
    onSettings: () -> Unit,
    onStatistics: () -> Unit,
    onCalendar: () -> Unit,
    onNewActivity: () -> Unit,
    onExplore: () -> Unit,
    onOpenActivity: (Int) -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val photo = rememberProfilePhoto(profile.photoUri)
    var tab by rememberSaveable { mutableStateOf(ProfileTab.HISTORY) }
    var showPublicProfile by rememberSaveable { mutableStateOf(false) }
    var showPeople by rememberSaveable { mutableStateOf(false) }
    var confirmLogout by rememberSaveable { mutableStateOf(false) }
    var openedActivity by remember { mutableStateOf<PastActivity?>(null) }

    Scaffold(
        containerColor = PlanningColors.background,
        topBar = {
            ProfileTopBar(
                username = profile.username,
                onNewActivity = onNewActivity,
                onStatistics = onStatistics,
                onSettings = onSettings,
                onLogout = { confirmLogout = true }
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(PlanningColors.teal))
                    Text("En línea", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = PlanningColors.teal)
                }
                Text(
                    profile.bio.ifBlank { "Aún no tienes biografía. Añádela desde Editar perfil." },
                    fontSize = 17.sp, lineHeight = 24.sp,
                    color = if (profile.bio.isBlank()) PlanningColors.muted else PlanningColors.ink
                )
            }

            ProfileHeaderCard(profile, photo) { showPublicProfile = true }

            Row(Modifier.fillMaxWidth()) {
                ProfileAction("Editar perfil", rememberVectorPainter(Icons.Outlined.Edit), Modifier.weight(1f), onClick = onEditProfile)
                ProfileAction("Personas", painterResource(R.drawable.profile_group), Modifier.weight(1f)) {
                    showPeople = true
                }
                ProfileAction("Compartir", rememberVectorPainter(Icons.Outlined.Share), Modifier.weight(1f)) {
                    shareText(context, "Mira el perfil de ${profile.fullName} (@${profile.username}) en Coincide.", "Compartir perfil")
                }
            }

            Column {
                Row(Modifier.fillMaxWidth()) {
                    ProfileTab.entries.forEach { item ->
                        val icon = when (item) {
                            ProfileTab.HISTORY -> painterResource(R.drawable.profile_clock)
                            ProfileTab.UPCOMING -> rememberVectorPainter(Icons.Outlined.DateRange)
                        }
                        ProfileTabItem(item.label, icon, selected = tab == item, modifier = Modifier.weight(1f)) { tab = item }
                    }
                }
                HorizontalDivider(color = PlanningColors.border)
            }

            when (tab) {
                ProfileTab.HISTORY -> HistoryCard(history) { openedActivity = it }
                ProfileTab.UPCOMING -> UpcomingTab(upcoming, onCalendar, onExplore, onNewActivity, onOpenActivity)
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showPublicProfile) {
        PublicProfileDialog(profile, photo) { showPublicProfile = false }
    }
    if (showPeople) {
        PeopleDialog(people) { showPeople = false }
    }
    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("Cerrar sesión") },
            text = { Text("¿Quieres salir de tu cuenta?") },
            confirmButton = { TextButton(onClick = { confirmLogout = false; onLogout() }) { Text("Cerrar sesión") } },
            dismissButton = { TextButton(onClick = { confirmLogout = false }) { Text("Cancelar") } }
        )
    }
    openedActivity?.let { activity ->
        AlertDialog(
            onDismissRequest = { openedActivity = null },
            title = { Text(activity.title) },
            text = {
                Text(
                    "${activity.date.dayOfMonth} ${shortMonths[activity.date.monthValue - 1]} ${activity.date.year} · ${activity.category}\n" +
                        (if (activity.organized) "Organizaste este plan." else "Te uniste a este plan.") +
                        (if (activity.people.isEmpty()) "" else "\nCon ${activity.people.joinToString()}."),
                    fontSize = 16.sp, lineHeight = 22.sp
                )
            },
            confirmButton = {
                TextButton(onClick = { openedActivity = null; onOpenActivity(activity.activityId) }) { Text("Ver actividad") }
            },
            dismissButton = { TextButton(onClick = { openedActivity = null }) { Text("Cerrar") } }
        )
    }
}

@Composable
private fun ProfileTopBar(
    username: String,
    onNewActivity: () -> Unit,
    onStatistics: () -> Unit,
    onSettings: () -> Unit,
    onLogout: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            username, Modifier.weight(1f), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = PlanningColors.ink,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        Surface(
            onClick = onNewActivity,
            modifier = Modifier.size(44.dp).semantics { contentDescription = "Nueva actividad" },
            shape = CircleShape,
            color = Color.Transparent,
            border = BorderStroke(1.5.dp, PlanningColors.teal)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Add, null, Modifier.size(26.dp), tint = PlanningColors.teal)
            }
        }
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Outlined.Menu, "Más opciones", Modifier.size(30.dp), tint = PlanningColors.ink)
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text("Mis estadísticas", fontSize = 16.sp) },
                    leadingIcon = { Icon(painterResource(R.drawable.stats_trending_up), null, Modifier.size(20.dp), tint = PlanningColors.teal) },
                    onClick = { menuOpen = false; onStatistics() }
                )
                DropdownMenuItem(
                    text = { Text("Configuración", fontSize = 16.sp) },
                    leadingIcon = { Icon(Icons.Outlined.Settings, null, tint = PlanningColors.teal) },
                    onClick = { menuOpen = false; onSettings() }
                )
                DropdownMenuItem(
                    text = { Text("Cerrar sesión", fontSize = 16.sp) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Outlined.ExitToApp, null, tint = PlanningColors.teal) },
                    onClick = { menuOpen = false; onLogout() }
                )
            }
        }
    }
}

@Composable
private fun ProfileHeaderCard(profile: UserProfile, photo: ImageBitmap?, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Ver perfil público de ${profile.fullName}" },
        shape = RoundedCornerShape(22.dp),
        color = PlanningColors.soft.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, PlanningColors.border)
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.size(80.dp).border(2.dp, PlanningColors.teal, CircleShape).padding(5.dp)) {
                ProfileAvatar(profile.initials, photo, 70.dp)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    profile.firstName, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = PlanningColors.ink,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Text(
                    if (profile.interests.isEmpty()) "Elige tus intereses en Editar perfil"
                    else profile.interests.joinToString(" · "),
                    fontSize = 16.sp, lineHeight = 22.sp, color = PlanningColors.muted
                )
                if (profile.city.isNotBlank()) {
                    Text(profile.city, fontSize = 15.sp, color = PlanningColors.muted)
                }
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(30.dp), tint = PlanningColors.teal)
        }
    }
}

@Composable
private fun ProfileAction(label: String, icon: Painter, modifier: Modifier, badge: Int = 0, onClick: () -> Unit) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        BadgedBox(badge = { if (badge > 0) Badge { Text("$badge", fontSize = 12.sp) } }) {
            Surface(
                onClick = onClick,
                modifier = Modifier.size(70.dp).semantics { contentDescription = label },
                shape = CircleShape,
                color = PlanningColors.soft,
                border = BorderStroke(1.5.dp, PlanningColors.primary.copy(alpha = 0.6f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, null, Modifier.size(30.dp), tint = PlanningColors.teal)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(label, fontSize = 15.sp, color = PlanningColors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

@Composable
private fun ProfileTabItem(label: String, icon: Painter, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val color = if (selected) PlanningColors.ink else PlanningColors.muted
    Column(
        modifier.clickable(role = Role.Tab, onClick = onClick).semantics { this.selected = selected },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            Modifier.padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, null, Modifier.size(24.dp), tint = color)
            Text(label, fontSize = 18.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, color = color)
        }
        Box(Modifier.fillMaxWidth().height(3.dp).background(if (selected) PlanningColors.teal else Color.Transparent))
    }
}

@Composable
private fun HistoryCard(items: List<PastActivity>, onOpen: (PastActivity) -> Unit) {
    var showAll by rememberSaveable { mutableStateOf(false) }
    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, PlanningColors.border)
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(painterResource(R.drawable.profile_book), null, Modifier.size(30.dp), tint = PlanningColors.teal)
                Text("Mi historial", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = PlanningColors.ink)
            }
            if (items.isEmpty()) {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        painterResource(R.drawable.profile_empty_history), null,
                        Modifier.size(120.dp), tint = PlanningColors.primary.copy(alpha = 0.8f)
                    )
                    Text(
                        "Aún no tienes actividades registradas.",
                        fontSize = 19.sp, lineHeight = 26.sp, color = PlanningColors.muted, textAlign = TextAlign.Center
                    )
                    Text(
                        "Cuando vayas a tu primer plan, aparecerá aquí.",
                        fontSize = 15.sp, color = PlanningColors.muted, textAlign = TextAlign.Center
                    )
                }
            } else {
                Text("${items.size} actividades en los últimos 3 meses", fontSize = 15.sp, color = PlanningColors.muted)
                val visible = if (showAll) items else items.take(HISTORY_PREVIEW)
                visible.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { activity -> HistoryTile(activity, Modifier.weight(1f)) { onOpen(activity) } }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                if (items.size > HISTORY_PREVIEW) {
                    PlanningAction(
                        if (showAll) "Ver menos" else "Ver todo el historial (${items.size})",
                        { showAll = !showAll },
                        outlined = true
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryTile(activity: PastActivity, modifier: Modifier, onClick: () -> Unit) {
    val dot = when (activity.category) {
        "Deporte" -> PlanningColors.primary
        "Estudio" -> PlanningColors.teal
        "Hobby" -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> PlanningColors.muted
    }
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier
            .heightIn(min = 118.dp)
            .clip(shape)
            .background(PlanningColors.background)
            .border(1.dp, PlanningColors.border, shape)
            .clickable(onClickLabel = "Ver ${activity.title}", onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(dot))
            Spacer(Modifier.width(8.dp))
            Text(
                "${activity.date.dayOfMonth} ${shortMonths[activity.date.monthValue - 1]}",
                Modifier.weight(1f), fontSize = 14.sp, color = PlanningColors.muted
            )
            if (activity.organized) {
                Icon(Icons.Outlined.Star, "Organizada por ti", Modifier.size(18.dp), tint = PlanningColors.teal)
            }
        }
        Text(
            activity.title, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold, color = PlanningColors.ink,
            maxLines = 2, overflow = TextOverflow.Ellipsis
        )
        Text(activity.category, fontSize = 14.sp, color = PlanningColors.muted)
    }
}

@Composable
private fun UpcomingTab(
    items: List<UpcomingActivity>,
    onCalendar: () -> Unit,
    onExplore: () -> Unit,
    onNewActivity: () -> Unit,
    onOpen: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Próximas actividades", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = PlanningColors.ink)
            TextButton(onClick = onCalendar) {
                Text("Ver calendario", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = PlanningColors.teal)
            }
        }
        if (items.isEmpty()) {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Outlined.DateRange, null, Modifier.size(72.dp), tint = PlanningColors.primary.copy(alpha = 0.8f))
                Text(
                    "No tienes planes próximos.",
                    fontSize = 19.sp, color = PlanningColors.muted, textAlign = TextAlign.Center
                )
                Text(
                    "Únete a uno en Explorar o crea el tuyo.",
                    fontSize = 15.sp, color = PlanningColors.muted, textAlign = TextAlign.Center
                )
            }
            PlanningAction("Explorar actividades", onExplore, primary = true)
            PlanningAction("Crear actividad", onNewActivity, outlined = true)
        } else {
            val origin = currentPlanOrigin(items.any { it.meetingPoint != null })
            items.forEach { plan ->
                UpcomingCard(plan, distanceMeters(origin, plan.meetingPoint)) { onOpen(plan.activityId) }
            }
        }
    }
}


@Composable
private fun UpcomingCard(plan: UpcomingActivity, meters: Float?, onClick: () -> Unit) {
    val context = LocalContext.current
    val date = fechaCorta(plan.dateTime)
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Ver ${plan.title}" },
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, PlanningColors.border)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ProfileAvatar(initialsOf(plan.organizerName).ifEmpty { "?" }, null, 40.dp)
                Column(Modifier.weight(1f)) {
                    Text(
                        if (plan.status == UpcomingStatus.ORGANIZER) "Tú organizas" else "${plan.organizerName} organiza",
                        fontSize = 16.sp, fontWeight = FontWeight.Medium, color = PlanningColors.ink,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text("${plan.occupiedSpots} de ${plan.maxParticipants} participantes", fontSize = 14.sp, color = PlanningColors.muted)
                }
                PlanningBadge(plan.category)
            }
            Spacer(Modifier.height(4.dp))
            Text(date, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = PlanningColors.teal)
            Text(plan.title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = PlanningColors.ink)
            Text(placeWithDistance(plan.place, meters), fontSize = 15.sp, color = PlanningColors.muted)
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusChip(plan.status)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { shareText(context, "${plan.title} · $date · ${plan.place}", "Compartir actividad") }) {
                    Icon(Icons.Outlined.Share, "Compartir actividad", tint = PlanningColors.ink)
                }
            }
        }
    }
}



@Composable
private fun StatusChip(status: UpcomingStatus) {
    val pending = status == UpcomingStatus.PENDING
    Text(
        status.label,
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (pending) MaterialTheme.colorScheme.tertiaryContainer else PlanningColors.soft)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
        color = if (pending) MaterialTheme.colorScheme.onTertiaryContainer else PlanningColors.teal
    )
}

@Composable
private fun PeopleDialog(people: List<String>, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Personas con las que coincidiste") },
        text = {
            if (people.isEmpty()) {
                Text("Cuando vayas a tus primeros planes, aquí verás a las personas que conociste.", fontSize = 16.sp)
            } else {
                Column(
                    Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    people.forEach { name ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            ProfileAvatar(initialsOf(name).ifEmpty { "?" }, null, 36.dp)
                            Text(name, fontSize = 16.sp)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } }
    )
}

@Composable
private fun PublicProfileDialog(profile: UserProfile, photo: ImageBitmap?, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tu perfil público") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ProfileAvatar(profile.initials, photo, 52.dp)
                    Column {
                        Text(profile.fullName, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(
                            listOf("@${profile.username}", profile.city).filter { it.isNotBlank() }.joinToString(" · "),
                            fontSize = 14.sp
                        )
                    }
                }
                if (profile.bio.isNotBlank()) Text(profile.bio, fontSize = 16.sp)
                Text(
                    if (profile.interests.isEmpty()) "Sin intereses todavía." else "Intereses: ${profile.interests.joinToString()}",
                    fontSize = 15.sp
                )
                Text("Tu correo, tu historial y tus estadísticas solo los ves tú.", fontSize = 14.sp)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } }
    )
}

private val previewHistory = listOf(
    PastActivity(1, LocalDate.now().minusDays(3), "Noche de juegos de mesa", "Social", true, listOf("Elena Torres")),
    PastActivity(2, LocalDate.now().minusDays(10), "Kilómetros y buena compañía", "Deporte", false, listOf("Marcos Ruiz")),
    PastActivity(3, LocalDate.now().minusDays(20), "Club de lectura", "Estudio", false, listOf("Laura Gil"))
)

private val previewUpcoming = listOf(
    UpcomingActivity(
        4, "Café, apuntes y foco", "Estudio", LocalDateTime.now().plusDays(2).withHour(16).withMinute(30),
        "Café La Bicicleta, Malasaña", "Andrea López", 3, 6, UpcomingStatus.CONFIRMED
    )
)

@Preview(showBackground = true, widthDp = 412, heightDp = 1300)
@Composable
private fun ProfileScreenPreview() {
    BuscadorDeCompañerosDeActividadesTheme(darkTheme = false) {
        ProfileScreen(
            UserProfile(
                "Lucía Martín", "lucia.en.movimiento", "lucia@correo.com", "Madrid, España",
                "Corredora de domingo y fan de los juegos de mesa.", interests = listOf("Deporte", "Social")
            ),
            previewHistory, previewUpcoming, listOf("Elena Torres", "Marcos Ruiz"),
            {}, {}, {}, {}, {}, {}, {}, {}
        )
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 1100, name = "Cuenta nueva")
@Composable
private fun ProfileScreenNewAccountPreview() {
    BuscadorDeCompañerosDeActividadesTheme(darkTheme = false) {
        val nueva = UserProfile("Mario Pérez", "mario.perez", "mario@correo.com", "", "")
        ProfileScreen(nueva, emptyList(), emptyList(), emptyList(), {}, {}, {}, {}, {}, {}, {}, {})
    }
}
