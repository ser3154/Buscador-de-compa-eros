package servando.contreras.buscadordecompaerosdeactividades.model.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import servando.contreras.buscadordecompaerosdeactividades.data.Ajustes

@Entity(tableName = "ajustes")
data class AjustesEntity(
    @PrimaryKey val id: Int = ID_UNICO,
    val modoOscuro: Boolean? = null,
    val biometria: Boolean = true,
    val usuarioActivoId: Long? = null
) {
    companion object {
        const val ID_UNICO = 1
    }
}

fun AjustesEntity.aDominio() = Ajustes(
    modoOscuro = modoOscuro,
    biometria = biometria,
    usuarioActivoId = usuarioActivoId
)
