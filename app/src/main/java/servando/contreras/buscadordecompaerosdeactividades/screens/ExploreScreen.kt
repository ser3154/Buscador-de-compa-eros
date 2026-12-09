package servando.contreras.buscadordecompaerosdeactividades.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import servando.contreras.buscadordecompaerosdeactividades.R
import servando.contreras.buscadordecompaerosdeactividades.components.CategoryChip
import servando.contreras.buscadordecompaerosdeactividades.components.rememberProfilePhoto
import servando.contreras.buscadordecompaerosdeactividades.data.ActivityCategories
import servando.contreras.buscadordecompaerosdeactividades.domain.model.ActivityItem
import servando.contreras.buscadordecompaerosdeactividades.data.initialsOf
import servando.contreras.buscadordecompaerosdeactividades.ui.theme.*


@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExploreScreen(
    activities: List<ActivityItem>,
    userName: String,
    onNewActivity: () -> Unit,
    onActivityClick: (Int) -> Unit,
    city: String = "",
    photoUri: String? = null
){
    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Todo") }
    val profilePhoto = rememberProfilePhoto(photoUri)

    val categories = ActivityCategories.filter
    Scaffold(
        containerColor = CoincideBackground,
        floatingActionButton = {
            FloatingActionButton(
                onClick = onNewActivity,
                containerColor = CoincidePrimary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Nueva actividad")
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 12.dp)
        ) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Explorar", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = CoincideDark)
                Text("Coincide.", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = CoincideTeal)
            }
            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        if (userName.isBlank()) "Hola" else "Hola, ${userName.substringBefore(" ")}",
                        fontSize = 14.sp, color = CoincideHint
                    )
                    if (city.isNotBlank()) {
                        Text(city, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = CoincideDark)
                    }
                }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(CoincideSoft),
                    contentAlignment = Alignment.Center
                ) {
                    if (profilePhoto != null) {
                        Image(
                            bitmap = profilePhoto,
                            contentDescription = "Foto de perfil",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Text(initialsOf(userName).ifEmpty { "?" }, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = CoincideTeal)
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Text("Hay un plan contigo.", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = CoincideDark)

            Spacer(Modifier.height(14.dp))

            OutlinedTextField(
                value = search,
                onValueChange = { search = it.take(50) },
                placeholder = { Text("Busca una actividad por nombre", fontSize = 15.sp, color = CoincideHint) },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = CoincidePrimary,
                    unfocusedBorderColor = CoincideBorder,
                    focusedTextColor = CoincideDark,
                    unfocusedTextColor = CoincideDark
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(14.dp))
            Text("¿Qué te apetece?", fontSize = 14.sp, color = CoincideHint)
            Spacer(Modifier.height(8.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { cat ->
                    CategoryChip(
                        text = cat,
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat }
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CategoryChip("17–18 oct.")
            }

            Spacer(Modifier.height(20.dp))
            val origin = currentPlanOrigin(activities.any { it.meetingPoint != null })
            val filteredActivities = remember(activities, selectedCategory, search, origin) {
                val from = origin
                activities.filter { activity ->
                    (selectedCategory == "Todo" || activity.category == selectedCategory) &&
                            activity.title.contains(search.trim(), ignoreCase = true)
                }.map { activity ->
                    activity to distanceMeters(from, activity.meetingPoint)
                }.sortedBy { it.second ?: Float.POSITIVE_INFINITY }
            }

            Text("Actividades", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = CoincideDark)
            Spacer(Modifier.height(2.dp))
            Text(
                "${filteredActivities.size} ${if (filteredActivities.size == 1) "plan" else "planes"}" +
                        if (filteredActivities.any { it.second != null }) " · por distancia" else "",
                fontSize = 14.sp,
                color = CoincideHint
            )
            Spacer(Modifier.height(12.dp))

            if (filteredActivities.isEmpty()) {
                Text("No encontramos actividades con esos filtros.", fontSize = 16.sp, color = CoincideHint)
            } else {
                filteredActivities.forEach { (activity, meters) ->
                    ActivityCard(activity, meters, onClick = { onActivityClick(activity.id) })
                    Spacer(Modifier.height(14.dp))
                }
            }

            Spacer(Modifier.height(60.dp))
        }
    }
}

@Composable
private fun ActivityCard(activity: ActivityItem, meters: Float?, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    val photo = rememberProfilePhoto(activity.imageUri, 600)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable{ onClick()}

            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, CoincideBorder, shape)
    ) {
        if (photo != null) {
            Image(
                bitmap = photo,
                contentDescription = "Foto de la actividad ${activity.title}",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .background(Brush.linearGradient(listOf(Color(0xFF8D6E63), Color(0xFFD7B98E))))
            )
        }

        Column(modifier = Modifier.padding(16.dp)) {
            CategoryChip(activity.category)
            Spacer(Modifier.height(10.dp))
            Text("${activity.date} · ${activity.time}", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = CoincideTeal)
            Spacer(Modifier.height(4.dp))
            Text(activity.title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = CoincideDark)
            Spacer(Modifier.height(2.dp))
            Text(placeWithDistance(activity.place, meters), fontSize = 14.sp, color = CoincideHint)
        }
    }
}