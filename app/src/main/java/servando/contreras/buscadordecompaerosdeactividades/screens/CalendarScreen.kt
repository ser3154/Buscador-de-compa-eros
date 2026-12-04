package servando.contreras.buscadordecompaerosdeactividades.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.*
import servando.contreras.buscadordecompaerosdeactividades.componenets.*
import servando.contreras.buscadordecompaerosdeactividades.viewmodel.CalendarActivityUi
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun CalendarScreen(activities: List<CalendarActivityUi>, onBack: () -> Unit, onExplore: () -> Unit, onOpenActivity: (Int) -> Unit, onRequests: () -> Unit) {
    val today = remember { LocalDate.now() }
    var monthText by rememberSaveable { mutableStateOf(YearMonth.from(today).toString()) }
    var selectedText by rememberSaveable { mutableStateOf(today.toString()) }
    val month = remember(monthText) { YearMonth.parse(monthText) }
    val selectedDate = remember(selectedText) { LocalDate.parse(selectedText) }
    val locale = remember { Locale.forLanguageTag("es-MX") }
    val byDate = remember(activities) { activities.sortedBy { it.dateTimeMillis }.groupBy { it.date } }
    val plans = byDate[selectedDate].orEmpty()
    fun shiftMonth(m: YearMonth) { monthText = m.toString(); selectedText = if (m == YearMonth.from(today)) today.toString() else m.atDay(1).toString() }

    Scaffold(
        containerColor = PlanningColors.background, contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { Column(Modifier.statusBarsPadding()) { PlanningHeader("Mi calendario", onBack) } }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Tus próximos encuentros", color = PlanningColors.ink, fontSize = 25.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold)
            Text("Actividades que organizas o a las que te uniste.", color = PlanningColors.muted, fontSize = 13.sp, lineHeight = 19.sp)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PlanningArrow("‹", "Mes anterior") { shiftMonth(month.minusMonths(1)) }
                Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy", locale)).replaceFirstChar { it.titlecase(locale) }, Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PlanningColors.ink)
                PlanningArrow("›", "Mes siguiente") { shiftMonth(month.plusMonths(1)) }
            }
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, PlanningColors.border)) {
                Column(Modifier.padding(horizontal = 10.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth()) { listOf("L", "M", "M", "J", "V", "S", "D").forEach { Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = PlanningColors.muted) } }
                    val offset = month.atDay(1).dayOfWeek.value - 1
                    repeat((offset + month.lengthOfMonth() + 6) / 7) { week ->
                        Row(Modifier.fillMaxWidth()) { repeat(7) { wd ->
                            val day = week * 7 + wd - offset + 1
                            Box(Modifier.weight(1f).height(44.dp), contentAlignment = Alignment.Center) {
                                if (day in 1..month.lengthOfMonth()) {
                                    val date = month.atDay(day); val isSel = date == selectedDate; val isToday = date == today; val hasPlan = date in byDate
                                    val bg = when { isSel -> PlanningColors.primary; hasPlan -> PlanningColors.soft; else -> Color.Transparent }
                                    val fg = when { isSel -> MaterialTheme.colorScheme.onPrimary; hasPlan -> MaterialTheme.colorScheme.onSecondaryContainer; else -> PlanningColors.ink }
                                    val desc = date.format(DateTimeFormatter.ofPattern("d 'de' MMMM yyyy", locale)) + (if (isToday) ", hoy" else "") + (if (hasPlan) ", con actividades" else "")
                                    Box(Modifier.size(40.dp).clip(CircleShape).background(bg).then(if (isToday && !isSel) Modifier.border(1.5.dp, PlanningColors.primary, CircleShape) else Modifier).clickable { selectedText = date.toString() }.semantics { selected = isSel; contentDescription = desc }, contentAlignment = Alignment.Center) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text("$day", fontSize = 13.sp, lineHeight = 15.sp, color = fg, fontWeight = if (isSel || hasPlan || isToday) FontWeight.Bold else FontWeight.Normal)
                                            if (hasPlan) { Spacer(Modifier.height(2.dp)); Box(Modifier.size(5.dp).clip(CircleShape).background(if (isSel) MaterialTheme.colorScheme.onPrimary else PlanningColors.teal)) }
                                        }
                                    }
                                }
                            }
                        } }
                    }
                    HorizontalDivider(Modifier.padding(top = 4.dp), color = PlanningColors.border)
                    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        LegendDot(PlanningColors.primary, "Día seleccionado"); LegendDot(PlanningColors.soft, "Con actividades", PlanningColors.teal)
                    }
                }
            }
            Text(selectedDate.format(DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", locale)), color = PlanningColors.ink, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold)
            if (plans.isEmpty()) PlanningCard {
                Text("No tienes actividades para este día", color = PlanningColors.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text("Elige otro día o explora nuevos planes.", color = PlanningColors.muted, fontSize = 13.sp)
                PlanningAction("Explorar actividades", onExplore)
            } else plans.forEach { plan -> PlanningCard {
                val dateLabel = selectedDate.format(DateTimeFormatter.ofPattern("EEE d MMM", locale)).replaceFirstChar { it.titlecase(locale) }
                Text("$dateLabel · ${plan.time}", color = PlanningColors.teal, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Text(plan.title, color = PlanningColors.ink, fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold)
                Text(if (plan.distance.isNotBlank()) "${plan.place} · ${plan.distance}" else plan.place, color = PlanningColors.muted, fontSize = 13.sp)
                PlanningBadge(if (plan.isOrganizer) "Organizas" else "Te uniste")
                PlanningAction("Ver actividad", { onOpenActivity(plan.activityId) })
            } }
            PlanningAction("Solicitudes de participación", onRequests, primary = true)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String, dot: Color? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(14.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) { if (dot != null) Box(Modifier.size(5.dp).clip(CircleShape).background(dot)) }
        Text(label, fontSize = 12.sp, color = PlanningColors.muted)
    }
}

@Preview(showBackground = true, widthDp = 402, heightDp = 874)
@Composable
private fun CalendarScreenPreview() {
    val today = LocalDate.now()
    servando.contreras.buscadordecompaerosdeactividades.ui.theme.BuscadorDeCompañerosDeActividadesTheme {
        CalendarScreen(listOf(CalendarActivityUi(1, "Caminata", today, "09:30", 1L, "Parque", "1.2 km", true)), {}, {}, {}, {})
    }
}
