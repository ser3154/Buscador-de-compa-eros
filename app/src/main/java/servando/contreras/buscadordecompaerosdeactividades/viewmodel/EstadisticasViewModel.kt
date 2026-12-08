package servando.contreras.buscadordecompaerosdeactividades.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import servando.contreras.buscadordecompaerosdeactividades.CoincideApp
import servando.contreras.buscadordecompaerosdeactividades.data.ActivityCategories
import servando.contreras.buscadordecompaerosdeactividades.domain.model.PeriodStats
import servando.contreras.buscadordecompaerosdeactividades.domain.model.statsFor
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.MisActividadesRepository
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

class EstadisticasViewModel(misActividades: MisActividadesRepository) : ViewModel() {

    private val periodo = MutableStateFlow(PeriodoEstadisticas.TRES_MESES)
    private val rangoPersonalizado = MutableStateFlow(LocalDate.now().let { hoy -> hoy.minusDays(13) to hoy })
    val uiState: StateFlow<EstadisticasUiState?> =
        combine(misActividades.historial, periodo, rangoPersonalizado) { historial, periodoActual, rango ->
            val (inicio, fin) = fechasDe(periodoActual, rango)
            EstadisticasUiState(
                periodoActual, inicio, fin,
                historial.statsFor(inicio, fin, ActivityCategories.all)
            )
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

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as CoincideApp
                EstadisticasViewModel(app.misActividadesRepository)
            }
        }
    }
}
