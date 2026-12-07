package servando.contreras.buscadordecompaerosdeactividades.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import servando.contreras.buscadordecompaerosdeactividades.CoincideApp
import servando.contreras.buscadordecompaerosdeactividades.data.PeriodStats
import servando.contreras.buscadordecompaerosdeactividades.data.statsFor
import java.time.LocalDate

enum class PeriodoEstadisticas(val etiqueta: String) {
    SIETE_DIAS("7 días"),
    TREINTA_DIAS("30 días"),
    TRES_MESES("3 meses"),
    ESTE_ANIO("Este año"),
    PERSONALIZADO("Personalizado")
}

data class EstadisticasUiState(
    val periodo: PeriodoEstadisticas,
    val inicio: LocalDate,
    val fin: LocalDate,
    val stats: PeriodStats
)

class EstadisticasViewModel(application: Application) : AndroidViewModel(application) {

    private val repositorio = getApplication<CoincideApp>().repositorio

    private val periodo = MutableStateFlow(PeriodoEstadisticas.TRES_MESES)
    private val rangoPersonalizado = MutableStateFlow(LocalDate.now().let { it.minusDays(13) to it })
    val uiState: StateFlow<EstadisticasUiState?> =
        combine(repositorio.historial, periodo, rangoPersonalizado) { actividades, periodoActual, rango ->
            val (inicio, fin) = fechasDe(periodoActual, rango)
            EstadisticasUiState(periodoActual, inicio, fin, actividades.statsFor(inicio, fin))
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun elegirPeriodo(nuevo: PeriodoEstadisticas) {
        periodo.value = nuevo
    }

    fun elegirRango(inicio: LocalDate, fin: LocalDate) {
        rangoPersonalizado.value = inicio to fin
        periodo.value = PeriodoEstadisticas.PERSONALIZADO
    }

    private fun fechasDe(
        periodo: PeriodoEstadisticas,
        personalizado: Pair<LocalDate, LocalDate>
    ): Pair<LocalDate, LocalDate> {
        val hoy = LocalDate.now()
        return when (periodo) {
            PeriodoEstadisticas.SIETE_DIAS -> hoy.minusDays(6) to hoy
            PeriodoEstadisticas.TREINTA_DIAS -> hoy.minusDays(29) to hoy
            PeriodoEstadisticas.TRES_MESES -> hoy.minusMonths(3).plusDays(1) to hoy
            PeriodoEstadisticas.ESTE_ANIO -> hoy.withDayOfYear(1) to hoy
            PeriodoEstadisticas.PERSONALIZADO -> personalizado
        }
    }
}
