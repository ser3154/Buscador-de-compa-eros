package servando.contreras.buscadordecompaerosdeactividades.screens

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.saveable.rememberSaveable
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import servando.contreras.buscadordecompaerosdeactividades.componenets.*
import servando.contreras.buscadordecompaerosdeactividades.data.CoincidePickerField
import servando.contreras.buscadordecompaerosdeactividades.data.SampleData
import servando.contreras.buscadordecompaerosdeactividades.ui.theme.*
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

private val dateFormatter = DateTimeFormatter.ofPattern("dd/MM/uuuu")
private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun NewActivityScreen(
    onBack: () -> Unit,
    onPublish: (title: String, category: String, description: String, dateTime: LocalDateTime, place: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var place by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf(false) }
    var dateEpochDay by rememberSaveable { mutableStateOf<Long?>(null) }
    var minutesOfDay by rememberSaveable { mutableStateOf<Int?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val selectedDate = dateEpochDay?.let { LocalDate.ofEpochDay(it) }
    val minutes = minutesOfDay
    val selectedDateTime = if (selectedDate != null && minutes != null)
        LocalDateTime.of(selectedDate, LocalTime.of(minutes / 60, minutes % 60)) else null

    val dateError = if (submitted && selectedDate == null) "Elige la fecha." else null
    val timeError = when {
        !submitted -> null
        minutes == null -> "Elige la hora."
        selectedDateTime != null && selectedDateTime.isBefore(LocalDateTime.now()) ->
            "Elige una fecha y hora futuras."
        else -> null
    }

    val categories = SampleData.activityCategories

    val nameError = if (submitted && name.isBlank()) "Escribe el nombre de la actividad." else null
    val categoryError = if (submitted && category.isBlank()) "Selecciona una categoría." else null
    val descriptionError = if (submitted && description.isBlank()) "Describe la actividad." else null



    val placeError = if (submitted && place.isBlank()) "Indica el lugar de encuentro." else null

    if (showDatePicker) {
        val todayUtc = LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = selectedDate?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),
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
                        dateEpochDay = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                    }
                    showDatePicker = false
                }) { Text("Aceptar") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancelar") } }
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
            dismissButton = { TextButton(onClick = { showTimePicker = false }) { Text("Cancelar") } }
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
            Text("coincide.", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = CoincideTeal)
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
        Text("Comparte tu idea y encuentra a tu gente.", fontSize = 12.sp, color = CoincideHint)
        Spacer(Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.tertiaryContainer, RoundedCornerShape(12.dp))
                .padding(14.dp)
        ) {
            Text(
                "No hace falta un gran plan. Solo ganas de compartirlo.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )
        }

        Spacer(Modifier.height(20.dp))
        Text("El plan", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = CoincideDark)
        Spacer(Modifier.height(12.dp))

        CoincideTextField(
            label = "Nombre de la actividad",
            value = name,
            onValueChange = { name = it },
            placeholder = "Una vuelta al Retiro, sin prisa"
        )
        if (nameError != null) ValidationError(nameError)

        Spacer(Modifier.height(14.dp))
        Text("Categoría", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = CoincideDark)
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
        if (categoryError != null) ValidationError(categoryError)

        Spacer(Modifier.height(14.dp))
        CoincideTextArea(
            label = "Descripción de la actividad",
            value = description,
            onValueChange = { description = it },
            placeholder = "Caminamos por el Retiro a ritmo tranquilo y terminamos con un café...",
            helper = "Cuenta qué harás y qué necesitan saber las personas para participar."
        )
        if (descriptionError != null) ValidationError(descriptionError)

        Spacer(Modifier.height(20.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(CoincideBorder)
        )
        Spacer(Modifier.height(20.dp))

        Text("Cuándo nos vemos", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = CoincideDark)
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
                    value = minutes?.let { LocalTime.of(it / 60, it % 60).format(timeFormatter) }.orEmpty(),
                    placeholder = "Elige la hora",
                    onClick = { showTimePicker = true }
                )
            }
        }
        if (dateError != null) ValidationError(dateError)
        if (timeError != null) ValidationError(timeError)

        Spacer(Modifier.height(12.dp))
        CoincideTextField(
            label = "Lugar",
            value = place,
            onValueChange = { place = it },
            placeholder = "Parque del Retiro, entrada Alfonso XII"
        )
        if (placeError != null) ValidationError(placeError)

        Spacer(Modifier.height(24.dp))
        PrimaryButton("Publicar actividad", onClick = {
            submitted = true
            if (name.isNotBlank() && category.isNotBlank() && description.isNotBlank() &&
                selectedDateTime != null && !selectedDateTime.isBefore(LocalDateTime.now()) && place.isNotBlank()
            ) {
                onPublish(name.trim(), category, description.trim(), selectedDateTime, place.trim())
            }
        })
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun ValidationError(message: String) {
    Spacer(Modifier.height(4.dp))
    Text(message, fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
}
