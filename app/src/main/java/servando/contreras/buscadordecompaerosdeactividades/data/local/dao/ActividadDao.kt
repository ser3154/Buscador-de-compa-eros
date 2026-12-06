package servando.contreras.buscadordecompaerosdeactividades.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.ActividadPasadaEntity

@Dao
interface ActividadDao {

    @Query("SELECT * FROM actividades_pasadas WHERE usuarioId = :usuarioId ORDER BY fecha DESC")
    fun observarDe(usuarioId: Long): Flow<List<ActividadPasadaEntity>>

    @Insert
    suspend fun insertar(actividad: ActividadPasadaEntity)

    @Insert
    suspend fun insertarTodas(actividades: List<ActividadPasadaEntity>)
}
