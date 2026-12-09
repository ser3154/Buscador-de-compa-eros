package servando.contreras.buscadordecompaerosdeactividades.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.UserEntity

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

    @Query("SELECT * FROM users")
    suspend fun all(): List<UserEntity>

    @Query("UPDATE users SET fullName = :fullName, nickname = :nickname WHERE email = :email")
    suspend fun updateNames(email: String, fullName: String, nickname: String)

    @Query(
        """
        UPDATE users
        SET fullName = :fullName, nickname = :nickname, gender = :gender,
            birthDate = :birthDate, photoUri = COALESCE(:photoUri, photoUri)
        WHERE email = :email
        """
    )
    suspend fun updateRegistrationDetails(
        email: String,
        fullName: String,
        nickname: String,
        gender: String,
        birthDate: String,
        photoUri: String?
    )
}