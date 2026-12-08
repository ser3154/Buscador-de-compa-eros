package servando.contreras.buscadordecompaerosdeactividades.domain.repository

import kotlinx.coroutines.flow.Flow
import servando.contreras.buscadordecompaerosdeactividades.domain.model.Ajustes

interface AjustesRepository {
    val ajustes: Flow<Ajustes>
    suspend fun cambiarModoOscuro(activado: Boolean)
}
