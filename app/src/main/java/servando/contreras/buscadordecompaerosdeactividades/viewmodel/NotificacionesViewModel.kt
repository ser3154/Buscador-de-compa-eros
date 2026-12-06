package servando.contreras.buscadordecompaerosdeactividades.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import servando.contreras.buscadordecompaerosdeactividades.CoincideApp
import servando.contreras.buscadordecompaerosdeactividades.domain.model.Notificacion

class NotificacionesViewModel(application: Application) : AndroidViewModel(application) {

    private val repositorio = getApplication<CoincideApp>().repositorio

    val notificaciones: StateFlow<List<Notificacion>?> = repositorio.notificaciones
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val noLeidas: StateFlow<Int> = repositorio.notificacionesNoLeidas
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    fun marcarLeida(id: Long) {
        viewModelScope.launch { repositorio.marcarNotificacionLeida(id) }
    }

    fun marcarTodasLeidas() {
        viewModelScope.launch { repositorio.marcarTodasLeidas() }
    }

    fun responderAmistad(id: Long, aceptar: Boolean) {
        viewModelScope.launch { repositorio.responderSolicitudAmistad(id, aceptar) }
    }
}
