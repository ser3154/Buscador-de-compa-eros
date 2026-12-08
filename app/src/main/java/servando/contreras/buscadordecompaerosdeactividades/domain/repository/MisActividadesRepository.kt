package servando.contreras.buscadordecompaerosdeactividades.domain.repository

import kotlinx.coroutines.flow.Flow
import servando.contreras.buscadordecompaerosdeactividades.domain.model.PastActivity
import servando.contreras.buscadordecompaerosdeactividades.domain.model.UpcomingActivity

/** Los planes del usuario con sesión, tomados de las actividades reales de la app. */
interface MisActividadesRepository {
    val historial: Flow<List<PastActivity>>
    val proximas: Flow<List<UpcomingActivity>>
}
