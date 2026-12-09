package servando.contreras.buscadordecompaerosdeactividades.data.repository

import kotlinx.coroutines.flow.first
import servando.contreras.buscadordecompaerosdeactividades.data.remote.AmigosSync
import servando.contreras.buscadordecompaerosdeactividades.data.remote.FotosSync
import servando.contreras.buscadordecompaerosdeactividades.domain.model.UserProfile
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.PerfilRepository

class PerfilConNube(
    private val local: PerfilRepository,
    private val amigosSync: AmigosSync,
    private val fotosSync: FotosSync
) : PerfilRepository by local {

    override suspend fun guardarPerfil(perfil: UserProfile): String? {
        val antes = local.perfil.first()
        local.guardarPerfil(perfil)?.let { return it }
        if (antes == null) return null
        if (antes.photoUri != perfil.photoUri) fotosSync.publicarMiFoto()
        if (antes.username != perfil.username) {
            amigosSync.cambiarUsuario(antes.username, perfil.username, perfil.fullName)?.let { error ->
                local.guardarPerfil(perfil.copy(username = antes.username))
                return error
            }
        } else if (antes.fullName != perfil.fullName) {
            amigosSync.publicarNombre(perfil.username, perfil.fullName)
        }
        return null
    }
}
