package servando.contreras.buscadordecompaerosdeactividades.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import servando.contreras.buscadordecompaerosdeactividades.data.PastActivity
import java.time.LocalDate

@Entity(
    tableName = "actividades_pasadas",
    foreignKeys = [
        ForeignKey(
            entity = UsuarioEntity::class,
            parentColumns = ["id"],
            childColumns = ["usuarioId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("usuarioId")]
)
data class ActividadPasadaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val usuarioId: Long,
    val fecha: LocalDate,
    val titulo: String,
    val categoria: String,
    val organizada: Boolean,
    val personas: List<String>
)

fun ActividadPasadaEntity.aDominio() = PastActivity(
    date = fecha,
    title = titulo,
    category = categoria,
    organized = organizada,
    people = personas
)

fun PastActivity.aEntidad(usuarioId: Long) = ActividadPasadaEntity(
    usuarioId = usuarioId,
    fecha = date,
    titulo = title,
    categoria = category,
    organizada = organized,
    personas = people
)
