package servando.contreras.buscadordecompaerosdeactividades.screens

import servando.contreras.buscadordecompaerosdeactividades.components.MeetingPointPicker
import servando.contreras.buscadordecompaerosdeactividades.domain.model.MeetingPoint
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import servando.contreras.buscadordecompaerosdeactividades.components.*
import servando.contreras.buscadordecompaerosdeactividades.components.CoincidePickerField
import servando.contreras.buscadordecompaerosdeactividades.ui.theme.*
import servando.contreras.buscadordecompaerosdeactividades.data.ActivityCategories
import servando.contreras.buscadordecompaerosdeactividades.utilities.Filtro
import servando.contreras.buscadordecompaerosdeactividades.utilities.Validar
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import servando.contreras.buscadordecompaerosdeactividades.domain.model.NewActivityData
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import servando.contreras.buscadordecompaerosdeactividades.components.rememberProfilePhoto
import servando.contreras.buscadordecompaerosdeactividades.utilities.copyToInternalStorage
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val dateFormatter = DateTimeFormatter.ofPattern("dd/MM/uuuu")
private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun NewActivityScreen(
    onBack: () -> Unit,
    onPublish: (NewActivityData) -> Unit,
    isPublishing: Boolean = false,
    publishError: String? = null
) {
    var name by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var point by rememberSaveable { mutableStateOf<MeetingPoint?>(null) }
    var place by rememberSaveable { mutableStateOf("") }
    var locating by remember(place) { mutableStateOf(false) }
    var showErrors by rememberSaveable { mutableStateOf(false) }
    var dateEpochDay by rememberSaveable { mutableStateOf<Long?>(null) }
    var minutesOfDay by rememberSaveable { mutableStateOf<Int?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var maxText by rememberSaveable { mutableStateOf("8") }
    var price by rememberSaveable { mutableStateOf("") }
    var requiresApproval by rememberSaveable { mutableStateOf(false) }
    var isPublic by rememberSaveable { mutableStateOf(true) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var imagePath by rememberSaveable { mutableStateOf<String?>(null) }
    val imageBitmap = rememberProfilePhoto(imagePath, 900)
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            imagePath = withContext(Dispatchers.IO) { copyToInternalStorage(context, uri, "activity_photos") }
        }
    }
    val selectedDate = dateEpochDay?.let { LocalDate.ofEpochDay(it) }
    val minutes = minutesOfDay
    val selectedDateTime = if (selectedDate != null && minutes != null)
        LocalDateTime.of(selectedDate, LocalTime.of(minutes / 60, minutes % 60)) else null

    val categories = ActivityCategories.all

    val nameError = Validar.requerido(name, "el nombre de la actividad")
    val categoryError = if (category.isBlank()) "Elige una categoría." else null
    val descriptionError = Validar.requerido(description, "una descripción")
    val dateError = if (selectedDate == null) "Elige la fecha." else null
    val timeError = when {
        minutes == null -> "Elige la hora."
        selectedDateTime != null && selectedDateTime.isBefore(LocalDateTime.now()) -> "Elige una fecha y hora futuras."
        else -> null
    }
    val placeError = Validar.requerido(place, "el lugar")
    val maxParticipants = maxText.toIntOrNull()
    val maxError =
        if (maxParticipants == null || maxParticipants !in 2..50) "Escribe un cupo entre 2 y 50." else null
    val allValid = listOf(
        nameError,
        categoryError,
        descriptionError,
        dateError,
        timeError,
        placeError,
        maxError
    ).all { it == null }

    if (showDatePicker) {
        val todayUtc = LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = selectedDate?.atStartOfDay(ZoneOffset.UTC)?.toInstant()
                ?.toEpochMilli(),
            yearRange = LocalDate.now().year..(LocalDate.now().year + 2),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= todayUtc
                override fun isSelectableYear(year: Int) = year >= LocalDate.now().year
            }
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let {
                        dateEpochDay = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                            .toEpochDay()
                    }
                    showDatePicker = false
                }) { Text("Aceptar") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showDatePicker = false
                }) { Text("Cancelar") }
            }
        ) { DatePicker(state = pickerState) }
    }

    if (showTimePicker) {
        val startMinutes = minutes ?: (10 * 60)
        val timeState = rememberTimePickerState(
            initialHour = startMinutes / 60,
            initialMinute = startMinutes % 60,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Hora de la actividad") },
            text = {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = timeState)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    minutesOfDay = timeState.hour * 60 + timeState.minute
                    showTimePicker = false
                }) { Text("Aceptar") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showTimePicker = false
                }) { Text("Cancelar") }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CoincideBackground)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BackButton(onClick = onBack)
            Spacer(Modifier.width(12.dp))
            Text(
                "Nueva actividad",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = CoincideDark,
                modifier = Modifier.weight(1f)
            )
            Text("coincide.", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = CoincideTeal)
        }

        Spacer(Modifier.height(20.dp))
        Text(
            "Un buen plan empieza\ncontigo.",
            fontSize = 30.sp,
            lineHeight = 38.sp,
            fontWeight = FontWeight.Bold,
            color = CoincideDark
        )
        Spacer(Modifier.height(8.dp))
        Text("Comparte tu idea y encuentra a tu gente.", fontSize = 15.sp, color = CoincideHint)
        Spacer(Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.tertiaryContainer, RoundedCornerShape(12.dp))
                .padding(14.dp)
        ) {
            Text(
                "No hace falta un gran plan. Solo ganas de compartirlo.",
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )
        }

        Spacer(Modifier.height(20.dp))
        Text("El plan", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = CoincideDark)
        Spacer(Modifier.height(12.dp))

        CoincideTextField(
            label = "Nombre de la actividad",
            value = name,
            onValueChange = { name = Filtro.textoLibre(it, 60) },
            placeholder = "Una vuelta al Retiro, sin prisa",
            isError = showErrors && nameError != null,
            helper = if (showErrors) nameError else null
        )

        Spacer(Modifier.height(14.dp))
        Text("Categoría", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = CoincideDark)
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            categories.forEach { cat ->
                CategoryChip(
                    text = cat,
                    selected = category == cat,
                    onClick = { category = cat }
                )
            }
        }
        if (showErrors && categoryError != null) ValidationError(categoryError)

        Spacer(Modifier.height(14.dp))
        CoincideTextArea(
            label = "Descripción de la actividad",
            value = description,
            onValueChange = { description = Filtro.textoLibre(it, 300) },
            placeholder = "Caminamos por el Retiro a ritmo tranquilo y terminamos con un café...",
            isError = showErrors && descriptionError != null,
            helper = if (showErrors && descriptionError != null) descriptionError
            else "Cuenta qué harás y qué necesitan saber las personas para participar. ${description.length}/300"
        )

        Spacer(Modifier.height(14.dp))
        Text("Foto de la actividad (opcional)", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = CoincideDark)
        Spacer(Modifier.height(8.dp))
        val photoShape = RoundedCornerShape(12.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .clip(photoShape)
                .background(CoincideSoft)
                .border(1.dp, CoincideBorder, photoShape)
                .clickable {
                    galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
            contentAlignment = Alignment.Center
        ) {
            if (imageBitmap != null) {
                Image(
                    bitmap = imageBitmap,
                    contentDescription = "Foto elegida para la actividad",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text("Toca para elegir una foto", fontSize = 15.sp, color = CoincideTeal)
            }
        }
        if (imagePath != null) {
            TextButton(onClick = { imagePath = null }) { Text("Quitar foto") }
        }

        Spacer(Modifier.height(20.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(CoincideBorder)
        )
        Spacer(Modifier.height(20.dp))

        Text(
            "Cuándo nos vemos",
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = CoincideDark
        )
        Spacer(Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.weight(1f)) {
                CoincidePickerField(
                    label = "Fecha",
                    value = selectedDate?.format(dateFormatter).orEmpty(),
                    placeholder = "Elige el día",
                    onClick = { showDatePicker = true }
                )
            }
            Box(Modifier.weight(1f)) {
                CoincidePickerField(
                    label = "Hora",
                    value = minutes?.let { LocalTime.of(it / 60, it % 60).format(timeFormatter) }
                        .orEmpty(),
                    placeholder = "Elige la hora",
                    onClick = { showTimePicker = true }
                )
            }
        }
        if (showErrors && dateError != null) ValidationError(dateError)
        if (showErrors && timeError != null) ValidationError(timeError)

        Spacer(Modifier.height(12.dp))
        CoincideTextField(
            label = "Lugar",
            value = place,
            onValueChange = {
                val updatedPlace = Filtro.lugar(it, 80)
                if (updatedPlace.trim() != place.trim()) point = null
                place = updatedPlace
            },
            placeholder = "Parque del Retiro, entrada Alfonso XII",
            isError = showErrors && placeError != null,
            helper = if (showErrors) placeError else null
        )
        key(place) {
            MeetingPointPicker(point, place.isNotBlank(), locating, { locating = it }) { point = it }
        }

        Spacer(Modifier.height(20.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(CoincideBorder))
        Spacer(Modifier.height(20.dp))
        Text("Detalles", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = CoincideDark)
        Spacer(Modifier.height(12.dp))

        CoincideTextField(
            label = "Cupo máximo (contándote a ti)",
            value = maxText,
            onValueChange = { maxText = it.filter(Char::isDigit).take(2) },
            placeholder = "8",
            keyboardType = KeyboardType.Number,
            isError = showErrors && maxError != null,
            helper = if (showErrors && maxError != null) maxError else "Entre 2 y 50 personas."
        )
        Spacer(Modifier.height(14.dp))
        CoincideTextField(
            label = "Costo aproximado por persona (opcional)",
            value = price,
            onValueChange = { price = it.filter(Char::isDigit).take(5) },
            placeholder = "Ej. 60 (en MXN)",
            keyboardType = KeyboardType.Number,
            helper = "Déjalo vacío si es gratis."
        )
        Spacer(Modifier.height(16.dp))
        SwitchRow(
            "Requiere aprobación",
            "Las personas envían solicitud y tú decides quién entra.",
            requiresApproval
        ) { requiresApproval = it }
        Spacer(Modifier.height(12.dp))
        SwitchRow(
            "Actividad pública",
            "Si la desactivas, solo tú la verás en Explorar.",
            isPublic
        ) { isPublic = it }


        if (publishError != null) {
            Spacer(Modifier.height(12.dp))
            Text(publishError, fontSize = 14.sp, color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(24.dp))
        PrimaryButton(
            text = if (isPublishing) "Publicando..." else "Publicar actividad",
            enabled = !locating && !isPublishing,
            onClick = {
            showErrors = true
            if (allValid && selectedDateTime != null && maxParticipants != null) {
                val cost = price.toIntOrNull()?.takeIf { it > 0 }?.let { "\$$it MXN" }.orEmpty()
                onPublish(
                    NewActivityData(
                        title = name.trim(),
                        category = category,
                        description = description.trim(),
                        dateTime = selectedDateTime,
                        place = place.trim(),
                        meetingPoint = point,
                        maxParticipants = maxParticipants,
                        requiresApproval = requiresApproval,
                        isPublic = isPublic,
                        priceRange = cost,
                        imageUri = imagePath
                    )
                )
            }
        })
    }
}
    @Composable
    private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
        Row(
            Modifier.fillMaxWidth().toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = CoincideDark)
                Text(subtitle, fontSize = 13.sp, color = CoincideHint)
            }
            Spacer(Modifier.width(12.dp))
            Switch(checked = checked, onCheckedChange = null)
        }
    }


@Composable
private fun ValidationError(message: String) {
    Spacer(Modifier.height(4.dp))
    Text(message, fontSize = 14.sp, color = MaterialTheme.colorScheme.error)
}
