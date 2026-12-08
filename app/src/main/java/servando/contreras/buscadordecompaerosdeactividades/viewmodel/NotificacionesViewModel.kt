package servando.contreras.buscadordecompaerosdeactividades.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import servando.contreras.buscadordecompaerosdeactividades.CoincideApp
import servando.contreras.buscadordecompaerosdeactividades.domain.model.Notificacion
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.NotificacionesRepository

class NotificacionesViewModel(private val repositorio: NotificacionesRepository) : ViewModel() {

    val notificaciones: StateFlow<List<Notificacion>?> = repositorio.notificaciones
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val noLeidas: StateFlow<Int> = repositorio.noLeidas
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    fun marcarLeida(notificacion: Notificacion) {
        viewModelScope.launch { repositorio.marcarLeida(notificacion) }
    }

    fun marcarTodasLeidas() {
        viewModelScope.launch { repositorio.marcarTodasLeidas() }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as CoincideApp
                NotificacionesViewModel(app.notificacionesRepository)
            }
        }
    }
}
