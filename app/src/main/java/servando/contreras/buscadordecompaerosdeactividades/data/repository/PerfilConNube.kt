package servando.contreras.buscadordecompaerosdeactividades.data.repository

import kotlinx.coroutines.flow.first
import servando.contreras.buscadordecompaerosdeactividades.data.remote.PerfilesNubeSync
import servando.contreras.buscadordecompaerosdeactividades.domain.model.UserProfile
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.PerfilRepository

class PerfilConNube(
    private val local: PerfilRepository,
    private val perfilesNube: PerfilesNubeSync
) : PerfilRepository by local {

    override suspend fun guardarPerfil(perfil: UserProfile): String? {
        val antes = local.perfil.first()
        local.guardarPerfil(perfil)?.let { return it }
        if (antes == null) return null
        if (antes.username != perfil.username) {
            perfilesNube.cambiarUsuario(antes.username, perfil.username, perfil.fullName, perfil.city)?.let { error ->
                local.guardarPerfil(perfil.copy(username = antes.username))
                return error
            }
        } else if (antes.fullName != perfil.fullName || antes.city != perfil.city) {
            perfilesNube.publicarPerfil(perfil.username, perfil.fullName, perfil.city)
        }
        return null
    }
}
