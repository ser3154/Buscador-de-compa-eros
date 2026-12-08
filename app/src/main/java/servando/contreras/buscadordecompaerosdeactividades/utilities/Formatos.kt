package servando.contreras.buscadordecompaerosdeactividades.utilities

import java.time.Duration
import java.time.LocalDateTime

private val mesesCortos = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic")

private val diasCortos = listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom")

private fun dosDigitos(numero: Int) = numero.toString().padStart(2, '0')

/** "Hoy · 18:00", "Mañana · 09:30" o "Sáb 24 oct · 10:00". */
fun fechaCorta(fechaHora: LocalDateTime, ahora: LocalDateTime = LocalDateTime.now()): String {
    val dia = when (fechaHora.toLocalDate()) {
        ahora.toLocalDate() -> "Hoy"
        ahora.toLocalDate().plusDays(1) -> "Mañana"
        else -> "${diasCortos[fechaHora.dayOfWeek.value - 1]} ${fechaHora.dayOfMonth} ${mesesCortos[fechaHora.monthValue - 1]}"
    }
    return "$dia · ${dosDigitos(fechaHora.hour)}:${dosDigitos(fechaHora.minute)}"
}

fun tiempoRelativo(fechaHora: LocalDateTime, ahora: LocalDateTime = LocalDateTime.now()): String {
    val minutos = Duration.between(fechaHora, ahora).toMinutes()
    val hora = "${dosDigitos(fechaHora.hour)}:${dosDigitos(fechaHora.minute)}"
    return when {
        minutos < 1 -> "Ahora"
        minutos < 60 -> "Hace $minutos min"
        fechaHora.toLocalDate() == ahora.toLocalDate() -> "Hace ${minutos / 60} h"
        fechaHora.toLocalDate() == ahora.toLocalDate().minusDays(1) -> "Ayer · $hora"
        else -> "${fechaHora.dayOfMonth} ${mesesCortos[fechaHora.monthValue - 1]} · $hora"
    }
}

fun grupoDeFecha(fechaHora: LocalDateTime, ahora: LocalDateTime = LocalDateTime.now()): String = when (fechaHora.toLocalDate()) {
    ahora.toLocalDate() -> "Hoy"
    ahora.toLocalDate().minusDays(1) -> "Ayer"
    else -> "Anteriores"
}
