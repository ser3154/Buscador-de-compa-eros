package servando.contreras.buscadordecompaerosdeactividades.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import servando.contreras.buscadordecompaerosdeactividades.components.*
import servando.contreras.buscadordecompaerosdeactividades.domain.model.CalendarActivity
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalendarScreen(
    activities: List<CalendarActivity>,
    onBack: () -> Unit,
    onExplore: () -> Unit,
    onOpenActivity: (Int) -> Unit,
    onRequests: () -> Unit,
    isLoading: Boolean = false,
    errorMessage: String? = null,
    onRetry: () -> Unit = {}
) {
    var today by remember { mutableStateOf(LocalDate.now()) }
    var monthText by rememberSaveable { mutableStateOf(YearMonth.from(today).toString()) }
    var selectedText by rememberSaveable { mutableStateOf(today.toString()) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val now = LocalDate.now()
                if (now != today) today = now
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(today) {
        val now = LocalDateTime.now()
        val nextMidnight = today.plusDays(1).atStartOfDay()
        val millis = Duration.between(now, nextMidnight).toMillis().coerceAtLeast(1_000L)
        delay(millis + 500L)
        today = LocalDate.now()
    }

    val month = remember(monthText) { YearMonth.parse(monthText) }
    val selectedDate = remember(selectedText) { LocalDate.parse(selectedText) }
    val locale = remember { Locale.forLanguageTag("es-MX") }

    val activitiesByDate = remember(activities) {
        activities.sortedBy { it.dateTimeMillis }.groupBy { it.date }
    }
    val selectedPlans = activitiesByDate[selectedDate].orEmpty()
    val origin = currentPlanOrigin(selectedPlans.any { it.meetingPoint != null })

    fun changeMonth(targetMonth: YearMonth) {
        monthText = targetMonth.toString()
        selectedText = if (targetMonth == YearMonth.from(today)) {
            today.toString()
        } else {
            targetMonth.atDay(1).toString()
        }
    }

    Scaffold(
        containerColor = PlanningColors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column(Modifier.statusBarsPadding()) {
                PlanningHeader("Mi calendario", onBack)
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Tus próximos encuentros",
                        color = PlanningColors.ink,
                        fontSize = 25.sp,
                        lineHeight = 32.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Actividades que organizas o a las que te uniste.",
                        color = PlanningColors.muted,
                        fontSize = 16.sp,
                        lineHeight = 23.sp
                    )
                }
            }

            item(key = "month-nav") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PlanningArrow("‹", "Mes anterior") { changeMonth(month.minusMonths(1)) }
                    Text(
                        month.format(DateTimeFormatter.ofPattern("MMMM yyyy", locale))
                            .replaceFirstChar { it.titlecase(locale) },
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = PlanningColors.ink
                    )
                    PlanningArrow("›", "Mes siguiente") { changeMonth(month.plusMonths(1)) }
                }
            }

            item(key = "calendar-grid") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, PlanningColors.border)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(Modifier.fillMaxWidth()) {
                            listOf("L", "M", "M", "J", "V", "S", "D").forEach { dayLabel ->
                                Text(
                                    dayLabel,
                                    modifier = Modifier.weight(1f),
                                    textAlign = TextAlign.Center,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PlanningColors.muted
                                )
                            }
                        }

                        val offset = month.atDay(1).dayOfWeek.value - 1
                        val weeks = (offset + month.lengthOfMonth() + 6) / 7
                        repeat(weeks) { week ->
                            Row(Modifier.fillMaxWidth()) {
                                repeat(7) { weekday ->
                                    val day = week * 7 + weekday - offset + 1
                                    Box(
                                        modifier = Modifier.weight(1f).height(44.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (day in 1..month.lengthOfMonth()) {
                                            val date = month.atDay(day)
                                            CalendarDayCell(
                                                day = day,
                                                date = date,
                                                isSelected = date == selectedDate,
                                                isToday = date == today,
                                                hasPlan = activitiesByDate.containsKey(date),
                                                locale = locale,
                                                onSelect = { selectedText = date.toString() }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(modifier = Modifier.padding(top = 4.dp), color = PlanningColors.border)
                        FlowRow(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CalendarLegendItem(PlanningColors.primary, "Día seleccionado")
                            CalendarLegendItem(PlanningColors.soft, "Con actividades", PlanningColors.teal)
                        }
                    }
                }
            }

            item(key = "selected-date") {
                Text(
                    selectedDate.format(DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", locale)),
                    color = PlanningColors.ink,
                    fontSize = 20.sp,
                    lineHeight = 26.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            if (errorMessage != null) {
                item(key = "error") {
                    PlanningCard {
                        Text(errorMessage, color = MaterialTheme.colorScheme.error, fontSize = 16.sp)
                        PlanningAction("Reintentar", onRetry, outlined = true)
                    }
                }
            } else if (isLoading) {
                item(key = "loading") {
                    Box(Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = PlanningColors.primary)
                    }
                }
            } else if (selectedPlans.isEmpty()) {
                item(key = "empty") {
                    PlanningCard {
                        Text(
                            "No tienes actividades para este día",
                            color = PlanningColors.ink,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Elige otro día o explora nuevos planes.",
                            color = PlanningColors.muted,
                            fontSize = 16.sp
                        )
                        PlanningAction("Explorar actividades", onExplore)
                    }
                }
            } else {
                items(selectedPlans, key = { it.activityId }) { plan ->
                    PlanningCard {
                        val dateLabel = selectedDate
                            .format(DateTimeFormatter.ofPattern("EEE d MMM", locale))
                            .replaceFirstChar { it.titlecase(locale) }
                        Text("$dateLabel · ${plan.time}", color = PlanningColors.teal, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Text(plan.title, color = PlanningColors.ink, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold)
                        Text(
                            placeWithDistance(plan.place, distanceMeters(origin, plan.meetingPoint)),
                            color = PlanningColors.muted,
                            fontSize = 16.sp
                        )
                        PlanningBadge(if (plan.isOrganizer) "Organizas" else "Te uniste")
                        PlanningAction("Ver actividad", { onOpenActivity(plan.activityId) })
                    }
                }
            }

            item(key = "requests-action") {
                Column {
                    PlanningAction("Solicitudes de participación", onRequests, primary = true)
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    day: Int,
    date: LocalDate,
    isSelected: Boolean,
    isToday: Boolean,
    hasPlan: Boolean,
    locale: Locale,
    onSelect: () -> Unit
) {
    val containerColor = when {
        isSelected -> PlanningColors.primary
        hasPlan -> PlanningColors.soft
        else -> Color.Transparent
    }
    val contentColor = when {
        isSelected -> MaterialTheme.colorScheme.onPrimary
        hasPlan -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> PlanningColors.ink
    }
    val description = date.format(DateTimeFormatter.ofPattern("d 'de' MMMM yyyy", locale)) +
        (if (isToday) ", hoy" else "") +
        (if (hasPlan) ", con actividades" else "")

    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(containerColor)
            .then(if (isToday && !isSelected) Modifier.border(1.5.dp, PlanningColors.primary, CircleShape) else Modifier)
            .clickable(onClick = onSelect)
            .semantics {
                selected = isSelected
                contentDescription = description
            },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "$day",
                fontSize = 16.sp,
                lineHeight = 18.sp,
                color = contentColor,
                fontWeight = if (isSelected || hasPlan || isToday) FontWeight.Bold else FontWeight.Normal
            )
            if (hasPlan) {
                Spacer(Modifier.height(2.dp))
                Box(
                    Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) MaterialTheme.colorScheme.onPrimary else PlanningColors.teal)
                )
            }
        }
    }
}

@Composable
private fun CalendarLegendItem(color: Color, label: String, dotColor: Color? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(14.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
            if (dotColor != null) {
                Box(Modifier.size(5.dp).clip(CircleShape).background(dotColor))
            }
        }
        Text(label, fontSize = 15.sp, color = PlanningColors.muted)
    }
}

@Preview(showBackground = true, widthDp = 402, heightDp = 874)
@Composable
private fun CalendarScreenPreview() {
    val today = LocalDate.now()
    servando.contreras.buscadordecompaerosdeactividades.ui.theme.BuscadorDeCompañerosDeActividadesTheme {
        CalendarScreen(
            activities = listOf(
                CalendarActivity(1, "Caminata por el parque", today, "09:30", 1L, "Entrada principal", "1.2 km", true),
                CalendarActivity(2, "Café, apuntes y foco", today, "16:30", 2L, "Café La Bicicleta", "0.8 km", false)
            ),
            onBack = {},
            onExplore = {},
            onOpenActivity = {},
            onRequests = {}
        )
    }
}
