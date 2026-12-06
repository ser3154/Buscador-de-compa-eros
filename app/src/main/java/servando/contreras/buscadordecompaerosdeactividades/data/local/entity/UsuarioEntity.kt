package servando.contreras.buscadordecompaerosdeactividades.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import servando.contreras.buscadordecompaerosdeactividades.domain.model.UserProfile
import java.time.LocalDate

@Entity(
    tableName = "usuarios",
    indices = [Index(value = ["correo"], unique = true), Index(value = ["usuario"], unique = true)]
)
data class UsuarioEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nombreCompleto: String,
    val usuario: String,
    val correo: String,
    val genero: String,
    val fechaNacimiento: LocalDate,
    val hashContrasena: String,
    val sal: String,
    val ciudad: String = "",
    val biografia: String = "",
    val fotoUri: String? = null,
    val intereses: List<String> = emptyList(),
    val amigos: Int = 0,
    val solicitudesPendientes: Int = 0
)

fun UsuarioEntity.aDominio() = UserProfile(
    fullName = nombreCompleto,
    username = usuario,
    email = correo,
    city = ciudad,
    bio = biografia,
    photoUri = fotoUri,
    interests = intereses,
    friends = amigos,
    pendingFriendRequests = solicitudesPendientes
)

fun UsuarioEntity.conPerfil(perfil: UserProfile) = copy(
    nombreCompleto = perfil.fullName,
    usuario = perfil.username,
    correo = perfil.email,
    ciudad = perfil.city,
    biografia = perfil.bio,
    fotoUri = perfil.photoUri,
    intereses = perfil.interests
)
