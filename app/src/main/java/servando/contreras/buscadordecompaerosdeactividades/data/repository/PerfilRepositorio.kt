package servando.contreras.buscadordecompaerosdeactividades.data.repository

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import servando.contreras.buscadordecompaerosdeactividades.data.local.AppDatabase
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.NotificacionEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.UsuarioEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.aDominio
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.conPerfil
import servando.contreras.buscadordecompaerosdeactividades.domain.model.AuthUser
import servando.contreras.buscadordecompaerosdeactividades.domain.model.TipoNotificacion
import servando.contreras.buscadordecompaerosdeactividades.domain.model.UserProfile
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.PerfilRepository
import servando.contreras.buscadordecompaerosdeactividades.utilities.Filtro
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Administra la lectura, creación y edición del perfil local en Room. */
@OptIn(ExperimentalCoroutinesApi::class)
class PerfilRepositorio(
    db: AppDatabase,
    private val ajustesRepositorio: AjustesRepositorio
) : PerfilRepository {

    private val usuarioDao = db.usuarioDao()
    private val userDao = db.userDao()
    private val notificacionDao = db.notificacionDao()

    override val perfil: Flow<UserProfile?> = ajustesRepositorio.usuarioActivoId.flatMapLatest { id ->
        if (id == null) flowOf(null) else usuarioDao.observar(id).map { it?.aDominio() }
    }

    override suspend fun guardarPerfil(perfil: UserProfile): String? {
        val id = ajustesRepositorio.obtenerUsuarioActivoId() ?: return "Inicia sesión de nuevo."
        val actual = usuarioDao.obtener(id) ?: return "No se encontró tu cuenta."
        val correo = perfil.email.trim().lowercase()
        usuarioDao.buscarPorCorreo(correo)
            ?.let { if (it.id != id) return "Ese correo ya lo usa otra cuenta." }
        usuarioDao.buscarPorUsuario(perfil.username)
            ?.let { if (it.id != id) return "Ese nombre de usuario ya está en uso." }
        usuarioDao.actualizar(actual.conPerfil(perfil.copy(email = correo)))
        // Mantenemos sincronizados nombre y apodo en la tabla users para que Actividades, Solicitudes y Amigos muestren lo mismo.
        userDao.updateNames(correo, perfil.fullName.trim(), perfil.username.trim())
        return null
    }

    /** Busca o crea el perfil asociado al correo de la cuenta autenticada. */
    suspend fun asegurarPerfilParaCuenta(user: AuthUser, correo: String): Long {
        val existente = usuarioDao.buscarPorCorreo(correo)
        if (existente != null) {
            if (user.photoUri != null && existente.fotoUri == null) {
                usuarioDao.actualizar(existente.copy(fotoUri = user.photoUri))
            }
            return existente.id
        }
        return crearPerfil(user, correo)
    }

    suspend fun limpiarPerfilDeEjemplo() {
        usuarioDao.eliminarPerfilDeEjemplo(CORREO_PERFIL_DE_EJEMPLO)
    }

    private suspend fun crearPerfil(user: AuthUser, correo: String): Long {
        var usuario = Filtro.usuario(user.nickname)
            .ifBlank { Filtro.usuario(correo.substringBefore("@")) }
            .ifBlank { "usuario" }
        if (usuarioDao.buscarPorUsuario(usuario) != null) usuario = "$usuario.${System.currentTimeMillis() % 10_000}"
        val id = usuarioDao.insertar(
            UsuarioEntity(
                nombreCompleto = user.fullName.trim(),
                usuario = usuario,
                correo = correo,
                genero = user.gender,
                fechaNacimiento = parsearFechaNacimiento(user.birthDate),
                hashContrasena = "",
                sal = "",
                fotoUri = user.photoUri
            )
        )
        darBienvenida(id, user.fullName)
        return id
    }

    private fun parsearFechaNacimiento(texto: String): LocalDate {
        val limpio = texto.trim()
        if (limpio.isBlank()) return LocalDate.now()
        return runCatching { LocalDate.parse(limpio, FORMATO_NACIMIENTO) }
            .recoverCatching { LocalDate.parse(limpio) }
            .getOrDefault(LocalDate.now())
    }

    private suspend fun darBienvenida(perfilId: Long, nombreCompleto: String) {
        val nombre = nombreCompleto.trim().substringBefore(" ")
        notificacionDao.insertar(
            NotificacionEntity(
                usuarioId = perfilId,
                tipo = TipoNotificacion.BIENVENIDA,
                titulo = "¡Te damos la bienvenida a Coincide, $nombre!",
                mensaje = "Completa tu perfil: añade tu foto, tu ciudad y tus intereses.",
                fechaHora = LocalDateTime.now()
            )
        )
    }

    private companion object {
        const val CORREO_PERFIL_DE_EJEMPLO = "lucia.martin@correo.com"
        val FORMATO_NACIMIENTO: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/uuuu")
    }
}
