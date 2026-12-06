package servando.contreras.buscadordecompaerosdeactividades.domain.model

data class Ajustes(
    val modoOscuro: Boolean? = null,
    val biometria: Boolean = true,
    val usuarioActivoId: Long? = null
)
