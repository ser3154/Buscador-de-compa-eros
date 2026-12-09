package servando.contreras.buscadordecompaerosdeactividades.data.repository

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import servando.contreras.buscadordecompaerosdeactividades.data.local.AppDatabase
import servando.contreras.buscadordecompaerosdeactividades.data.local.dao.AmistadFila
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.AmistadEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.UserEntity
import servando.contreras.buscadordecompaerosdeactividades.domain.model.Amistad
import servando.contreras.buscadordecompaerosdeactividades.domain.model.EstadoAmistad
import servando.contreras.buscadordecompaerosdeactividades.domain.model.PersonaEncontrada
import servando.contreras.buscadordecompaerosdeactividades.domain.model.ResultadoBusqueda
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.AmigosRepository
import servando.contreras.buscadordecompaerosdeactividades.utilities.Filtro

class RoomAmigosRepository(private val db: AppDatabase) : AmigosRepository {

    private val amistadDao = db.amistadDao()
    private val userDao = db.userDao()
    private val usuarioDao = db.usuarioDao()

    override fun amistades(miId: Int): Flow<List<Amistad>> =
        amistadDao.observarDe(miId).map { filas -> filas.map { it.aDominio() } }

    override suspend fun buscar(usuario: String): ResultadoBusqueda {
        val perfil = usuarioDao.buscarPorUsuario(Filtro.usuario(usuario)) ?: return ResultadoBusqueda.NoExiste
        val cuenta = userDao.findByEmail(perfil.correo) ?: return ResultadoBusqueda.NoExiste
        return ResultadoBusqueda.Encontrada(
            PersonaEncontrada(perfil.nombreCompleto.ifBlank { cuenta.fullName }, perfil.usuario, perfil.correo)
        )
    }

    override suspend fun enviarSolicitud(miId: Int, persona: PersonaEncontrada): String? = db.withTransaction {
        val yo = userDao.findById(miId) ?: return@withTransaction "Inicia sesión de nuevo."
        val correo = persona.correo.trim().lowercase()
        if (correo == yo.email.trim().lowercase()) return@withTransaction "No puedes enviarte una solicitud a ti."
        val otroId = userDao.findByEmail(correo)?.id ?: userDao.insert(nuevoUsuario(correo, persona)).toInt()
        val existente = amistadDao.entre(miId, otroId)
        val ahora = System.currentTimeMillis()
        when {
            existente == null -> {
                amistadDao.insertar(
                    AmistadEntity(
                        deUsuarioId = miId,
                        paraUsuarioId = otroId,
                        deUsuario = miUsuario(yo),
                        paraUsuario = persona.usuario,
                        estado = EstadoAmistad.PENDIENTE.name,
                        creadaMillis = ahora,
                        actualizadaMillis = ahora
                    )
                )
                null
            }
            existente.estado == EstadoAmistad.ACEPTADA.name -> "Ya son amigos."
            existente.deUsuarioId == miId -> "Ya le enviaste una solicitud."
            else -> {
                amistadDao.actualizar(aceptada(existente, yo))
                null
            }
        }
    }

    override suspend fun aceptar(miId: Int, amistadId: Int) = db.withTransaction {
        val fila = amistadDao.porId(amistadId) ?: return@withTransaction
        if (fila.paraUsuarioId != miId || fila.estado != EstadoAmistad.PENDIENTE.name) return@withTransaction
        val yo = userDao.findById(miId) ?: return@withTransaction
        amistadDao.actualizar(aceptada(fila, yo))
    }

    override suspend fun eliminar(miId: Int, amistadId: Int) {
        val fila = amistadDao.porId(amistadId) ?: return
        if (fila.deUsuarioId == miId || fila.paraUsuarioId == miId) amistadDao.eliminar(fila.id)
    }

    suspend fun parDe(amistadId: Int): Pair<Int, Int>? =
        amistadDao.porId(amistadId)?.let { it.deUsuarioId to it.paraUsuarioId }

    suspend fun idDe(correo: String): Int? = userDao.findByEmail(correo.trim().lowercase())?.id

    private suspend fun aceptada(fila: AmistadEntity, yo: UserEntity) = fila.copy(
        estado = EstadoAmistad.ACEPTADA.name,
        paraUsuario = miUsuario(yo).ifBlank { fila.paraUsuario },
        actualizadaMillis = System.currentTimeMillis()
    )

    private suspend fun miUsuario(yo: UserEntity): String =
        usuarioDao.buscarPorCorreo(yo.email.trim().lowercase())?.usuario.orEmpty()

    private fun nuevoUsuario(correo: String, persona: PersonaEncontrada) = UserEntity(
        fullName = persona.nombre.ifBlank { persona.usuario },
        nickname = persona.usuario,
        gender = "",
        email = correo,
        birthDate = "",
        passwordHash = "",
        photoUri = null
    )

    private fun AmistadFila.aDominio() = Amistad(
        id = id,
        personaId = personaId,
        nombre = nombre,
        usuario = usuario,
        correo = correo,
        estado = if (estado == EstadoAmistad.ACEPTADA.name) EstadoAmistad.ACEPTADA else EstadoAmistad.PENDIENTE,
        enviadaPorMi = enviadaPorMi,
        fechaMillis = actualizadaMillis,
        fotoUri = fotoUri
    )
}
