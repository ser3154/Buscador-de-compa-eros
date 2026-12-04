package servando.contreras.buscadordecompaerosdeactividades.model.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ActividadDao {

    @Query("SELECT * FROM actividades_pasadas WHERE usuarioId = :usuarioId ORDER BY fecha DESC")
    fun observarDe(usuarioId: Long): Flow<List<ActividadPasadaEntity>>

    @Insert
    suspend fun insertar(actividad: ActividadPasadaEntity)

    @Insert
    suspend fun insertarTodas(actividades: List<ActividadPasadaEntity>)
}
