package servando.contreras.buscadordecompaerosdeactividades.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import servando.contreras.buscadordecompaerosdeactividades.CoincideApp
import servando.contreras.buscadordecompaerosdeactividades.domain.model.Ajustes
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.AjustesRepository

/** Lo usa MainActivity para saber si pinta la app en modo oscuro. */
class AjustesViewModel(ajustesRepository: AjustesRepository) : ViewModel() {

    val ajustes: StateFlow<Ajustes?> = ajustesRepository.ajustes
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as CoincideApp
                AjustesViewModel(app.ajustesRepository)
            }
        }
    }
}
