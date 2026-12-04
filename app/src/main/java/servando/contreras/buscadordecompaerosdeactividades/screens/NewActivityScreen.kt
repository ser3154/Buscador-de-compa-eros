package servando.contreras.buscadordecompaerosdeactividades.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.input.KeyboardType
import servando.contreras.buscadordecompaerosdeactividades.utilities.Filtro
import servando.contreras.buscadordecompaerosdeactividades.utilities.MascaraDigitos
import servando.contreras.buscadordecompaerosdeactividades.utilities.Validar
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import servando.contreras.buscadordecompaerosdeactividades.componenets.*
import servando.contreras.buscadordecompaerosdeactividades.data.SampleData
import servando.contreras.buscadordecompaerosdeactividades.ui.theme.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewActivityScreen(
    onBack: () -> Unit,
    onPublish: () -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var dateTimeDigits by rememberSaveable { mutableStateOf("") }
    var place by rememberSaveable { mutableStateOf("") }
    var showErrors by rememberSaveable { mutableStateOf(false) }

    val nameError = Validar.requerido(name, "el nombre de la actividad")
    val categoryError = if (category.isEmpty()) "Elige una categoría." else null
    val descriptionError = Validar.requerido(description, "una descripción")
    val dateTimeError = Validar.fechaHoraFutura(dateTimeDigits)
    val placeError = Validar.requerido(place, "el lugar")
    val allValid = listOf(nameError, categoryError, descriptionError, dateTimeError, placeError).all { it == null }

    val categories = SampleData.activityCategories

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CoincideBackground)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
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
            fontSize = 26.sp,
            lineHeight = 32.sp,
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
        if (showErrors && categoryError != null) {
            Spacer(Modifier.height(4.dp))
            Text(categoryError, fontSize = 14.sp, color = MaterialTheme.colorScheme.error)
        }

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

        Spacer(Modifier.height(20.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(CoincideBorder)
        )
        Spacer(Modifier.height(20.dp))

        Text("Cuándo nos vemos", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = CoincideDark)
        Spacer(Modifier.height(12.dp))

        CoincideTextField(
            label = "Fecha y hora",
            value = dateTimeDigits,
            onValueChange = { dateTimeDigits = Filtro.soloDigitos(it, 12) },
            placeholder = "DD / MM / AAAA · HH:MM",
            keyboardType = KeyboardType.Number,
            visualTransformation = MascaraDigitos.FECHA_HORA,
            isError = showErrors && dateTimeError != null,
            helper = if (showErrors && dateTimeError != null) dateTimeError else "Solo números: día, mes, año, hora y minutos."
        )
        Spacer(Modifier.height(12.dp))
        CoincideTextField(
            label = "Lugar",
            value = place,
            onValueChange = { place = Filtro.lugar(it, 80) },
            placeholder = "Parque del Retiro, entrada Alfonso XII",
            isError = showErrors && placeError != null,
            helper = if (showErrors) placeError else null
        )

        Spacer(Modifier.height(24.dp))
        PrimaryButton("Publicar actividad", onClick = {
            showErrors = true
            if (allValid) onPublish()
        })
        Spacer(Modifier.height(16.dp))
    }
}
