package servando.contreras.buscadordecompaerosdeactividades.utilities

import java.time.Duration
import java.time.LocalDateTime

private val mesesCortos = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic")

private fun dosDigitos(numero: Int) = numero.toString().padStart(2, '0')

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
