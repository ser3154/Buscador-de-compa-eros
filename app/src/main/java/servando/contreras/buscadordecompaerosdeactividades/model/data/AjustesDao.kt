package servando.contreras.buscadordecompaerosdeactividades.model.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface AjustesDao {

    @Query("SELECT * FROM ajustes LIMIT 1")
    fun observar(): Flow<AjustesEntity?>

    @Query("SELECT * FROM ajustes LIMIT 1")
    suspend fun obtener(): AjustesEntity?

    @Upsert
    suspend fun guardar(ajustes: AjustesEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertarSiNoExiste(ajustes: AjustesEntity)
}
