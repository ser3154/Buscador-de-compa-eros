package servando.contreras.buscadordecompaerosdeactividades.data.repository

import androidx.room.withTransaction
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import servando.contreras.buscadordecompaerosdeactividades.data.local.AppDatabase
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.AjustesEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.NotificacionEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.UsuarioEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.aDominio
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.conPerfil
import servando.contreras.buscadordecompaerosdeactividades.domain.model.Ajustes
import servando.contreras.buscadordecompaerosdeactividades.domain.model.AuthUser
import servando.contreras.buscadordecompaerosdeactividades.domain.model.TipoNotificacion
import servando.contreras.buscadordecompaerosdeactividades.domain.model.UserProfile
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.AjustesRepository
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.PerfilRepository
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.SessionRepository
import servando.contreras.buscadordecompaerosdeactividades.utilities.Filtro
import java.time.LocalDate
import java.time.LocalDateTime

/** Guarda en Room el perfil, la sesión abierta y los ajustes de la app. */
@OptIn(ExperimentalCoroutinesApi::class)
class CoincideRepositorio(private val db: AppDatabase) : SessionRepository, PerfilRepository, AjustesRepository {

    private val usuarioDao = db.usuarioDao()
    private val ajustesDao = db.ajustesDao()
    private val notificacionDao = db.notificacionDao()

    override val ajustes: Flow<Ajustes> = ajustesDao.observar().map { it?.aDominio() ?: Ajustes() }

    private val perfilActivoId: Flow<Long?> = ajustes.map { it.usuarioActivoId }.distinctUntilChanged()

    override val perfil: Flow<UserProfile?> = perfilActivoId.flatMapLatest { id ->
        if (id == null) flowOf(null) else usuarioDao.observar(id).map { it?.aDominio() }
    }

    override val currentUser: Flow<AuthUser?> = perfilActivoId.flatMapLatest { id ->
        if (id == null) flowOf(null) else usuarioDao.observarCuenta(id)
    }

    /** Al iniciar sesión: busca (o crea) el perfil con ese correo y lo deja como sesión abierta. */
    override suspend fun synchronizeAccount(user: AuthUser) {
        val correo = user.email.trim().lowercase()
        if (correo.isBlank()) return
        val existente = usuarioDao.buscarPorCorreo(correo)
        val id = if (existente != null) {
            if (user.photoUri != null && existente.fotoUri == null) {
                usuarioDao.actualizar(existente.copy(fotoUri = user.photoUri))
            }
            existente.id
        } else {
            crearPerfil(user, correo)
        }
        actualizarAjustes { it.copy(usuarioActivoId = id) }
    }

    override suspend fun closeSession() = actualizarAjustes { it.copy(usuarioActivoId = null) }

    override suspend fun guardarPerfil(perfil: UserProfile): String? {
        val id = ajustesDao.obtener()?.usuarioActivoId ?: return "Inicia sesión de nuevo."
        val actual = usuarioDao.obtener(id) ?: return "No se encontró tu cuenta."
        val correo = perfil.email.trim().lowercase()
        usuarioDao.buscarPorCorreo(correo)
            ?.let { if (it.id != id) return "Ese correo ya lo usa otra cuenta." }
        usuarioDao.buscarPorUsuario(perfil.username)
            ?.let { if (it.id != id) return "Ese nombre de usuario ya está en uso." }
        usuarioDao.actualizar(actual.conPerfil(perfil.copy(email = correo)))
        return null
    }

    override suspend fun cambiarModoOscuro(activado: Boolean) = actualizarAjustes { it.copy(modoOscuro = activado) }

    /** Se llama al abrir la app: deja lista la fila de ajustes y quita el perfil de ejemplo de versiones anteriores. */
    suspend fun prepararBaseDeDatos() {
        ajustesDao.insertarSiNoExiste(AjustesEntity())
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
                fechaNacimiento = LocalDate.now(),
                hashContrasena = "",
                sal = "",
                fotoUri = user.photoUri
            )
        )
        darBienvenida(id, user.fullName)
        return id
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

    private suspend fun actualizarAjustes(cambio: (AjustesEntity) -> AjustesEntity) {
        db.withTransaction {
            val actuales = ajustesDao.obtener() ?: AjustesEntity()
            ajustesDao.guardar(cambio(actuales))
        }
    }

    private companion object {
        const val CORREO_PERFIL_DE_EJEMPLO = "lucia.martin@correo.com"
    }
}
