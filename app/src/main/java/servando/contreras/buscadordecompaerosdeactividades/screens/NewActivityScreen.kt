package servando.contreras.buscadordecompaerosdeactividades.screens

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
import servando.contreras.buscadordecompaerosdeactividades.data.SampleData
import servando.contreras.buscadordecompaerosdeactividades.ui.theme.*
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

private val activityDateTimeFormatter = DateTimeFormatter
    .ofPattern("dd/MM/uuuu'-'HH:mm")
    .withResolverStyle(ResolverStyle.STRICT)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewActivityScreen(
    onBack: () -> Unit,
    onPublish: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var dateTime by remember { mutableStateOf("") }
    var place by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf(false) }

    val categories = SampleData.activityCategories
    val parsedDateTime = runCatching {
        LocalDateTime.parse(dateTime.replace(" ", ""), activityDateTimeFormatter)
    }.getOrNull()

    val nameError = if (submitted && name.isBlank()) "Escribe el nombre de la actividad." else null
    val categoryError = if (submitted && category.isBlank()) "Selecciona una categoría." else null
    val descriptionError = if (submitted && description.isBlank()) "Describe la actividad." else null

    val dateTimeError = when {
        !submitted -> null
        dateTime.isBlank() -> "Indica la fecha y la hora."
        parsedDateTime == null -> "Usa el formato dd / MM / aaaa-HH:mm."
        parsedDateTime.isBefore(LocalDateTime.now()) -> "Elige una fecha y hora futuras."
        else -> null
    }

    val placeError = if (submitted && place.isBlank()) "Indica el lugar de encuentro." else null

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

        CoincideTextField(
            label = "Fecha y hora",
            value = dateTime,
            onValueChange = { dateTime = it },
            placeholder = "24 / 10 / 2026 · 10:00"
        )
        if (dateTimeError != null) ValidationError(dateTimeError)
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
                parsedDateTime != null && !parsedDateTime.isBefore(LocalDateTime.now()) && place.isNotBlank()
            ) {onPublish()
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
