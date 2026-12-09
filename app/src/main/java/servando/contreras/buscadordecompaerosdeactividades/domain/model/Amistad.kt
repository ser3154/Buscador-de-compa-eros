package servando.contreras.buscadordecompaerosdeactividades.domain.model

enum class EstadoAmistad { PENDIENTE, ACEPTADA }

data class Amistad(
    val id: Int,
    val personaId: Int,
    val nombre: String,
    val usuario: String,
    val correo: String,
    val estado: EstadoAmistad,
    val enviadaPorMi: Boolean,
    val fechaMillis: Long,
    val fotoUri: String? = null
)

data class PersonaEncontrada(
    val nombre: String,
    val usuario: String,
    val correo: String
)

sealed interface ResultadoBusqueda {
    data class Encontrada(val persona: PersonaEncontrada) : ResultadoBusqueda
    data object NoExiste : ResultadoBusqueda
    data class Error(val mensaje: String) : ResultadoBusqueda
}
