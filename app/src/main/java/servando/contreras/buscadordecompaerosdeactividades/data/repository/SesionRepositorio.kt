package servando.contreras.buscadordecompaerosdeactividades.data.repository

import androidx.room.withTransaction
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import servando.contreras.buscadordecompaerosdeactividades.data.local.AmigosDePrueba
import servando.contreras.buscadordecompaerosdeactividades.data.local.AppDatabase
import servando.contreras.buscadordecompaerosdeactividades.domain.model.AuthUser
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.SessionRepository

/** Administra la sesión activa en Room coordinando el perfil y el puntero de ajustes en una sola transacción. */
@OptIn(ExperimentalCoroutinesApi::class)
class SesionRepositorio(
    private val db: AppDatabase,
    private val ajustesRepositorio: AjustesRepositorio,
    private val perfilRepositorio: PerfilRepositorio
) : SessionRepository {

    private val usuarioDao = db.usuarioDao()

    override val currentUser: Flow<AuthUser?> = ajustesRepositorio.usuarioActivoId.flatMapLatest { id ->
        if (id == null) flowOf(null) else usuarioDao.observarCuenta(id)
    }

    override suspend fun synchronizeAccount(user: AuthUser) {
        val correo = user.email.trim().lowercase()
        if (correo.isBlank()) return
        db.withTransaction {
            val perfilId = perfilRepositorio.asegurarPerfilParaCuenta(user, correo)
            ajustesRepositorio.guardarUsuarioActivoId(perfilId)
            val alias = usuarioDao.buscarPorCorreo(correo)?.usuario.orEmpty()
            AmigosDePrueba.asegurarParaUsuario(db, user.id, alias)
        }
    }

    override suspend fun closeSession() = ajustesRepositorio.guardarUsuarioActivoId(null)
}
