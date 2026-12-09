package servando.contreras.buscadordecompaerosdeactividades.screens

import servando.contreras.buscadordecompaerosdeactividades.components.MeetingPointPicker
import servando.contreras.buscadordecompaerosdeactividades.domain.model.MeetingPoint
import servando.contreras.buscadordecompaerosdeactividades.viewmodel.ActivityEditState
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import servando.contreras.buscadordecompaerosdeactividades.R
import servando.contreras.buscadordecompaerosdeactividades.components.*
import servando.contreras.buscadordecompaerosdeactividades.domain.model.ActivityItem
import servando.contreras.buscadordecompaerosdeactividades.domain.model.ParticipationState
import androidx.compose.ui.graphics.ImageBitmap
import servando.contreras.buscadordecompaerosdeactividades.components.rememberProfilePhoto
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.FragmentActivity
import servando.contreras.buscadordecompaerosdeactividades.ui.theme.*
import servando.contreras.buscadordecompaerosdeactividades.utilities.Filtro
import servando.contreras.buscadordecompaerosdeactividades.utilities.canUseBiometrics
import servando.contreras.buscadordecompaerosdeactividades.utilities.showBiometricPrompt

@Composable
fun ActivityDetailScreen(activity: ActivityItem?, onBack: () -> Unit,
    onJoin: () -> Unit, onLeave: () -> Unit, onDelete: () -> Unit,
    editState: ActivityEditState, onResetEdit: () -> Unit,
    onEdit: (String, String, String, MeetingPoint?) -> Unit,
    onOpenOrganizerProfile: () -> Unit = {}) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CoincideBackground)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BackButton(onClick = onBack)
            Spacer(Modifier.width(12.dp))
            Text(
                "Detalle de actividad", fontSize = 16.sp, fontWeight = FontWeight.Bold,
                color = CoincideDark, modifier = Modifier.weight(1f)
            )
            Text("coincide.", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = CoincideTeal)
        }
        Spacer(Modifier.height(16.dp))

        if (activity == null) {
            Text("Actividad no encontrada", fontSize = 16.sp, color = CoincideDark)
        } else {
            ActivityDetailContent(
                activity, onJoin, onLeave, onDelete, editState, onResetEdit, onEdit, onOpenOrganizerProfile
            )
        }
    }
}
@Composable
private fun ActivityDetailContent(activity: ActivityItem, onJoin: () -> Unit, onLeave: () -> Unit,
    onDelete: () -> Unit, editState: ActivityEditState, onResetEdit: () -> Unit,
    onEdit: (String, String, String, MeetingPoint?) -> Unit,
    onOpenOrganizerProfile: () -> Unit) {

    var editing by rememberSaveable { mutableStateOf(false) }
    val saving = editState == ActivityEditState.Saving
    LaunchedEffect(editState) {
        if (editState == ActivityEditState.Saved) {
            editing = false
            onResetEdit()
        }
    }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var biometricError by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val hostActivity = remember(context) { context.findFragmentActivity() }

    val photo = rememberProfilePhoto(activity.imageUri, 900)
    ActivityImage(photo, activity.title)
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PublicVisibilityTag(isPublic = activity.isPublic)
        CategoryChip(activity.category)
    }
    Spacer(Modifier.height(12.dp))
    Text(activity.title, fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold, color = CoincideDark)
    Spacer(Modifier.height(4.dp))
    Text("${activity.date} · ${activity.time}", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = CoincideTeal)
    Spacer(Modifier.height(14.dp))
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Avatar(activity.organizerName)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(activity.organizerName, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = CoincideDark)
            Text("Organizador/a", fontSize = 11.sp, color = CoincideHint)
        }
        if (activity.participation != ParticipationState.CREATOR) {
            TextButton(onClick = onOpenOrganizerProfile) {
                Text("Ver perfil", color = CoincideTeal, fontWeight = FontWeight.SemiBold)
            }
        }
    }
    Spacer(Modifier.height(16.dp))
    Box(Modifier.fillMaxWidth().height(1.dp).background(CoincideBorder))
    Spacer(Modifier.height(16.dp))
    Text("Sobre el plan", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = CoincideDark)
    Spacer(Modifier.height(8.dp))
    Text(activity.description, fontSize = 13.sp, lineHeight = 20.sp, color = CoincideDark)
    Spacer(Modifier.height(16.dp))
    ActivityDetailsCard(activity)

    Spacer(Modifier.height(20.dp))
    if (activity.confirmed.isNotEmpty()) {
        Text("Participantes confirmados", fontWeight = FontWeight.Bold, color = CoincideDark)
        activity.confirmed.forEach { Text(it, color = CoincideDark) }
        Spacer(Modifier.height(16.dp))
    }
    when (activity.participation) {
        ParticipationState.VISITOR -> if (activity.dateTimeMillis <= System.currentTimeMillis()) {
            Text("Esta actividad ya terminó", color = CoincideHint)
        } else if (activity.confirmed.size >= activity.maxParticipants) {
            Text("Cupo completo", color = CoincideHint)
        } else PrimaryButton(
            if (activity.requiresApproval) "Solicitar unirme" else "Unirme",
            onClick = onJoin
        )
        ParticipationState.PENDING -> {
            InfoBanner("Solicitud enviada", "El organizador revisará tu solicitud")
            Spacer(Modifier.height(12.dp))
            OutlineButton("Cancelar solicitud", onClick = onLeave)
        }
        ParticipationState.PARTICIPANT -> {
            InfoBanner("¡Ya formas parte del plan!", "Tu lugar está confirmado")
            Spacer(Modifier.height(12.dp))
            OutlineButton("Abandonar actividad", onClick = onLeave)
        }
        ParticipationState.CREATOR -> {
            SoftButton("Editar actividad", onClick = { onResetEdit(); editing = true })
            Spacer(Modifier.height(12.dp))
            OutlineButton("Eliminar actividad", onClick = { showDeleteDialog = true })
        }
    }
    Spacer(Modifier.height(16.dp))

    if (editing) {
        var title by rememberSaveable { mutableStateOf(activity.title) }
        var description by rememberSaveable { mutableStateOf(activity.description) }
        var point by rememberSaveable { mutableStateOf<MeetingPoint?>(activity.meetingPoint) }
        var place by rememberSaveable { mutableStateOf(activity.place) }
        var locating by remember(place) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { if (!saving) editing = false },
            title = { Text("Editar actividad") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(title, { title = Filtro.textoLibre(it, 60) }, enabled = !saving,
                        label = { Text("Nombre") }, supportingText = { Text("${title.length}/60") })
                    OutlinedTextField(description, { description = Filtro.textoLibre(it, 300) }, enabled = !saving,
                        label = { Text("Descripción") }, supportingText = { Text("${description.length}/300") })
                    OutlinedTextField(place, {
                        val nuevo = Filtro.lugar(it, 80)
                        if (nuevo.trim() != place.trim()) point = null
                        place = nuevo
                    }, enabled = !saving, label = { Text("Lugar") }, supportingText = { Text("${place.length}/80") })
                    key(place, saving) {
                        MeetingPointPicker(point, !saving && place.isNotBlank(), locating, { locating = it }) { point = it }
                    }
                    if (editState is ActivityEditState.Error) {
                        Text(editState.message, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = !saving && !locating && title.isNotBlank() && description.isNotBlank() && place.isNotBlank(),
                    onClick = {
                        onEdit(title.trim(), description.trim(), place.trim(), point)
                    }
                ) { Text(if (saving) "Guardando…" else "Guardar cambios") }
            },
            dismissButton = { TextButton(enabled = !saving, onClick = { editing = false }) { Text("Cancelar") } }
        )
    }
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false; biometricError = null },
            title = { Text("¿Eliminar actividad?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Esta acción no se puede deshacer.")
                    if (biometricError != null) {
                        Text(biometricError!!, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        biometricError = null
                        if (hostActivity != null && canUseBiometrics(context)) {
                            showDeleteDialog = false
                            showBiometricPrompt(
                                activity = hostActivity,
                                title = "Confirmar eliminación",
                                negativeText = "Cancelar",
                                onSuccess = onDelete,
                                onError = { msg ->
                                    biometricError = msg
                                    showDeleteDialog = true
                                }
                            )
                        } else {
                            showDeleteDialog = false
                            onDelete()
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = CoincideTeal)
                ) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteDialog = false; biometricError = null },
                    colors = ButtonDefaults.textButtonColors(contentColor = CoincideHint)
                ) { Text("Cancelar") }
            }
        )
    }
}

private tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}

@Composable
private fun ActivityImage(photo: ImageBitmap?, activityTitle: String) {
    val shape = RoundedCornerShape(14.dp)
    if (photo != null) {
        Image(
            bitmap = photo, contentDescription = "Imagen de la actividad $activityTitle",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().height(180.dp).clip(shape)
        )
    } else {
        Box(
            modifier = Modifier.fillMaxWidth().height(180.dp).clip(shape)
                .background(Brush.linearGradient(listOf(CoincideSoft, CoincideTeal)))
        )
    }
}

@Composable
private fun Avatar(name: String, size: Dp = 38.dp) {
    val initials = name.split(" ").mapNotNull { it.firstOrNull()?.uppercase() }.take(2).joinToString("")
    Box(modifier = Modifier.size(size).clip(CircleShape).background(CoincideSoft),
        contentAlignment = Alignment.Center
    ) { Text(initials, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = CoincideTeal)
    }
}

@Composable
private fun ActivityDetailsCard(activity: ActivityItem) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, shape)
            .border(1.dp, CoincideBorder, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ActivityInfoRow(Icons.Default.DateRange, "Cuándo nos vemos", "${activity.date} · ${activity.time}")
        ActivityInfoRow(Icons.Default.Place, "Punto de encuentro", activity.place)
        activity.meetingPoint?.let { point ->
            ActivityInfoRow(Icons.Default.Place, "Coordenadas del encuentro", point.displayText())
        }
        ActivityInfoRow(Icons.Default.Info, "Costo aproximado por persona", activity.priceRange)
        ActivityInfoRow(Icons.Default.Person,
            "Participación",
            "${activity.confirmed.size} de ${activity.maxParticipants} participantes"
        )
    }
}

@Composable
private fun ActivityInfoRow(icon: ImageVector, label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = CoincideTeal, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column { Text(label, fontSize = 11.sp, color = CoincideHint)
            Text(value, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = CoincideDark)
        }
    }
}

@Composable
private fun PublicVisibilityTag(isPublic: Boolean) {
    val color = CoincideTeal
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(Modifier.size(18.dp)) {
            val stroke = Stroke(width = 1.5.dp.toPx())
            drawCircle(color, style = stroke)
            drawOval(
                color,
                topLeft = Offset(size.width * 0.32f, 0f),
                size = Size(size.width * 0.36f, size.height),
                style = stroke
            )
            drawLine(
                color,
                start = Offset(1.dp.toPx(), size.height / 2f),
                end = Offset(size.width - 1.dp.toPx(), size.height / 2f),
                strokeWidth = 1.5.dp.toPx()
            )
        }
        Text(if (isPublic) "Pública" else "Privada", fontSize = 12.sp, color = color)
    }
}

