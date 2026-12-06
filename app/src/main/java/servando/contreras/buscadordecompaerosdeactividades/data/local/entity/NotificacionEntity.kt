package servando.contreras.buscadordecompaerosdeactividades.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import servando.contreras.buscadordecompaerosdeactividades.domain.model.EstadoSolicitud
import servando.contreras.buscadordecompaerosdeactividades.domain.model.Notificacion
import servando.contreras.buscadordecompaerosdeactividades.domain.model.TipoNotificacion
import java.time.LocalDateTime

@Entity(
    tableName = "notificaciones",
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
data class NotificacionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val usuarioId: Long,
    val tipo: TipoNotificacion,
    val titulo: String,
    val mensaje: String,
    val fechaHora: LocalDateTime,
    val leida: Boolean = false,
    val persona: String? = null,
    val estado: EstadoSolicitud? = null
)

fun NotificacionEntity.aDominio() = Notificacion(
    id = id,
    tipo = tipo,
    titulo = titulo,
    mensaje = mensaje,
    fechaHora = fechaHora,
    leida = leida,
    persona = persona,
    estado = estado
)
