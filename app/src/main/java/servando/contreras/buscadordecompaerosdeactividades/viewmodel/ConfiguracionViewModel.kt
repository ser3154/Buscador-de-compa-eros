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
import kotlinx.coroutines.launch
import servando.contreras.buscadordecompaerosdeactividades.CoincideApp
import servando.contreras.buscadordecompaerosdeactividades.domain.model.UserProfile
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.AjustesRepository
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.AuthRepository
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.PerfilRepository
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.SessionRepository

data class ConfiguracionUiState(
    val perfil: UserProfile,
    /** null = seguir el tema del teléfono. */
    val modoOscuro: Boolean?,
    val biometria: Boolean
)

class ConfiguracionViewModel(
    private val perfilRepository: PerfilRepository,
    private val ajustesRepository: AjustesRepository,
    private val authRepository: AuthRepository,
    private val sesion: SessionRepository
) : ViewModel() {

    private val biometria = MutableStateFlow(authRepository.biometricEnabled)

    val uiState: StateFlow<ConfiguracionUiState?> = combine(
        perfilRepository.perfil, ajustesRepository.ajustes, biometria
    ) { perfil, ajustes, biometriaActiva ->
        perfil?.let { ConfiguracionUiState(it, ajustes.modoOscuro, biometriaActiva) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun cambiarModoOscuro(activado: Boolean) {
        viewModelScope.launch { ajustesRepository.cambiarModoOscuro(activado) }
    }

    fun cambiarBiometria(activada: Boolean) {
        authRepository.setBiometricEnabled(activada)
        biometria.value = activada
    }

    /** [alTerminar] recibe null si se guardó, o el mensaje de error. */
    fun guardar(perfil: UserProfile, alTerminar: (String?) -> Unit) {
        viewModelScope.launch { alTerminar(perfilRepository.guardarPerfil(perfil)) }
    }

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
                ConfiguracionViewModel(app.perfilRepository, app.ajustesRepository, app.authRepository, app.sessionRepository)
            }
        }
    }
}
