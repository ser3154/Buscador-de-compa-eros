package servando.contreras.buscadordecompaerosdeactividades.data.remote

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import servando.contreras.buscadordecompaerosdeactividades.data.local.AmigosDePrueba
import servando.contreras.buscadordecompaerosdeactividades.data.local.AppDatabase
import servando.contreras.buscadordecompaerosdeactividades.domain.model.PersonaEncontrada
import servando.contreras.buscadordecompaerosdeactividades.domain.model.ResultadoBusqueda
import servando.contreras.buscadordecompaerosdeactividades.utilities.Filtro

/** Administra el directorio público de perfiles (colección `usernames`) en Firestore. */
class PerfilesNubeSync(
    db: AppDatabase,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val usuarioDao = db.usuarioDao()

    private fun miCorreo() = auth.currentUser?.email?.trim()?.lowercase()

    suspend fun buscar(texto: String): ResultadoBusqueda {
        val usuario = Filtro.usuario(texto)
        if (usuario.length < 3) return ResultadoBusqueda.NoExiste
        AmigosDePrueba.buscarPorUsuario(usuario)?.let { return ResultadoBusqueda.Encontrada(it) }
        return try {
            val doc = firestore.collection(USUARIOS).document(usuario).get().await()
            val correo = doc.getString("email")
            if (!doc.exists() || correo.isNullOrBlank()) ResultadoBusqueda.NoExiste
            else ResultadoBusqueda.Encontrada(
                PersonaEncontrada(
                    doc.getString("name").orEmpty().ifBlank { usuario },
                    usuario,
                    correo,
                    doc.getString("city").orEmpty()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "buscar", e)
            ResultadoBusqueda.Error("No pudimos buscar. Revisa tu conexión a internet.")
        }
    }

    suspend fun cambiarUsuario(anterior: String, nuevo: String, nombre: String, ciudad: String): String? {
        val correo = miCorreo() ?: return null
        return try {
            if (!reservar(nuevo, nombre, correo, ciudad)) return "Ese nombre de usuario ya está en uso."
            if (anterior != nuevo) {
                firestore.collection(USUARIOS).document(anterior).delete()
                    .addOnFailureListener { Log.w(TAG, "borrar usuario anterior", it) }
            }
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "cambiarUsuario", e)
            "Necesitas conexión a internet para cambiar tu nombre de usuario."
        }
    }

    fun publicarPerfil(usuario: String, nombre: String, ciudad: String) {
        if (miCorreo() == null) return
        firestore.collection(USUARIOS).document(usuario)
            .update(mapOf("name" to nombre, "city" to ciudad))
            .addOnFailureListener { Log.w(TAG, "publicarPerfil", it) }
    }

    suspend fun publicarMiUsuario(correo: String) {
        val perfil = usuarioDao.buscarPorCorreo(correo) ?: return
        val mios = firestore.collection(USUARIOS).whereEqualTo("email", correo).get().await().documents
        var usuario = perfil.usuario
        val enNube = mios.firstOrNull { it.id == usuario } ?: mios.firstOrNull()
        if (enNube != null && enNube.id != usuario && usuarioDao.buscarPorUsuario(enNube.id) == null) {
            usuario = enNube.id
        }
        var intentos = 0
        while (!reservar(usuario, perfil.nombreCompleto, correo, perfil.ciudad, conservarCiudad = true)) {
            if (++intentos > 5) return
            do {
                usuario = "${perfil.usuario.take(25)}${(10..9999).random()}"
            } while (usuarioDao.buscarPorUsuario(usuario) != null)
        }
        if (usuario != perfil.usuario) {
            usuarioDao.buscarPorCorreo(correo)?.let { usuarioDao.actualizar(it.copy(usuario = usuario)) }
        }
        mios.filter { it.id != usuario }.forEach { it.reference.delete() }
    }

    private suspend fun reservar(
        usuario: String,
        nombre: String,
        correo: String,
        ciudad: String,
        conservarCiudad: Boolean = false
    ): Boolean {
        val ref = firestore.collection(USUARIOS).document(usuario)
        return firestore.runTransaction { t ->
            val actual = t.get(ref)
            if (actual.exists() && actual.getString("email") != correo) {
                false
            } else {
                // Otro celular puede tener una copia anterior de la ciudad.
                val ciudadPublica = if (conservarCiudad) actual.getString("city") ?: ciudad else ciudad
                t.set(ref, mapOf("email" to correo, "name" to nombre, "username" to usuario, "city" to ciudadPublica))
                true
            }
        }.await()
    }

    private companion object {
        const val TAG = "PerfilesNubeSync"
        const val USUARIOS = "usernames"
    }
}
