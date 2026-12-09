package servando.contreras.buscadordecompaerosdeactividades.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.UsuarioEntity
import servando.contreras.buscadordecompaerosdeactividades.domain.model.AuthUser

@Dao
interface UsuarioDao {

    @Query("SELECT * FROM usuarios WHERE id = :id")
    fun observar(id: Long): Flow<UsuarioEntity?>

    @Query("SELECT * FROM usuarios WHERE id = :id")
    suspend fun obtener(id: Long): UsuarioEntity?

    @Query("SELECT * FROM usuarios WHERE correo = :correo LIMIT 1")
    suspend fun buscarPorCorreo(correo: String): UsuarioEntity?

    @Query("SELECT * FROM usuarios WHERE usuario = :usuario LIMIT 1")
    suspend fun buscarPorUsuario(usuario: String): UsuarioEntity?

    @Query("SELECT * FROM usuarios WHERE correo = :correo LIMIT 1")
    fun observarPorCorreo(correo: String): Flow<UsuarioEntity?>

    /** La cuenta de inicio de sesión (tabla users) que corresponde a este perfil, unidas por el correo. */
    @Query(
        """
        SELECT u.id, u.fullName, u.nickname, u.gender, u.email, u.birthDate, u.photoUri
        FROM users u INNER JOIN usuarios p ON p.correo = u.email
        WHERE p.id = :perfilId LIMIT 1
        """
    )
    fun observarCuenta(perfilId: Long): Flow<AuthUser?>

    /** Borra el perfil de ejemplo que se creaba antes, solo si nadie se registró con ese correo. */
    @Query("DELETE FROM usuarios WHERE correo = :correo AND correo NOT IN (SELECT email FROM users)")
    suspend fun eliminarPerfilDeEjemplo(correo: String)

    @Insert
    suspend fun insertar(usuario: UsuarioEntity): Long

    @Update
    suspend fun actualizar(usuario: UsuarioEntity)
}
