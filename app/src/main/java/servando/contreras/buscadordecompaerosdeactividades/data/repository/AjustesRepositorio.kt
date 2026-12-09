package servando.contreras.buscadordecompaerosdeactividades.data.repository

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import servando.contreras.buscadordecompaerosdeactividades.data.local.AppDatabase
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.AjustesEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.aDominio
import servando.contreras.buscadordecompaerosdeactividades.domain.model.Ajustes
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.AjustesRepository

/** Administra únicamente las preferencias locales del dispositivo y el puntero de sesión abierta. */
class AjustesRepositorio(private val db: AppDatabase) : AjustesRepository {

    private val ajustesDao = db.ajustesDao()

    override val ajustes: Flow<Ajustes> = ajustesDao.observar().map { it?.aDominio() ?: Ajustes() }

    val usuarioActivoId: Flow<Long?> = ajustes.map { it.usuarioActivoId }.distinctUntilChanged()

    override suspend fun cambiarModoOscuro(activado: Boolean) = actualizar { it.copy(modoOscuro = activado) }

    suspend fun obtenerUsuarioActivoId(): Long? = ajustesDao.obtener()?.usuarioActivoId

    suspend fun guardarUsuarioActivoId(id: Long?) = actualizar { it.copy(usuarioActivoId = id) }

    suspend fun prepararAjustes() {
        ajustesDao.insertarSiNoExiste(AjustesEntity())
    }

    private suspend fun actualizar(cambio: (AjustesEntity) -> AjustesEntity) {
        db.withTransaction {
            val actuales = ajustesDao.obtener() ?: AjustesEntity()
            ajustesDao.guardar(cambio(actuales))
        }
    }
}
