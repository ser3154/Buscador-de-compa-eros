package servando.contreras.buscadordecompaerosdeactividades.data.remote

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.GeoPoint
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import servando.contreras.buscadordecompaerosdeactividades.data.local.AppDatabase
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.ActivityEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.ActivityParticipation
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.ParticipationRequestEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.UserEntity
import servando.contreras.buscadordecompaerosdeactividades.domain.model.AuthUser
import servando.contreras.buscadordecompaerosdeactividades.domain.model.ParticipationState
import servando.contreras.buscadordecompaerosdeactividades.domain.model.ParticipationStatus

/** Escucha cambios de actividades y solicitudes en Firestore y mantiene actualizada la caché de Room. */
class FirestoreSync(
    private val context: Context,
    private val db: AppDatabase,
    private val participacionNube: ParticipacionNubeSync,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val userDao = db.userDao()
    private val usuarioDao = db.usuarioDao()
    private val activityDao = db.activityDao()
    private val requestDao = db.participationRequestDao()
    private var job: Job? = null
    private var correoActivo: String? = null

    private val yaCompletados = mutableSetOf<String>()

    private class Estado(
        val actividades: List<QuerySnapshot>,
        val solicitudes: List<QuerySnapshot>
    ) {
        val docsActividades get() = actividades.flatMap { it.documents }.associateBy { it.id }
        val docsSolicitudes get() = solicitudes.flatMap { it.documents }.associateBy { it.id }

        val confirmadoPorServidor
            get() = (actividades + solicitudes).none { it.metadata.isFromCache || it.metadata.hasPendingWrites() }
    }

    fun start(scope: CoroutineScope) {
        val miCorreo = auth.currentUser?.email?.trim()?.lowercase() ?: return
        if (job?.isActive == true && correoActivo == miCorreo) return
        stop()
        correoActivo = miCorreo
        val actividades = firestore.collection(ACTIVIDADES)
        val solicitudes = firestore.collection(SOLICITUDES)
        job = scope.launch {
            intentar("subir actividades pendientes") { subirActividadesPendientes(miCorreo) }
            combine(
                snapshots(actividades.whereEqualTo("isPublic", true)),
                snapshots(actividades.whereEqualTo("creatorEmail", miCorreo)),
                snapshots(solicitudes.whereEqualTo("requesterEmail", miCorreo)),
                snapshots(solicitudes.whereEqualTo("creatorEmail", miCorreo))
            ) { publicas, mias, enviadas, recibidas ->
                Estado(listOf(publicas, mias), listOf(enviadas, recibidas))
            }.collect { estado ->
                intentar("aplicar el snapshot") { aplicar(estado, miCorreo) }
                intentar("completar datos viejos") { completarDatosViejos(estado, miCorreo) }
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        correoActivo = null
        yaCompletados.clear()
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

    private fun snapshots(consulta: Query): Flow<QuerySnapshot> = callbackFlow {
        val registro = consulta.addSnapshotListener { snap, error ->
            if (error != null) Log.w(TAG, "Listener de Firestore", error)
            if (snap != null) trySend(snap)
        }
        awaitClose { registro.remove() }
    }

    private suspend fun aplicar(e: Estado, miCorreo: String) = db.withTransaction {
        val yo = userDao.findByEmail(miCorreo)
        val actividades = e.docsActividades
        for (d in actividades.values) {
            val creadorCorreo = d.getString("creatorEmail")?.trim()?.lowercase()
            val organizador = d.getString("organizerName").orEmpty()
            val organizerUsername = d.getString("organizerUsername").orEmpty()
            val creadorId = creadorCorreo?.let { asegurarUsuario(it, organizador, apodo = organizerUsername) }
            val existente = activityDao.findByRemoteId(d.id)
            val point = d.get("meetingPoint") as? GeoPoint
            val entidad = ActivityEntity(
                id = existente?.id ?: 0,
                title = d.getString("title").orEmpty(),
                category = d.getString("category").orEmpty(),
                description = d.getString("description").orEmpty(),
                dateTimeMillis = d.getLong("dateTimeMillis") ?: 0L,
                place = d.getString("place").orEmpty(),
                latitude = point?.latitude,
                longitude = point?.longitude,
                distance = d.getString("distance") ?: "Cerca de ti",
                organizerName = organizador,
                maxParticipants = d.getLong("maxParticipants")?.toInt() ?: 8,
                confirmed = confirmadosDe(d, organizador),
                participation = if (creadorCorreo != null && creadorCorreo == miCorreo)
                    ParticipationState.CREATOR.name else ParticipationState.VISITOR.name,
                creatorId = creadorId,
                requiresApproval = d.getBoolean("requiresApproval") ?: false,
                isPublic = d.getBoolean("isPublic") ?: true,
                priceRange = d.getString("priceRange").orEmpty(),
                imageUri = ActivityPhotoCodec.decodeToLocalFile(
                    context,
                    d.id,
                    d.getString("imageBase64"),
                    existente?.imageUri
                ),
                remoteId = d.id,
                organizerUsername = organizerUsername.ifBlank { existente?.organizerUsername.orEmpty() }
            )
            if (existente == null) activityDao.insert(entidad) else activityDao.update(entidad)
        }
        if (e.actividades.none { it.metadata.isFromCache || it.metadata.hasPendingWrites() }) {
            // Solo limpiamos actividades públicas o de la cuenta activa para no borrar privadas de otra cuenta local.
            for (remoteId in activityDao.remoteIds()) {
                if (remoteId in actividades.keys) continue
                val local = activityDao.findByRemoteId(remoteId) ?: continue
                if (local.isPublic || (yo != null && local.creatorId == yo.id)) {
                    activityDao.deleteByRemoteId(remoteId)
                }
            }
        }

        val vistas = mutableSetOf<Pair<Int, Int>>()
        for (d in e.docsSolicitudes.values) {
            val actividad = d.getString("activityId")?.let { activityDao.findByRemoteId(it) } ?: continue
            val correo = d.getString("requesterEmail")?.trim()?.lowercase() ?: continue
            val nombre = d.getString("requesterName").orEmpty()
            val solicitanteId = asegurarUsuario(
                correo,
                nombre,
                d.getString("requesterNickname").orEmpty(),
                actualizarNombres = correo != miCorreo
            )
            val estado = d.getString("status") ?: ParticipationStatus.PENDING.name
            val creada = d.getLong("createdAtMillis") ?: 0L
            val existente = requestDao.findByActivityAndRequester(actividad.id, solicitanteId)
            if (existente == null) {
                requestDao.insertIgnore(
                    ParticipationRequestEntity(
                        activityId = actividad.id,
                        requesterId = solicitanteId,
                        status = estado,
                        createdAtMillis = creada
                    )
                )
            } else {
                requestDao.updateFromRemote(existente.id, estado, creada)
            }
            if (estado == ParticipationStatus.ACCEPTED.name) {
                val nombreParticipante = nombre.trim().ifBlank {
                    userDao.findById(solicitanteId)?.fullName?.trim().orEmpty()
                }
                requestDao.upsertParticipation(
                    ActivityParticipation(
                        activityId = actividad.id,
                        userId = solicitanteId,
                        name = nombreParticipante,
                        state = "PARTICIPANT"
                    )
                )
            } else {
                requestDao.deleteParticipation(actividad.id, solicitanteId)
            }
            vistas += actividad.id to solicitanteId
        }
        if (yo != null && e.solicitudes.none { it.metadata.isFromCache || it.metadata.hasPendingWrites() }) {
            // Solo eliminamos de la caché las solicitudes que pertenecen a la cuenta que terminó de sincronizar.
            requestDao.all()
                .filter { (it.activityId to it.requesterId) !in vistas }
                .forEach { fila ->
                    val actividad = activityDao.findById(fila.activityId)
                    val perteneceAMiCuenta = fila.requesterId == yo.id || actividad?.creatorId == yo.id
                    if (perteneceAMiCuenta && actividad?.remoteId != null) {
                        requestDao.deleteParticipation(fila.activityId, fila.requesterId)
                        requestDao.deleteRequest(fila.id)
                    }
                }
        }
    }

    private fun confirmadosDe(d: DocumentSnapshot, organizador: String): String {
        val participantes = d.get(PARTICIPANTES) as? Map<*, *> ?: return d.getString("confirmed").orEmpty()
        val nombres = participantes.values.mapNotNull { (it as? String)?.trim()?.takeIf(String::isNotBlank) }.sorted()
        return (listOf(organizador.trim()) + nombres).filter { it.isNotBlank() }.joinToString("|")
    }

    private suspend fun completarDatosViejos(e: Estado, miCorreo: String) {
        if (!e.confirmadoPorServidor) return
        val yo = userDao.findByEmail(miCorreo) ?: return

        for (d in e.docsSolicitudes.values) {
            if (d.getString("requesterEmail")?.trim()?.lowercase() != miCorreo) continue
            if (d.contains("creatorEmail") && d.contains("requesterName")) continue
            if (!yaCompletados.add("solicitud/${d.id}")) continue
            val actividad = d.getString("activityId")?.let { activityDao.findByRemoteId(it) } ?: continue
            participacionNube.publicarSolicitud(actividad.id, yo.id)
        }

        for (d in e.docsActividades.values) {
            if (d.getString("creatorEmail")?.trim()?.lowercase() != miCorreo) continue
            val actividad = activityDao.findByRemoteId(d.id) ?: continue
            val conLugar = (d.get(PARTICIPANTES) as? Map<*, *>)?.keys.orEmpty()
            requestDao.all()
                .filter { it.activityId == actividad.id && it.status == ParticipationStatus.ACCEPTED.name }
                .forEach { r ->
                    val correo = userDao.findById(r.requesterId)?.email?.trim()?.lowercase() ?: return@forEach
                    if (correo !in conLugar && yaCompletados.add("lugar/${d.id}/$correo")) {
                        participacionNube.publicarParticipacion(actividad.id, r.requesterId)
                    }
                }
        }
    }

    private suspend fun subirActividadesPendientes(miCorreo: String) {
        val yo = userDao.findByEmail(miCorreo) ?: return
        for (a in activityDao.sinSubir(yo.id)) {
            activityDao.update(a.copy(remoteId = nuevoIdActividad()))
            publicarActividad(a.id)
        }
    }

    private suspend fun asegurarUsuario(
        correo: String,
        nombre: String,
        apodo: String = "",
        actualizarNombres: Boolean = false
    ): Int {
        val existente = userDao.findByEmail(correo)
            ?: return userDao.insert(nuevoUsuario(correo, nombre, apodo)).toInt()
        if (actualizarNombres && nombre.isNotBlank() && apodo.isNotBlank()) {
            userDao.updateNames(correo, nombre, apodo)
        }
        return existente.id
    }

    private fun nuevoUsuario(correo: String, nombre: String, apodo: String) = UserEntity(
        fullName = nombre.ifBlank { correo.substringBefore("@") },
        nickname = apodo.ifBlank { correo.substringBefore("@") },
        gender = "",
        email = correo,
        birthDate = "",
        passwordHash = "",
        photoUri = null
    )

    fun nuevoIdActividad(): String = firestore.collection(ACTIVIDADES).document().id

    fun publicarUsuario(user: AuthUser) {
        val uid = auth.currentUser?.uid ?: return
        firestore.collection("users").document(uid).set(
            mapOf(
                "email" to user.email.trim().lowercase(),
                "fullName" to user.fullName,
                "nickname" to user.nickname
            )
        ).addOnFailureListener { Log.w(TAG, "publicarUsuario", it) }
    }

    suspend fun publicarActividad(localId: Int) {
        val a = activityDao.findById(localId) ?: return
        val remoteId = a.remoteId ?: return
        val creadorUser = a.creatorId?.let { userDao.findById(it) } ?: return
        val creadorCorreo = creadorUser.email.trim().lowercase()
        val organizerUsername = a.organizerUsername
            .ifBlank { usuarioDao.buscarPorCorreo(creadorCorreo)?.usuario.orEmpty() }
            .ifBlank { creadorUser.nickname }
        val datos = mutableMapOf<String, Any?>(
            "meetingPoint" to if (a.latitude != null && a.longitude != null) GeoPoint(a.latitude, a.longitude) else null,
            "title" to a.title,
            "category" to a.category,
            "description" to a.description,
            "dateTimeMillis" to a.dateTimeMillis,
            "place" to a.place,
            "distance" to a.distance,
            "organizerName" to a.organizerName,
            "organizerUsername" to organizerUsername,
            "maxParticipants" to a.maxParticipants,
            "confirmed" to a.confirmed,
            "creatorEmail" to creadorCorreo,
            "requiresApproval" to a.requiresApproval,
            "isPublic" to a.isPublic,
            "priceRange" to a.priceRange
        )
        withContext(Dispatchers.IO) { ActivityPhotoCodec.encodeToBase64(a.imageUri) }?.let {
            datos["imageBase64"] = it
        }
        // merge: si en este celular no está el archivo, no borra la foto que ya está en la nube
        firestore.collection(ACTIVIDADES).document(remoteId)
            .set(datos, SetOptions.merge())
            .addOnFailureListener { Log.w(TAG, "publicarActividad", it) }
    }

    suspend fun eliminarActividad(remoteId: String) {
        // Primero las solicitudes (las reglas consultan la actividad), luego la actividad
        val miCorreo = auth.currentUser?.email?.trim()?.lowercase()
        if (miCorreo != null) runCatching {
            firestore.collection(SOLICITUDES)
                .whereEqualTo("activityId", remoteId)
                .whereEqualTo("creatorEmail", miCorreo)
                .get().await()
                .documents.forEach { it.reference.delete() }
        }
        firestore.collection(ACTIVIDADES).document(remoteId).delete()
            .addOnFailureListener { Log.w(TAG, "eliminarActividad", it) }
    }

    suspend fun remoteIdDe(localId: Int): String? = activityDao.findById(localId)?.remoteId
    suspend fun existe(localId: Int): Boolean = activityDao.findById(localId) != null

    private companion object {
        const val TAG = "FirestoreSync"
        const val ACTIVIDADES = "activities"
        const val SOLICITUDES = "requests"
        const val PARTICIPANTES = "participants"
    }
}
