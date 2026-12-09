package servando.contreras.buscadordecompaerosdeactividades.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import servando.contreras.buscadordecompaerosdeactividades.CoincideApp
import servando.contreras.buscadordecompaerosdeactividades.domain.model.PastActivity
import servando.contreras.buscadordecompaerosdeactividades.domain.model.UpcomingActivity
import servando.contreras.buscadordecompaerosdeactividades.domain.model.UserProfile
import servando.contreras.buscadordecompaerosdeactividades.domain.model.between
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.MisActividadesRepository
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.PerfilRepository
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.SessionRepository
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import servando.contreras.buscadordecompaerosdeactividades.domain.model.EstadoAmistad
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.AmigosRepository

data class PerfilUiState(
    val perfil: UserProfile,
    /** Planes de los últimos 3 meses, del más reciente al más viejo. */
    val historialReciente: List<PastActivity>,
    val proximas: List<UpcomingActivity>,
    val solicitudesAmistad: Int
)

@OptIn(ExperimentalCoroutinesApi::class)
class PerfilViewModel(
    perfilRepository: PerfilRepository,
    misActividades: MisActividadesRepository,
    private val sesion: SessionRepository,
    amigos: AmigosRepository
) : ViewModel() {

    private val solicitudesAmistad = sesion.currentUser.flatMapLatest { cuenta ->
        if (cuenta == null) flowOf(0)
        else amigos.amistades(cuenta.id).map { lista ->
            lista.count { it.estado == EstadoAmistad.PENDIENTE && !it.enviadaPorMi }
        }
    }

    val uiState: StateFlow<PerfilUiState?> = combine(
        perfilRepository.perfil, misActividades.historial, misActividades.proximas, solicitudesAmistad
    ) { perfil, historial, proximas, solicitudes ->
        perfil?.let {
            val hoy = LocalDate.now()
            PerfilUiState(
                perfil = it,
                historialReciente = historial.between(hoy.minusMonths(3).plusDays(1), hoy),
                proximas = proximas,
                solicitudesAmistad = solicitudes
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun cerrarSesion(alTerminar: () -> Unit) {
        viewModelScope.launch {
            sesion.closeSession()
            alTerminar()
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as CoincideApp
                PerfilViewModel(app.perfilRepository, app.misActividadesRepository, app.sessionRepository, app.amigosRepository)
            }
        }
    }
}
