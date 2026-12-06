package servando.contreras.buscadordecompaerosdeactividades.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "users", indices = [Index(value = ["email"], unique = true)])
data class UserEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val fullName: String,
    val nickname: String,
    val gender: String,
    val email: String,
    val birthDate: String,
    val passwordHash: String,
    val photoUri: String?
)