package servando.contreras.buscadordecompaerosdeactividades.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.NotificacionEntity
import servando.contreras.buscadordecompaerosdeactividades.domain.model.EstadoSolicitud

@Dao
interface NotificacionDao {

    @Query("SELECT * FROM notificaciones WHERE usuarioId = :usuarioId ORDER BY fechaHora DESC")
    fun observarDe(usuarioId: Long): Flow<List<NotificacionEntity>>

    @Query("SELECT COUNT(*) FROM notificaciones WHERE usuarioId = :usuarioId AND leida = 0")
    fun observarNoLeidas(usuarioId: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM notificaciones WHERE usuarioId = :usuarioId")
    suspend fun contar(usuarioId: Long): Int

    @Query("SELECT * FROM notificaciones WHERE id = :id")
    suspend fun obtener(id: Long): NotificacionEntity?

    @Insert
    suspend fun insertar(notificacion: NotificacionEntity)

    @Insert
    suspend fun insertarTodas(notificaciones: List<NotificacionEntity>)

    @Query("UPDATE notificaciones SET leida = 1 WHERE id = :id")
    suspend fun marcarLeida(id: Long)

    @Query("UPDATE notificaciones SET leida = 1 WHERE usuarioId = :usuarioId")
    suspend fun marcarTodasLeidas(usuarioId: Long)

    @Query("UPDATE notificaciones SET estado = :estado, leida = 1 WHERE id = :id")
    suspend fun cambiarEstado(id: Long, estado: EstadoSolicitud)
}
