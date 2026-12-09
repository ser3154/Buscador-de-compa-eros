package servando.contreras.buscadordecompaerosdeactividades.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import servando.contreras.buscadordecompaerosdeactividades.CoincideApp
import servando.contreras.buscadordecompaerosdeactividades.domain.model.Amistad
import servando.contreras.buscadordecompaerosdeactividades.domain.model.EstadoAmistad
import servando.contreras.buscadordecompaerosdeactividades.domain.model.PersonaEncontrada
import servando.contreras.buscadordecompaerosdeactividades.domain.model.ResultadoBusqueda
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.AmigosRepository
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.MisActividadesRepository
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.SessionRepository
import servando.contreras.buscadordecompaerosdeactividades.utilities.Filtro

data class AmigosUiState(
    val amigos: List<Amistad> = emptyList(),
    val recibidas: List<Amistad> = emptyList(),
    val enviadas: List<Amistad> = emptyList(),
    val coincidiste: List<String> = emptyList()
)

sealed interface EstadoBusqueda {
    data object Inactiva : EstadoBusqueda
    data object Buscando : EstadoBusqueda
    data class Encontrada(val persona: PersonaEncontrada, val relacion: Amistad? = null) : EstadoBusqueda
    data class Mensaje(val texto: String, val esErrorConexion: Boolean = false) : EstadoBusqueda
}

@OptIn(ExperimentalCoroutinesApi::class)
class AmigosViewModel(
    private val amigos: AmigosRepository,
    private val sesion: SessionRepository,
    misActividades: MisActividadesRepository
) : ViewModel() {

    private val amistades: Flow<List<Amistad>> = sesion.currentUser.flatMapLatest { cuenta ->
        if (cuenta == null) flowOf(emptyList()) else amigos.amistades(cuenta.id)
    }

    val uiState: StateFlow<AmigosUiState> = combine(amistades, misActividades.historial) { lista, historial ->
        val (aceptadas, pendientes) = lista.partition { it.estado == EstadoAmistad.ACEPTADA }
        AmigosUiState(
            amigos = aceptadas.sortedBy { it.nombre.lowercase() },
            recibidas = pendientes.filterNot { it.enviadaPorMi },
            enviadas = pendientes.filter { it.enviadaPorMi },
            coincidiste = historial.flatMap { it.people }
                .groupingBy { it }.eachCount()
                .entries.sortedByDescending { it.value }
                .map { it.key }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AmigosUiState())

    private val busquedaActual = MutableStateFlow<EstadoBusqueda>(EstadoBusqueda.Inactiva)
    private var trabajoBusqueda: Job? = null

    val busqueda: StateFlow<EstadoBusqueda> = combine(busquedaActual, amistades) { estado, lista ->
        if (estado is EstadoBusqueda.Encontrada) {
            estado.copy(relacion = lista.find { it.correo.equals(estado.persona.correo, ignoreCase = true) })
        } else {
            estado
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EstadoBusqueda.Inactiva)

    private val _enviando = MutableStateFlow(false)
    val enviando: StateFlow<Boolean> = _enviando.asStateFlow()

    private val _ocupados = MutableStateFlow<Set<Int>>(emptySet())
    val ocupados: StateFlow<Set<Int>> = _ocupados.asStateFlow()

    private val _aviso = MutableStateFlow<String?>(null)
    val aviso: StateFlow<String?> = _aviso.asStateFlow()

    fun buscar(texto: String) {
        val usuario = Filtro.usuario(texto)
        trabajoBusqueda?.cancel()
        when {
            usuario.isBlank() -> busquedaActual.value = EstadoBusqueda.Mensaje("Escribe el usuario de tu amigo.")
            usuario.length < 3 -> busquedaActual.value = EstadoBusqueda.Mensaje("Los usuarios tienen al menos 3 caracteres.")
            else -> {
                busquedaActual.value = EstadoBusqueda.Buscando
                trabajoBusqueda = viewModelScope.launch {
                    val yo = sesion.currentUser.first()
                    busquedaActual.value = when (val resultado = amigos.buscar(usuario)) {
                        is ResultadoBusqueda.Encontrada ->
                            if (yo != null && resultado.persona.correo.equals(yo.email.trim(), ignoreCase = true)) {
                                EstadoBusqueda.Mensaje("Ese usuario eres tú.")
                            } else {
                                EstadoBusqueda.Encontrada(resultado.persona)
                            }
                        ResultadoBusqueda.NoExiste -> EstadoBusqueda.Mensaje("No encontramos a nadie con el usuario @$usuario.")
                        is ResultadoBusqueda.Error -> EstadoBusqueda.Mensaje(resultado.mensaje, esErrorConexion = true)
                    }
                }
            }
        }
    }

    fun limpiarBusqueda() {
        trabajoBusqueda?.cancel()
        busquedaActual.value = EstadoBusqueda.Inactiva
    }

    fun enviarSolicitud(persona: PersonaEncontrada) {
        if (_enviando.value) return
        _enviando.value = true
        viewModelScope.launch {
            try {
                val yo = sesion.currentUser.first() ?: return@launch
                amigos.enviarSolicitud(yo.id, persona)?.let { _aviso.value = it }
            } finally {
                _enviando.value = false
            }
        }
    }

    fun aceptar(amistadId: Int) = conAmistad(amistadId) { yo -> amigos.aceptar(yo, amistadId) }

    fun eliminar(amistadId: Int) = conAmistad(amistadId) { yo -> amigos.eliminar(yo, amistadId) }

    fun cerrarAviso() {
        _aviso.value = null
    }

    private fun conAmistad(amistadId: Int, accion: suspend (Int) -> Unit) {
        if (amistadId in _ocupados.value) return
        _ocupados.update { it + amistadId }
        viewModelScope.launch {
            try {
                sesion.currentUser.first()?.let { accion(it.id) }
            } finally {
                _ocupados.update { it - amistadId }
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as CoincideApp
                AmigosViewModel(app.amigosRepository, app.sessionRepository, app.misActividadesRepository)
            }
        }
    }
}
