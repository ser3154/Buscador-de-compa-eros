package servando.contreras.buscadordecompaerosdeactividades.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import servando.contreras.buscadordecompaerosdeactividades.CoincideApp
import servando.contreras.buscadordecompaerosdeactividades.data.ActivityHistory
import servando.contreras.buscadordecompaerosdeactividades.data.PastActivity
import servando.contreras.buscadordecompaerosdeactividades.domain.model.UserProfile
import servando.contreras.buscadordecompaerosdeactividades.data.between

class PerfilViewModel(application: Application) : AndroidViewModel(application) {

    private val repositorio = getApplication<CoincideApp>().repositorio

    val perfil: StateFlow<UserProfile?> = repositorio.perfil
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val historialReciente: StateFlow<List<PastActivity>> = repositorio.historial
        .map { it.between(hace3Meses, hoy) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun guardarPerfil(perfil: UserProfile, alTerminar: (String?) -> Unit) {
        viewModelScope.launch { alTerminar(repositorio.guardarPerfil(perfil)) }
    }

    private companion object {
        val hoy = ActivityHistory.today
        val hace3Meses = hoy.minusMonths(3).plusDays(1)
    }
}
