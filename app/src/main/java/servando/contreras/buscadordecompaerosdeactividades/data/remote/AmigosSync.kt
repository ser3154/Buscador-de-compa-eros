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
import servando.contreras.buscadordecompaerosdeactividades.data.local.AmigosDePrueba
import servando.contreras.buscadordecompaerosdeactividades.data.local.AppDatabase
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.AmistadEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.UserEntity
import servando.contreras.buscadordecompaerosdeactividades.domain.model.EstadoAmistad

/** Sincroniza únicamente la colección `friendships` entre Firestore y Room. */
class AmigosSync(
    private val db: AppDatabase,
    private val perfilesNube: PerfilesNubeSync,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val userDao = db.userDao()
    private val usuarioDao = db.usuarioDao()
    private val amistadDao = db.amistadDao()
    private var job: Job? = null
    private var correoActivo: String? = null

    private fun miCorreo() = auth.currentUser?.email?.trim()?.lowercase()

    fun start(scope: CoroutineScope) {
        val correo = miCorreo() ?: return
        if (job?.isActive == true && correoActivo == correo) return
        stop()
        correoActivo = correo
        val amistades = firestore.collection(AMISTADES)
        job = scope.launch {
            usuarioDao.observarPorCorreo(correo).filterNotNull().first()
            launch { intentar("publicar mi usuario") { perfilesNube.publicarMiUsuario(correo) } }
            combine(
                snapshots(amistades.whereEqualTo("fromEmail", correo)),
                snapshots(amistades.whereEqualTo("toEmail", correo))
            ) { enviadas, recibidas -> listOf(enviadas, recibidas) }
                .collect { intentar("aplicar las amistades") { aplicar(it, correo) } }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        correoActivo = null
    }

    suspend fun publicarAmistad(a: Int, b: Int) {
        val personaA = userDao.findById(a) ?: return
        val personaB = userDao.findById(b) ?: return
        // Los amigos de prueba viven solo en Room para no fallar las reglas de Firestore.
        if (AmigosDePrueba.esCorreoDePrueba(personaA.email) || AmigosDePrueba.esCorreoDePrueba(personaB.email)) return
        val id = listOf(personaA.email, personaB.email).map { it.trim().lowercase() }.sorted().joinToString("|")
        val ref = firestore.collection(AMISTADES).document(id)
        val fila = amistadDao.entre(a, b)
        try {
            when {
                fila == null -> ref.delete().await()
                fila.estado == EstadoAmistad.PENDIENTE.name -> {
                    val de = if (fila.deUsuarioId == a) personaA else personaB
                    val para = if (fila.deUsuarioId == a) personaB else personaA
                    val deCorreo = de.email.trim().lowercase()
                    val paraCorreo = para.email.trim().lowercase()
                    // Si la otra persona envió solicitud al mismo tiempo, la aceptamos en la misma transacción.
                    firestore.runTransaction { tx ->
                        val actual = tx.get(ref)
                        if (actual.exists() &&
                            actual.getString("fromEmail") == paraCorreo &&
                            actual.getString("status") == PENDIENTE
                        ) {
                            tx.update(
                                ref,
                                mapOf(
                                    "status" to ACEPTADA,
                                    "toName" to de.fullName,
                                    "toUsername" to fila.deUsuario,
                                    "updatedAtMillis" to fila.actualizadaMillis
                                )
                            )
                        } else if (!actual.exists()) {
                            tx.set(
                                ref,
                                mapOf(
                                    "fromEmail" to deCorreo,
                                    "fromName" to de.fullName,
                                    "fromUsername" to fila.deUsuario,
                                    "toEmail" to paraCorreo,
                                    "toName" to para.fullName,
                                    "toUsername" to fila.paraUsuario,
                                    "status" to PENDIENTE,
                                    "createdAtMillis" to fila.creadaMillis,
                                    "updatedAtMillis" to fila.actualizadaMillis
                                )
                            )
                        }
                    }.await()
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
                    ).await()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "publicarAmistad", e)
        }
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
                .filterNot { fila ->
                    val otroId = if (fila.deUsuarioId == yo.id) fila.paraUsuarioId else fila.deUsuarioId
                    AmigosDePrueba.esCorreoDePrueba(userDao.findById(otroId)?.email)
                }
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
        const val AMISTADES = "friendships"
        const val PENDIENTE = "PENDING"
        const val ACEPTADA = "ACCEPTED"
    }
}
