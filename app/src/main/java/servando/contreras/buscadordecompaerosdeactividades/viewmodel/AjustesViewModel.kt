package servando.contreras.buscadordecompaerosdeactividades.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import servando.contreras.buscadordecompaerosdeactividades.CoincideApp
import servando.contreras.buscadordecompaerosdeactividades.domain.model.Ajustes

class AjustesViewModel(application: Application) : AndroidViewModel(application) {

    private val repositorio = getApplication<CoincideApp>().repositorio

    val ajustes: StateFlow<Ajustes?> = repositorio.ajustes
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun cambiarModoOscuro(activado: Boolean) {
        viewModelScope.launch { repositorio.cambiarModoOscuro(activado) }
    }

    fun cambiarBiometria(activada: Boolean) {
        viewModelScope.launch { repositorio.cambiarBiometria(activada) }
    }
}
