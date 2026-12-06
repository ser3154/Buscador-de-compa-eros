package servando.contreras.buscadordecompaerosdeactividades.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import servando.contreras.buscadordecompaerosdeactividades.domain.model.Ajustes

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
