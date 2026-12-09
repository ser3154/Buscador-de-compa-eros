package servando.contreras.buscadordecompaerosdeactividades.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.AmistadEntity

data class AmistadFila(
    val id: Int,
    val personaId: Int,
    val nombre: String,
    val usuario: String,
    val correo: String,
    val estado: String,
    val enviadaPorMi: Boolean,
    val actualizadaMillis: Long,
    val fotoUri: String?
)

@Dao
interface AmistadDao {

    @Query(
        """
        SELECT a.id, u.id AS personaId, u.fullName AS nombre, u.email AS correo, a.estado, a.actualizadaMillis,
               CASE WHEN a.deUsuarioId = :yo THEN a.paraUsuario ELSE a.deUsuario END AS usuario,
               (a.deUsuarioId = :yo) AS enviadaPorMi,
               COALESCE(p.fotoUri, u.photoUri) AS fotoUri
        FROM amistades a
        INNER JOIN users u ON u.id = CASE WHEN a.deUsuarioId = :yo THEN a.paraUsuarioId ELSE a.deUsuarioId END
        LEFT JOIN usuarios p ON p.correo = u.email
        WHERE a.deUsuarioId = :yo OR a.paraUsuarioId = :yo
        ORDER BY a.actualizadaMillis DESC
        """
    )
    fun observarDe(yo: Int): Flow<List<AmistadFila>>

    @Query("SELECT * FROM amistades WHERE id = :id LIMIT 1")
    suspend fun porId(id: Int): AmistadEntity?

    @Query(
        """
        SELECT * FROM amistades
        WHERE (deUsuarioId = :a AND paraUsuarioId = :b) OR (deUsuarioId = :b AND paraUsuarioId = :a)
        LIMIT 1
        """
    )
    suspend fun entre(a: Int, b: Int): AmistadEntity?

    @Query("SELECT * FROM amistades WHERE deUsuarioId = :de AND paraUsuarioId = :para LIMIT 1")
    suspend fun deA(de: Int, para: Int): AmistadEntity?

    @Query("SELECT * FROM amistades WHERE deUsuarioId = :yo OR paraUsuarioId = :yo")
    suspend fun todasDe(yo: Int): List<AmistadEntity>

    @Insert
    suspend fun insertar(amistad: AmistadEntity): Long

    @Update
    suspend fun actualizar(amistad: AmistadEntity)

    @Query("DELETE FROM amistades WHERE id = :id")
    suspend fun eliminar(id: Int)
}
