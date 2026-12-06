package servando.contreras.buscadordecompaerosdeactividades.data.repository

import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import servando.contreras.buscadordecompaerosdeactividades.data.ActivityHistory
import servando.contreras.buscadordecompaerosdeactividades.domain.model.Ajustes
import servando.contreras.buscadordecompaerosdeactividades.data.CuentaDemo
import servando.contreras.buscadordecompaerosdeactividades.domain.model.EstadoSolicitud
import servando.contreras.buscadordecompaerosdeactividades.domain.model.Notificacion
import servando.contreras.buscadordecompaerosdeactividades.data.NuevaCuenta
import servando.contreras.buscadordecompaerosdeactividades.data.PastActivity
import servando.contreras.buscadordecompaerosdeactividades.domain.model.TipoNotificacion
import servando.contreras.buscadordecompaerosdeactividades.domain.model.UserProfile
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.AjustesEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.AppDatabase
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.NotificacionEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.UsuarioEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.aDominio
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.aEntidad
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.conPerfil
import servando.contreras.buscadordecompaerosdeactividades.domain.model.AuthUser
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.SessionRepository
import servando.contreras.buscadordecompaerosdeactividades.utilities.Contrasenas
import servando.contreras.buscadordecompaerosdeactividades.utilities.Filtro
import java.time.LocalDate
import java.time.LocalDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class CoincideRepositorio(private val db: AppDatabase) : SessionRepository {

    private val usuarioDao = db.usuarioDao()
    private val ajustesDao = db.ajustesDao()
    private val actividadDao = db.actividadDao()
    private val notificacionDao = db.notificacionDao()

    val ajustes: Flow<Ajustes> = ajustesDao.observar().map { it?.aDominio() ?: Ajustes() }

    private val usuarioActivoId: Flow<Long?> = ajustes.map { it.usuarioActivoId }

    val perfil: Flow<UserProfile?> = usuarioActivoId.flatMapLatest { id ->
        if (id == null) flowOf(null) else usuarioDao.observar(id).map { it?.aDominio() }
    }

    val historial: Flow<List<PastActivity>> = usuarioActivoId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList())
        else actividadDao.observarDe(id).map { filas -> filas.map { it.aDominio() } }
    }

    val notificaciones: Flow<List<Notificacion>> = usuarioActivoId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList())
        else notificacionDao.observarDe(id).map { filas -> filas.map { it.aDominio() } }
    }

    val notificacionesNoLeidas: Flow<Int> = usuarioActivoId.flatMapLatest { id ->
        if (id == null) flowOf(0) else notificacionDao.observarNoLeidas(id)
    }

    suspend fun registrar(cuenta: NuevaCuenta): String? {
        val correo = cuenta.correo.trim().lowercase()
        if (usuarioDao.buscarPorCorreo(correo) != null) return "Ya existe una cuenta con ese correo."
        if (usuarioDao.buscarPorUsuario(cuenta.usuario) != null) return "Ese nombre de usuario ya está en uso."
        val id = crearUsuario(cuenta.copy(correo = correo))
        darBienvenida(id, cuenta.nombreCompleto)
        abrirSesion(id)
        return null
    }

    suspend fun sincronizarCuenta(nombre: String, usuario: String, correo: String, fotoUri: String?) {
        val email = correo.trim().lowercase()
        if (email.isBlank()) return
        val existente = usuarioDao.buscarPorCorreo(email)
        val id = if (existente != null) {
            if (fotoUri != null && existente.fotoUri == null) usuarioDao.actualizar(existente.copy(fotoUri = fotoUri))
            existente.id
        } else {
            var nick = Filtro.usuario(usuario).ifBlank { Filtro.usuario(email.substringBefore("@")) }.ifBlank { "usuario" }
            if (usuarioDao.buscarPorUsuario(nick) != null) nick = "$nick.${System.currentTimeMillis() % 10_000}"
            val nuevoId = usuarioDao.insertar(
                UsuarioEntity(
                    nombreCompleto = nombre.trim(),
                    usuario = nick,
                    correo = email,
                    genero = "",
                    fechaNacimiento = LocalDate.now(),
                    hashContrasena = "",
                    sal = "",
                    fotoUri = fotoUri
                )
            )
            darBienvenida(nuevoId, nombre)
            nuevoId
        }
        abrirSesion(id)
    }

    override suspend fun synchronizeAccount(user: AuthUser) {
        sincronizarCuenta(user.fullName, user.nickname, user.email, user.photoUri)
    }

    private suspend fun darBienvenida(usuarioId: Long, nombreCompleto: String) {
        val nombre = nombreCompleto.trim().substringBefore(" ")
        notificacionDao.insertar(
            NotificacionEntity(
                usuarioId = usuarioId,
                tipo = TipoNotificacion.BIENVENIDA,
                titulo = "¡Te damos la bienvenida a Coincide, $nombre!",
                mensaje = "Completa tu perfil: añade tu foto, tu ciudad y tus intereses.",
                fechaHora = LocalDateTime.now()
            )
        )
    }

    suspend fun iniciarSesion(correo: String, contrasena: String): String? {
        val usuario = usuarioDao.buscarPorCorreo(correo.trim().lowercase())
            ?: return "No hay ninguna cuenta con ese correo."
        val correcta = withContext(Dispatchers.Default) {
            Contrasenas.coincide(contrasena, usuario.sal, usuario.hashContrasena)
        }
        if (!correcta) return "La contraseña no es correcta."
        abrirSesion(usuario.id)
        return null
    }

    suspend fun cerrarSesion() = actualizarAjustes { it.copy(usuarioActivoId = null) }

    override suspend fun closeSession() = cerrarSesion()

    private suspend fun abrirSesion(id: Long) = actualizarAjustes { it.copy(usuarioActivoId = id) }

    private suspend fun crearUsuario(cuenta: NuevaCuenta): Long {
        val sal = Contrasenas.nuevaSal()
        val huella = withContext(Dispatchers.Default) { Contrasenas.huella(cuenta.contrasena, sal) }
        return usuarioDao.insertar(
            UsuarioEntity(
                nombreCompleto = cuenta.nombreCompleto.trim(),
                usuario = cuenta.usuario,
                correo = cuenta.correo,
                genero = cuenta.genero.trim(),
                fechaNacimiento = cuenta.fechaNacimiento,
                hashContrasena = huella,
                sal = sal
            )
        )
    }

    suspend fun guardarPerfil(perfil: UserProfile): String? {
        val id = ajustesDao.obtener()?.usuarioActivoId ?: return "Inicia sesión de nuevo."
        val actual = usuarioDao.obtener(id) ?: return "No se encontró tu cuenta."
        val correo = perfil.email.trim().lowercase()
        usuarioDao.buscarPorCorreo(correo)?.let { if (it.id != id) return "Ese correo ya lo usa otra cuenta." }
        usuarioDao.buscarPorUsuario(perfil.username)?.let { if (it.id != id) return "Ese nombre de usuario ya está en uso." }
        usuarioDao.actualizar(actual.conPerfil(perfil.copy(email = correo)))
        return null
    }

    suspend fun marcarNotificacionLeida(id: Long) = notificacionDao.marcarLeida(id)

    suspend fun marcarTodasLeidas() {
        val id = ajustesDao.obtener()?.usuarioActivoId ?: return
        notificacionDao.marcarTodasLeidas(id)
    }

    suspend fun responderSolicitudAmistad(notificacionId: Long, aceptar: Boolean) {
        db.withTransaction {
            val notificacion = notificacionDao.obtener(notificacionId) ?: return@withTransaction
            if (notificacion.estado != EstadoSolicitud.PENDIENTE) return@withTransaction
            notificacionDao.cambiarEstado(
                notificacionId,
                if (aceptar) EstadoSolicitud.ACEPTADA else EstadoSolicitud.RECHAZADA
            )
            val usuario = usuarioDao.obtener(notificacion.usuarioId) ?: return@withTransaction
            usuarioDao.actualizar(
                usuario.copy(
                    amigos = usuario.amigos + if (aceptar) 1 else 0,
                    solicitudesPendientes = (usuario.solicitudesPendientes - 1).coerceAtLeast(0)
                )
            )
        }
    }

    suspend fun cambiarModoOscuro(activado: Boolean) = actualizarAjustes { it.copy(modoOscuro = activado) }

    suspend fun cambiarBiometria(activada: Boolean) = actualizarAjustes { it.copy(biometria = activada) }

    private suspend fun actualizarAjustes(cambio: (AjustesEntity) -> AjustesEntity) {
        db.withTransaction {
            val actuales = ajustesDao.obtener() ?: AjustesEntity()
            ajustesDao.guardar(cambio(actuales))
        }
    }

    suspend fun prepararDatosIniciales() {
        ajustesDao.insertarSiNoExiste(AjustesEntity())
        val demoId = usuarioDao.buscarPorCorreo(CuentaDemo.CORREO)?.id ?: crearCuentaDemo()
        if (notificacionDao.contar(demoId) == 0) {
            notificacionDao.insertarTodas(notificacionesDemo(demoId))
        }
    }

    private suspend fun crearCuentaDemo(): Long {
        val id = crearUsuario(CuentaDemo.cuenta)
        usuarioDao.obtener(id)?.let { usuario ->
            usuarioDao.actualizar(
                usuario.copy(
                    ciudad = UserProfile.Sample.city,
                    biografia = UserProfile.Sample.bio,
                    intereses = UserProfile.Sample.interests,
                    amigos = UserProfile.Sample.friends,
                    solicitudesPendientes = UserProfile.Sample.pendingFriendRequests
                )
            )
        }
        actividadDao.insertarTodas(ActivityHistory.items.map { it.aEntidad(id) })
        return id
    }

    private fun notificacionesDemo(usuarioId: Long): List<NotificacionEntity> {
        val ahora = LocalDateTime.now()
        val planRetiro = "«Una vuelta al Retiro, sin prisa» · Sáb. 24 oct. · 10:00"
        fun nueva(
            tipo: TipoNotificacion, titulo: String, mensaje: String, hace: LocalDateTime,
            persona: String? = null, leida: Boolean = false
        ) = NotificacionEntity(
            usuarioId = usuarioId,
            tipo = tipo,
            titulo = titulo,
            mensaje = mensaje,
            fechaHora = hace,
            leida = leida,
            persona = persona,
            estado = if (tipo == TipoNotificacion.AMISTAD) EstadoSolicitud.PENDIENTE else null
        )
        return listOf(
            nueva(
                TipoNotificacion.AMISTAD, "Carla Núñez te envió una solicitud de amistad",
                "Coincidieron en «Dibuja, charla, repite».", ahora.minusMinutes(10), "Carla Núñez"),
            nueva(
                TipoNotificacion.PARTICIPACION, "Elena Torres quiere unirse a tu plan",
                planRetiro, ahora.minusMinutes(15), "Elena Torres"),
            nueva(
                TipoNotificacion.PARTICIPACION, "Diego Pérez quiere unirse a tu plan",
                planRetiro, ahora.minusHours(1), "Diego Pérez"),
            nueva(
                TipoNotificacion.AMISTAD, "Pablo Torres te envió una solicitud de amistad",
                "Coincidieron en «Club de lectura».", ahora.minusHours(2), "Pablo Torres"),
            nueva(
                TipoNotificacion.RECORDATORIO, "Tu próximo plan: Café, apuntes y foco",
                "Sáb. 17 oct. · 16:30 · Café La Bicicleta, Malasaña", ahora.minusHours(3)),
            nueva(
                TipoNotificacion.AMISTAD, "Laura Gil te envió una solicitud de amistad",
                "Coincidieron en «Intercambio de idiomas».", ahora.minusDays(1), "Laura Gil"),
            nueva(
                TipoNotificacion.ESTADISTICAS, "Tu resumen de actividad está listo",
                "Septiembre fue tu mes más activo, con 7 planes.", ahora.minusDays(2), leida = true)
        )
    }
}