package servando.contreras.buscadordecompaerosdeactividades.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.NotificacionEntity

/** Una solicitud de participación que le interesa al usuario, para convertirla en aviso. */
data class SolicitudFila(
    val solicitudId: Int,
    val actividadId: Int,
    val claveActividad: String,
    val titulo: String,
    val fechaActividadMillis: Long,
    /** Si soy organizador: quien pide entrar. Si no: quien organiza. */
    val persona: String,
    val solicitanteCorreo: String,
    val estado: String,
    val creadaMillis: Long,
    val soyOrganizador: Boolean
)

@Dao
interface NotificacionDao {

    @Query("SELECT * FROM notificaciones WHERE usuarioId = :usuarioId ORDER BY fechaHora DESC")
    fun observarDe(usuarioId: Long): Flow<List<NotificacionEntity>>

    /** Solicitudes a mis planes + respuestas a las solicitudes que yo envié. */
    @Query(
        """
        SELECT pr.id AS solicitudId, a.id AS actividadId,
               COALESCE(a.remoteId, CAST(a.id AS TEXT)) AS claveActividad,
               a.title AS titulo,
               a.dateTimeMillis AS fechaActividadMillis, u.fullName AS persona,
               u.email AS solicitanteCorreo, pr.status AS estado,
               pr.createdAtMillis AS creadaMillis, 1 AS soyOrganizador
        FROM participation_requests pr
        INNER JOIN activities a ON a.id = pr.activityId
        INNER JOIN users u ON u.id = pr.requesterId
        WHERE a.creatorId = :usuarioId
        UNION ALL
        SELECT pr.id, a.id, COALESCE(a.remoteId, CAST(a.id AS TEXT)),
               a.title, a.dateTimeMillis, a.organizerName, '', pr.status, pr.createdAtMillis, 0
        FROM participation_requests pr
        INNER JOIN activities a ON a.id = pr.activityId
        WHERE pr.requesterId = :usuarioId AND pr.status != 'PENDING'
        """
    )
    fun observarSolicitudes(usuarioId: Int): Flow<List<SolicitudFila>>

    @Insert
    suspend fun insertar(notificacion: NotificacionEntity)

    @Query("UPDATE notificaciones SET leida = 1 WHERE id = :id")
    suspend fun marcarLeida(id: Long)

    @Query("UPDATE notificaciones SET leida = 1 WHERE usuarioId = :usuarioId")
    suspend fun marcarTodasLeidas(usuarioId: Long)
}
