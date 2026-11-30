package servando.contreras.buscadordecompaerosdeactividades.screens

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import servando.contreras.buscadordecompaerosdeactividades.R
import servando.contreras.buscadordecompaerosdeactividades.componenets.*
import servando.contreras.buscadordecompaerosdeactividades.data.ActivityItem
import servando.contreras.buscadordecompaerosdeactividades.data.ParticipationState
import servando.contreras.buscadordecompaerosdeactividades.data.SampleData
import servando.contreras.buscadordecompaerosdeactividades.ui.theme.*

@Composable
fun ActivityDetailScreen(activityId: Int, onBack: () -> Unit) {
    val activity = SampleData.activities.firstOrNull { it.id == activityId }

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
            ActivityDetailContent(activity, onBack)
        }
    }
}

@Composable
private fun ActivityDetailContent(activity: ActivityItem, onBack: () -> Unit) {

    var participation by remember { mutableStateOf(activity.participation) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showBiometric by remember { mutableStateOf(false) }

    val imageRes = activity.imageRes ?: if (activity.id == 2) R.drawable.profile_cafe_apuntes else null
    ActivityImage(imageRes, activity.title)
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
    Row(verticalAlignment = Alignment.CenterVertically) {
        Avatar(activity.organizerName)
        Spacer(Modifier.width(10.dp))
        Column {
            Text(activity.organizerName, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = CoincideDark)
            Text("Organizador/a", fontSize = 11.sp, color = CoincideHint)
        }
    }
    Spacer(Modifier.height(16.dp))
    Box(Modifier.fillMaxWidth().height(1.dp).background(CoincideBorder))
    Spacer(Modifier.height(16.dp))
    Text("Un paseo, muchas coincidencias.", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = CoincideDark)
    Spacer(Modifier.height(8.dp))
    Text(activity.description, fontSize = 13.sp, lineHeight = 20.sp, color = CoincideDark)
    Spacer(Modifier.height(16.dp))
    ActivityDetailsCard(activity)

    Spacer(Modifier.height(20.dp))
    when (participation) {
        ParticipationState.VISITOR -> PrimaryButton(
            if (activity.requiresApproval) "Solicitar unirme" else "Unirme",
            onClick = {
                participation = if (activity.requiresApproval) ParticipationState.PENDING
                else ParticipationState.PARTICIPANT
            }
        )
        ParticipationState.PENDING -> {
            InfoBanner("Solicitud enviada", "El organizador revisará tu solicitud")
            Spacer(Modifier.height(12.dp))
            OutlineButton("Cancelar solicitud", onClick = { participation = ParticipationState.VISITOR })
        }
        ParticipationState.PARTICIPANT -> {
            InfoBanner("¡Ya formas parte del plan!", "Tu lugar está confirmado")
            Spacer(Modifier.height(12.dp))
            OutlineButton("Abandonar actividad", onClick = { participation = ParticipationState.VISITOR })
        }
        ParticipationState.CREATOR -> {
            SoftButton("Editar actividad", onClick = { /* falta abrir newactivityscreen en modo edicion */ })
            Spacer(Modifier.height(12.dp))
            OutlineButton("Eliminar actividad", onClick = { showDeleteDialog = true })
        }
    }
    Spacer(Modifier.height(16.dp))

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("¿Eliminar actividad?") },
            text = { Text("Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(
                    onClick = { showDeleteDialog = false; showBiometric = true },
                    colors = ButtonDefaults.textButtonColors(contentColor = CoincideTeal)
                ) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteDialog = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = CoincideHint)
                ) { Text("Cancelar") }
            }
        )
    }
    if (showBiometric) {
        AlertDialog(
            onDismissRequest = { showBiometric = false },
            title = { Text("Verifica tu identidad") },
            text = { Text("Coloca tu huella para confirmar que quieres eliminar la actividad") },
            confirmButton = {
                TextButton(
                    onClick = { showBiometric = false; onBack() },
                    colors = ButtonDefaults.textButtonColors(contentColor = CoincideTeal)
                ) { Text("Simular huella") }
            },
            dismissButton = {
                TextButton(
                    onClick = { showBiometric = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = CoincideHint)
                ) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun ActivityImage(imageRes: Int?, activityTitle: String) {
    val shape = RoundedCornerShape(14.dp)
    if (imageRes != null) {
        Image(
            painter = painterResource(imageRes), contentDescription = "Imagen de la actividad $activityTitle",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().height(180.dp).clip(shape)
        )
    } else {
        Box(
            modifier = Modifier.fillMaxWidth().height(180.dp).clip(shape)
                .background(Brush.linearGradient(listOf(Color(0xFF8D6E63), Color(0xFFD7B98E))))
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
        ActivityInfoRow(Icons.Default.Place, "Punto de encuentro", "${activity.place} · ${activity.distance}")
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

