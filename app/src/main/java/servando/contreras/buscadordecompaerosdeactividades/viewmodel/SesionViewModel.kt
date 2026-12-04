package servando.contreras.buscadordecompaerosdeactividades.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import servando.contreras.buscadordecompaerosdeactividades.CoincideApp
import servando.contreras.buscadordecompaerosdeactividades.data.NuevaCuenta

data class SesionUiState(
    val cargando: Boolean = false,
    val error: String? = null
)

class SesionViewModel(application: Application) : AndroidViewModel(application) {

    private val repositorio = getApplication<CoincideApp>().repositorio

    private val _estado = MutableStateFlow(SesionUiState())
    val estado: StateFlow<SesionUiState> = _estado.asStateFlow()

    fun iniciarSesion(correo: String, contrasena: String) = ejecutar {
        repositorio.iniciarSesion(correo, contrasena)
    }

    fun registrar(cuenta: NuevaCuenta) = ejecutar { repositorio.registrar(cuenta) }

    fun cerrarSesion() {
        viewModelScope.launch { repositorio.cerrarSesion() }
    }

    fun sincronizarCuenta(nombre: String, usuario: String, correo: String, fotoUri: String?) {
        viewModelScope.launch { repositorio.sincronizarCuenta(nombre, usuario, correo, fotoUri) }
    }

    fun limpiarError() {
        _estado.value = _estado.value.copy(error = null)
    }

    private fun ejecutar(accion: suspend () -> String?) {
        if (_estado.value.cargando) return
        _estado.value = SesionUiState(cargando = true)
        viewModelScope.launch {
            val error = accion()
            _estado.value = SesionUiState(cargando = false, error = error)
        }
    }
}
