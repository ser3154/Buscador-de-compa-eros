package servando.contreras.buscadordecompaerosdeactividades.data.remote

import android.util.Log
import androidx.room.withTransaction
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import servando.contreras.buscadordecompaerosdeactividades.data.local.AppDatabase
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.AmistadEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.UserEntity
import servando.contreras.buscadordecompaerosdeactividades.domain.model.EstadoAmistad
import servando.contreras.buscadordecompaerosdeactividades.domain.model.PersonaEncontrada
import servando.contreras.buscadordecompaerosdeactividades.domain.model.ResultadoBusqueda
import servando.contreras.buscadordecompaerosdeactividades.utilities.Filtro

class AmigosSync(
    private val db: AppDatabase,
    private val fotos: FotosSync,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val userDao = db.userDao()
    private val usuarioDao = db.usuarioDao()
    private val amistadDao = db.amistadDao()
    private var job: Job? = null

    private fun miCorreo() = auth.currentUser?.email?.trim()?.lowercase()

    fun start(scope: CoroutineScope) {
        if (job?.isActive == true) return
        val correo = miCorreo() ?: return
        val amistades = firestore.collection(AMISTADES)
        job = scope.launch {
            usuarioDao.observarPorCorreo(correo).filterNotNull().first()
            launch { intentar("publicar mi usuario") { publicarMiUsuario(correo) } }
            launch { intentar("publicar mi foto") { fotos.publicarMiFoto() } }
            combine(
                snapshots(amistades.whereEqualTo("fromEmail", correo)),
                snapshots(amistades.whereEqualTo("toEmail", correo))
            ) { enviadas, recibidas -> listOf(enviadas, recibidas) }
                .collect { snaps ->
                    intentar("aplicar las amistades") { aplicar(snaps, correo) }
                    launch {
                        intentar("bajar fotos de amigos") {
                            fotos.bajarFotosDe(
                                snaps.flatMap { it.documents }
                                    .flatMap { listOfNotNull(it.getString("fromEmail"), it.getString("toEmail")) }
                            )
                        }
                    }
                }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
    }

    suspend fun buscar(texto: String): ResultadoBusqueda {
        val usuario = Filtro.usuario(texto)
        if (usuario.length < 3) return ResultadoBusqueda.NoExiste
        return try {
            val doc = firestore.collection(USUARIOS).document(usuario).get().await()
            val correo = doc.getString("email")
            if (!doc.exists() || correo.isNullOrBlank()) ResultadoBusqueda.NoExiste
            else ResultadoBusqueda.Encontrada(
                PersonaEncontrada(doc.getString("name").orEmpty().ifBlank { usuario }, usuario, correo)
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "buscar", e)
            ResultadoBusqueda.Error("No pudimos buscar. Revisa tu conexión a internet.")
        }
    }

    suspend fun cambiarUsuario(anterior: String, nuevo: String, nombre: String): String? {
        val correo = miCorreo() ?: return null
        return try {
            if (!reservar(nuevo, nombre, correo)) return "Ese nombre de usuario ya está en uso."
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

    fun publicarNombre(usuario: String, nombre: String) {
        if (miCorreo() == null) return
        firestore.collection(USUARIOS).document(usuario)
            .update("name", nombre)
            .addOnFailureListener { Log.w(TAG, "publicarNombre", it) }
    }

    suspend fun publicarAmistad(a: Int, b: Int) {
        val personaA = userDao.findById(a) ?: return
        val personaB = userDao.findById(b) ?: return
        val id = listOf(personaA.email, personaB.email).map { it.trim().lowercase() }.sorted().joinToString("|")
        val ref = firestore.collection(AMISTADES).document(id)
        val fila = amistadDao.entre(a, b)
        val tarea = when {
            fila == null -> ref.delete()
            fila.estado == EstadoAmistad.PENDIENTE.name -> {
                val de = if (fila.deUsuarioId == a) personaA else personaB
                val para = if (fila.deUsuarioId == a) personaB else personaA
                ref.set(
                    mapOf(
                        "fromEmail" to de.email.trim().lowercase(),
                        "fromName" to de.fullName,
                        "fromUsername" to fila.deUsuario,
                        "toEmail" to para.email.trim().lowercase(),
                        "toName" to para.fullName,
                        "toUsername" to fila.paraUsuario,
                        "status" to PENDIENTE,
                        "createdAtMillis" to fila.creadaMillis,
                        "updatedAtMillis" to fila.actualizadaMillis
                    )
                )
            }
            else -> {
                val para = if (fila.paraUsuarioId == a) personaA else personaB
                ref.update(
                    mapOf(
                        "status" to ACEPTADA,
                        "toName" to para.fullName,
                        "toUsername" to fila.paraUsuario,
                        "updatedAtMillis" to fila.actualizadaMillis
                    )
                )
            }
        }
        tarea.addOnFailureListener { Log.w(TAG, "publicarAmistad", it) }
    }

    private suspend fun publicarMiUsuario(correo: String) {
        val perfil = usuarioDao.buscarPorCorreo(correo) ?: return
        val mios = firestore.collection(USUARIOS).whereEqualTo("email", correo).get().await().documents
        var usuario = perfil.usuario
        val enNube = mios.firstOrNull { it.id == usuario } ?: mios.firstOrNull()
        if (enNube != null && enNube.id != usuario && usuarioDao.buscarPorUsuario(enNube.id) == null) {
            usuario = enNube.id
        }
        var intentos = 0
        while (!reservar(usuario, perfil.nombreCompleto, correo)) {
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

    private suspend fun reservar(usuario: String, nombre: String, correo: String): Boolean {
        val ref = firestore.collection(USUARIOS).document(usuario)
        return firestore.runTransaction { t ->
            val actual = t.get(ref)
            if (actual.exists() && actual.getString("email") != correo) {
                false
            } else {
                t.set(ref, mapOf("email" to correo, "name" to nombre, "username" to usuario))
                true
            }
        }.await()
    }

    private suspend fun aplicar(snaps: List<QuerySnapshot>, miCorreo: String) = db.withTransaction {
        val yo = userDao.findByEmail(miCorreo) ?: return@withTransaction
        val vistas = mutableSetOf<Pair<Int, Int>>()
        for (d in snaps.flatMap { it.documents }.distinctBy { it.id }) {
            val deCorreo = d.getString("fromEmail")?.trim()?.lowercase() ?: continue
            val paraCorreo = d.getString("toEmail")?.trim()?.lowercase() ?: continue
            val de = asegurarUsuario(deCorreo, d.getString("fromName").orEmpty())
            val para = asegurarUsuario(paraCorreo, d.getString("toName").orEmpty())
            val creada = d.getLong("createdAtMillis") ?: 0L
            val fila = AmistadEntity(
                deUsuarioId = de,
                paraUsuarioId = para,
                deUsuario = d.getString("fromUsername").orEmpty(),
                paraUsuario = d.getString("toUsername").orEmpty(),
                estado = if (d.getString("status") == ACEPTADA) EstadoAmistad.ACEPTADA.name else EstadoAmistad.PENDIENTE.name,
                creadaMillis = creada,
                actualizadaMillis = d.getLong("updatedAtMillis") ?: creada
            )
            val existente = amistadDao.deA(de, para)
            if (existente == null) amistadDao.insertar(fila) else amistadDao.actualizar(fila.copy(id = existente.id))
            vistas += de to para
        }
        if (snaps.none { it.metadata.isFromCache || it.metadata.hasPendingWrites() }) {
            amistadDao.todasDe(yo.id)
                .filter { (it.deUsuarioId to it.paraUsuarioId) !in vistas }
                .forEach { amistadDao.eliminar(it.id) }
        }
    }

    private suspend fun asegurarUsuario(correo: String, nombre: String): Int =
        userDao.findByEmail(correo)?.id ?: userDao.insert(
            UserEntity(
                fullName = nombre.ifBlank { correo.substringBefore("@") },
                nickname = correo.substringBefore("@"),
                gender = "",
                email = correo,
                birthDate = "",
                passwordHash = "",
                photoUri = null
            )
        ).toInt()

    private fun snapshots(consulta: Query): Flow<QuerySnapshot> = callbackFlow {
        val registro = consulta.addSnapshotListener { snap, error ->
            if (error != null) Log.w(TAG, "Listener de amistades", error)
            if (snap != null) trySend(snap)
        }
        awaitClose { registro.remove() }
    }

    private suspend fun intentar(que: String, bloque: suspend () -> Unit) {
        try {
            bloque()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo $que", e)
        }
    }

    private companion object {
        const val TAG = "AmigosSync"
        const val USUARIOS = "usernames"
        const val AMISTADES = "friendships"
        const val PENDIENTE = "PENDING"
        const val ACEPTADA = "ACCEPTED"
    }
}
