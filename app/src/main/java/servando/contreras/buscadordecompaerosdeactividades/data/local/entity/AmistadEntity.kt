package servando.contreras.buscadordecompaerosdeactividades.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "amistades",
    indices = [
        Index(value = ["deUsuarioId", "paraUsuarioId"], unique = true),
        Index("paraUsuarioId")
    ],
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["deUsuarioId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["paraUsuarioId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class AmistadEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val deUsuarioId: Int,
    val paraUsuarioId: Int,
    val deUsuario: String,
    val paraUsuario: String,
    val estado: String,
    val creadaMillis: Long,
    val actualizadaMillis: Long
)
