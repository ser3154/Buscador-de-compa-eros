package servando.contreras.buscadordecompaerosdeactividades.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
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
import androidx.compose.ui.layout.ContentScale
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
import servando.contreras.buscadordecompaerosdeactividades.R
import servando.contreras.buscadordecompaerosdeactividades.components.*
import servando.contreras.buscadordecompaerosdeactividades.data.ActivityHistory
import servando.contreras.buscadordecompaerosdeactividades.data.PastActivity
import servando.contreras.buscadordecompaerosdeactividades.data.SampleData
import servando.contreras.buscadordecompaerosdeactividades.domain.model.UserProfile
import servando.contreras.buscadordecompaerosdeactividades.data.between
import servando.contreras.buscadordecompaerosdeactividades.ui.theme.BuscadorDeCompañerosDeActividadesTheme

private enum class ProfileTab(val label: String) { HISTORY("Historial"), UPCOMING("Próximas") }

private val shortMonths = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic")

private const val HISTORY_PREVIEW = 4

@Composable
fun ProfileScreen(
    profile: UserProfile,
    history: List<PastActivity>,
    onEditProfile: () -> Unit,
    onSettings: () -> Unit,
    onStatistics: () -> Unit,
    onCalendar: () -> Unit,
    onNewActivity: () -> Unit,
    onLogout: () -> Unit,
    onUnavailable: (String) -> Unit
) {
    val context = LocalContext.current
    val photo = rememberProfilePhoto(profile.photoUri)
    var tab by rememberSaveable { mutableStateOf(ProfileTab.HISTORY) }
    var showPublicProfile by rememberSaveable { mutableStateOf(false) }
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
                ProfileAction(
                    "Amigos", painterResource(R.drawable.profile_group), Modifier.weight(1f),
                    badge = profile.pendingFriendRequests
                ) {
                    onUnavailable("Amigos · ${profile.friends} amigos · ${profile.pendingFriendRequests} solicitudes")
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
                ProfileTab.UPCOMING -> UpcomingTab(onCalendar)
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showPublicProfile) {
        PublicProfileDialog(profile, photo) { showPublicProfile = false }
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
                        "\nCon ${activity.people.joinToString()}.",
                    fontSize = 16.sp, lineHeight = 22.sp
                )
            },
            confirmButton = { TextButton(onClick = { openedActivity = null }) { Text("Cerrar") } }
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
private fun UpcomingTab(onCalendar: () -> Unit) {
    val plan = SampleData.activities.firstOrNull { it.id == 2 } ?: SampleData.activities.first()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Próximas actividades", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = PlanningColors.ink)
            TextButton(onClick = onCalendar) {
                Text("Ver calendario", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = PlanningColors.teal)
            }
        }
        ActivityPost(
            category = plan.category, date = "${plan.date} · ${plan.time}", title = plan.title, place = plan.place,
            organizer = "Andrea López", participants = "3 de 6 participantes", price = "$60–$120 MXN"
        )
    }
}

@Composable
private fun ActivityPost(
    category: String, date: String, title: String, place: String,
    organizer: String, participants: String, price: String
) {
    val context = LocalContext.current
    var liked by rememberSaveable { mutableStateOf(false) }
    var requested by rememberSaveable { mutableStateOf(false) }
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(MaterialTheme.colorScheme.surface).border(1.dp, PlanningColors.border, shape)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ProfileAvatar("AL", null, 40.dp)
            Column(Modifier.weight(1f)) {
                Text("$organizer organiza", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = PlanningColors.ink)
                Text(participants, fontSize = 14.sp, color = PlanningColors.muted)
            }
            PlanningBadge(category)
        }
        Image(
            painterResource(R.drawable.profile_cafe_apuntes),
            contentDescription = "Tres personas estudian con café y portátiles en una cafetería",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
        )
        Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { liked = !liked }) {
                Icon(
                    if (liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    if (liked) "Quitar me interesa" else "Me interesa",
                    tint = if (liked) Color(0xFFE5484D) else PlanningColors.ink
                )
            }
            IconButton(onClick = { shareText(context, "$title · $date · $place", "Compartir actividad") }) {
                Icon(Icons.Outlined.Share, "Compartir actividad", tint = PlanningColors.ink)
            }
            Spacer(Modifier.weight(1f))
            Text(
                "${if (liked) 13 else 12} me interesa", Modifier.padding(end = 14.dp),
                fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = PlanningColors.ink
            )
        }
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(date, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = PlanningColors.teal)
            Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = PlanningColors.ink)
            Text(place, fontSize = 15.sp, color = PlanningColors.muted)
            Text(price, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = PlanningColors.teal)
            Spacer(Modifier.height(4.dp))
            if (requested) {
                Text("Solicitud enviada. ${organizer.substringBefore(" ")} te avisará.", fontSize = 15.sp, color = PlanningColors.teal)
                PlanningAction("Cancelar solicitud", { requested = false }, outlined = true)
            } else {
                PlanningAction("Solicitar unirme", { requested = true }, primary = true)
            }
        }
    }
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

@Preview(showBackground = true, widthDp = 412, heightDp = 1300)
@Composable
private fun ProfileScreenPreview() {
    BuscadorDeCompañerosDeActividadesTheme(darkTheme = false) {
        val today = ActivityHistory.today
        val history = ActivityHistory.items.between(today.minusMonths(3).plusDays(1), today).sortedByDescending { it.date }
        ProfileScreen(UserProfile.Sample, history, {}, {}, {}, {}, {}, {}, {})
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 1100, name = "Cuenta nueva")
@Composable
private fun ProfileScreenNewAccountPreview() {
    BuscadorDeCompañerosDeActividadesTheme(darkTheme = false) {
        val nueva = UserProfile("Mario Pérez", "mario.perez", "mario@correo.com", "", "")
        ProfileScreen(nueva, emptyList(), {}, {}, {}, {}, {}, {}, {})
    }
}
