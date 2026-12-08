package servando.contreras.buscadordecompaerosdeactividades.domain.repository

import kotlinx.coroutines.flow.Flow
import servando.contreras.buscadordecompaerosdeactividades.domain.model.UserProfile

interface PerfilRepository {
    val perfil: Flow<UserProfile?>

    /** Devuelve null si se guardó, o el mensaje de error para mostrar. */
    suspend fun guardarPerfil(perfil: UserProfile): String?
}
