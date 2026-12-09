package servando.contreras.buscadordecompaerosdeactividades.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.UserEntity

data class FotoNombre(val nombre: String, val foto: String)

@Dao
interface UserDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(user: UserEntity): Long

    @Query("SELECT * FROM users WHERE email = :email LIMIT 1")
    suspend fun findByEmail(email: String): UserEntity?

    @Query("UPDATE users SET passwordHash = :hash WHERE email = :email")
    suspend fun updatePassword(email: String, hash: String): Int

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    suspend fun findById(id: Int): UserEntity?

    @Query("UPDATE users SET fullName = :fullName, nickname = :nickname WHERE email = :email")
    suspend fun updateNames(email: String, fullName: String, nickname: String)

    @Query("UPDATE users SET photoUri = :uri WHERE email = :email")
    suspend fun updatePhoto(email: String, uri: String?)

    @Query(
        """
        SELECT u.fullName AS nombre, COALESCE(p.fotoUri, u.photoUri) AS foto
        FROM users u LEFT JOIN usuarios p ON p.correo = u.email
        WHERE COALESCE(p.fotoUri, u.photoUri) IS NOT NULL
          AND COALESCE(p.fotoUri, u.photoUri) != ''
        """
    )
    fun observarFotos(): Flow<List<FotoNombre>>
}