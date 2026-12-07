package servando.contreras.buscadordecompaerosdeactividades.data

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

data class PastActivity(
    val date: LocalDate,
    val title: String,
    val category: String,
    val organized: Boolean,
    val people: List<String>
)

data class MonthStat(val month: YearMonth, val joined: Int, val organized: Int) {
    val total get() = joined + organized
}

data class CategoryStat(val category: String, val count: Int, val percent: Int)

data class PeriodStats(
    val total: Int,
    val organized: Int,
    val joined: Int,
    val previousTotal: Int,
    val categories: List<CategoryStat>,
    val months: List<MonthStat>,
    val newPeople: List<String>,
    val previousNewPeople: Int,
    val topCompanion: Pair<String, Int>?
) {
    fun percentOf(count: Int) = if (total == 0) 0 else (count * 100f / total).roundToInt()
}


fun List<PastActivity>.between(start: LocalDate, end: LocalDate) = filter { it.date in start..end }

fun List<PastActivity>.statsFor(start: LocalDate, end: LocalDate): PeriodStats {
    val firstMet: Map<String, LocalDate> = sortedBy { it.date }
        .flatMap { activity -> activity.people.map { it to activity.date } }
        .groupBy({ it.first }, { it.second })
        .mapValues { (_, dates) -> dates.first() }

    val inRange = between(start, end)
    val days = ChronoUnit.DAYS.between(start, end) + 1
    val previousEnd = start.minusDays(1)
    val previousStart = previousEnd.minusDays(days - 1)

    val total = inRange.size
    val organized = inRange.count { it.organized }
    val categories = ActivityCategories.all.map { category ->
        val count = inRange.count { it.category == category }
        CategoryStat(category, count, if (total == 0) 0 else (count * 100f / total).roundToInt())
    }

    val months = generateSequence(YearMonth.from(start)) { it.plusMonths(1) }
        .takeWhile { it <= YearMonth.from(end) }
        .map { month ->
            val ofMonth = inRange.filter { YearMonth.from(it.date) == month }
            MonthStat(month, ofMonth.count { !it.organized }, ofMonth.count { it.organized })
        }.toList().takeLast(12)

    val newPeople = firstMet.filterValues { it in start..end }.entries
        .sortedBy { it.value }.map { it.key }
    val previousNewPeople = firstMet.values.count { it in previousStart..previousEnd }

    val topCompanion = inRange.flatMap { it.people }
        .groupingBy { it }.eachCount()
        .maxWithOrNull(compareBy<Map.Entry<String, Int>> { it.value }
            .thenByDescending { firstMet[it.key] })
        ?.toPair()

    return PeriodStats(
        total = total,
        organized = organized,
        joined = total - organized,
        previousTotal = between(previousStart, previousEnd).size,
        categories = categories,
        months = months,
        newPeople = newPeople,
        previousNewPeople = previousNewPeople,
        topCompanion = topCompanion
    )
}

fun initialsOf(name: String) = name.split(" ").filter { it.isNotBlank() }.take(2)
    .joinToString("") { it.first().uppercase() }
