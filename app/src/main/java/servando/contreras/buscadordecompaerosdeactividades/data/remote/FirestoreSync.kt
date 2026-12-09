package servando.contreras.buscadordecompaerosdeactividades.data.remote

import com.google.firebase.firestore.GeoPoint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import android.util.Log
import androidx.room.withTransaction
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.QuerySnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import servando.contreras.buscadordecompaerosdeactividades.data.local.AppDatabase
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.ActivityEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.ParticipationRequestEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.UserEntity
import servando.contreras.buscadordecompaerosdeactividades.domain.model.AuthUser
import servando.contreras.buscadordecompaerosdeactividades.domain.model.ParticipationState
import servando.contreras.buscadordecompaerosdeactividades.domain.model.ParticipationStatus


class FirestoreSync(
    private val context: Context,
    private val db: AppDatabase,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val userDao = db.userDao()
    private val activityDao = db.activityDao()
    private val requestDao = db.participationRequestDao()
    private var job: Job? = null

    private class Estado(
        val usuarios: QuerySnapshot,
        val actividades: QuerySnapshot,
        val solicitudes: QuerySnapshot
    )

    fun start(scope: CoroutineScope) {
        if (job?.isActive == true) return
        job = scope.launch {
            combine(snapshots("users"), snapshots("activities"), snapshots("requests")) { u, a, r ->
                Estado(u, a, r)
            }.collect { estado ->
                try {
                    aplicar(estado)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "No se pudo aplicar el snapshot", e)
                }
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
    }

    private fun snapshots(coleccion: String): Flow<QuerySnapshot> = callbackFlow {
        val registro = firestore.collection(coleccion).addSnapshotListener { snap, error ->
            if (error != null) Log.w(TAG, "Listener de $coleccion", error)
            if (snap != null) trySend(snap)
        }
        awaitClose { registro.remove() }
    }

    private suspend fun aplicar(e: Estado) = db.withTransaction {
        val miCorreo = auth.currentUser?.email?.trim()?.lowercase()

        for (d in e.usuarios.documents) {
            val correo = d.getString("email")?.trim()?.lowercase() ?: continue
            val nombre = d.getString("fullName").orEmpty()
            val apodo = d.getString("nickname").orEmpty()
            if (userDao.findByEmail(correo) == null) {
                userDao.insert(nuevoUsuario(correo, nombre, apodo))
            } else if (nombre.isNotBlank() && apodo.isNotBlank()) {
                userDao.updateNames(correo, nombre, apodo)
            }
        }

        val remotas = mutableSetOf<String>()
        for (d in e.actividades.documents) {
            remotas += d.id
            val creadorCorreo = d.getString("creatorEmail")?.trim()?.lowercase()
            val organizador = d.getString("organizerName").orEmpty()
            val creadorId = creadorCorreo?.let { asegurarUsuario(it, organizador) }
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
                confirmed = d.getString("confirmed").orEmpty(),
                participation = if (creadorCorreo != null && creadorCorreo == miCorreo)
                    ParticipationState.CREATOR.name else ParticipationState.VISITOR.name,
                creatorId = creadorId,
                requiresApproval = d.getBoolean("requiresApproval") ?: false,
                isPublic = d.getBoolean("isPublic") ?: true,
                priceRange = d.getString("priceRange").orEmpty(),
                imageUri = imagenLocal(d, existente?.imageUri),
                remoteId = d.id
            )
            if (existente == null) activityDao.insert(entidad) else activityDao.update(entidad)
        }
        if (!e.actividades.metadata.isFromCache) {
            activityDao.remoteIds().filter { it !in remotas }.forEach { activityDao.deleteByRemoteId(it) }
        }

        val vistas = mutableSetOf<Pair<Int, Int>>()
        for (d in e.solicitudes.documents) {
            val actividad = d.getString("activityId")?.let { activityDao.findByRemoteId(it) } ?: continue
            val correo = d.getString("requesterEmail")?.trim()?.lowercase() ?: continue
            val solicitanteId = asegurarUsuario(correo, correo.substringBefore("@"))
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
            vistas += actividad.id to solicitanteId
        }
        if (!e.solicitudes.metadata.isFromCache) {
            requestDao.all()
                .filter { (it.activityId to it.requesterId) !in vistas }
                .filter { activityDao.findById(it.activityId)?.remoteId != null }
                .forEach { requestDao.deleteRequest(it.id) }
        }
    }

    private suspend fun asegurarUsuario(correo: String, nombre: String): Int =
        userDao.findByEmail(correo)?.id
            ?: userDao.insert(nuevoUsuario(correo, nombre, correo.substringBefore("@"))).toInt()

    private fun nuevoUsuario(correo: String, nombre: String, apodo: String) = UserEntity(
        fullName = nombre.ifBlank { correo.substringBefore("@") },
        nickname = apodo.ifBlank { correo.substringBefore("@") },
        gender = "",
        email = correo,
        birthDate = "",
        passwordHash = "",
        photoUri = null
    )

    fun nuevoIdActividad(): String = firestore.collection("activities").document().id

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
        val creador = a.creatorId?.let { userDao.findById(it) }?.email ?: return
        val datos = mutableMapOf<String, Any?>(
            "meetingPoint" to if (a.latitude != null && a.longitude != null) GeoPoint(a.latitude, a.longitude) else null,
            "title" to a.title,
            "category" to a.category,
            "description" to a.description,
            "dateTimeMillis" to a.dateTimeMillis,
            "place" to a.place,
            "distance" to a.distance,
            "organizerName" to a.organizerName,
            "maxParticipants" to a.maxParticipants,
            "confirmed" to a.confirmed,
            "creatorEmail" to creador.lowercase(),
            "requiresApproval" to a.requiresApproval,
            "isPublic" to a.isPublic,
            "priceRange" to a.priceRange
        )
        withContext(Dispatchers.IO) { imagenABase64(a.imageUri) }?.let { datos["imageBase64"] = it }
        // merge: si en este dispositivo no está el archivo, no borra la foto que ya está en la nube
        firestore.collection("activities").document(remoteId)
            .set(datos, SetOptions.merge())
            .addOnFailureListener { Log.w(TAG, "publicarActividad", it) }
    }

    /** Cualquier participante puede cambiar solo este campo (lo permiten las reglas). */
    suspend fun publicarConfirmados(localId: Int) {
        val a = activityDao.findById(localId) ?: return
        val remoteId = a.remoteId ?: return
        firestore.collection("activities").document(remoteId)
            .update("confirmed", a.confirmed)
            .addOnFailureListener { Log.w(TAG, "publicarConfirmados", it) }
    }

    suspend fun publicarSolicitud(activityLocalId: Int, requesterLocalId: Int) {
        val a = activityDao.findById(activityLocalId) ?: return
        val remoteId = a.remoteId ?: return
        val correo = userDao.findById(requesterLocalId)?.email?.lowercase() ?: return
        val r = requestDao.findByActivityAndRequester(activityLocalId, requesterLocalId)
        val ref = firestore.collection("requests").document("${remoteId}_$correo")
        val tarea = if (r == null) ref.delete() else ref.set(
            mapOf(
                "activityId" to remoteId,
                "requesterEmail" to correo,
                "status" to r.status,
                "createdAtMillis" to r.createdAtMillis
            )
        )
        tarea.addOnFailureListener { Log.w(TAG, "publicarSolicitud", it) }
    }

    suspend fun eliminarActividad(remoteId: String) {
        // Primero las solicitudes (las reglas consultan la actividad), luego la actividad
        runCatching {
            firestore.collection("requests").whereEqualTo("activityId", remoteId).get().await()
                .documents.forEach { it.reference.delete() }
        }
        firestore.collection("activities").document(remoteId).delete()
            .addOnFailureListener { Log.w(TAG, "eliminarActividad", it) }
    }

    suspend fun remoteIdDe(localId: Int): String? = activityDao.findById(localId)?.remoteId
    suspend fun existe(localId: Int): Boolean = activityDao.findById(localId) != null
    suspend fun solicitudDe(requestId: Int): Pair<Int, Int>? =
        requestDao.findById(requestId)?.let { it.activityId to it.requesterId }


    private fun imagenABase64(uriTexto: String?): String? {
        val ruta = uriTexto?.let { Uri.parse(it).path } ?: return null
        if (!File(ruta).exists()) return null

        val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(ruta, limites)
        var muestreo = 1
        while (limites.outWidth / muestreo > 1024 || limites.outHeight / muestreo > 1024) muestreo *= 2
        val bitmap = BitmapFactory.decodeFile(
            ruta, BitmapFactory.Options().apply { inSampleSize = muestreo }
        ) ?: return null

        var calidad = 75
        var bytes: ByteArray
        do {
            val salida = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, calidad, salida)
            bytes = salida.toByteArray()
            calidad -= 15
        } while (bytes.size > 500_000 && calidad > 10)
        if (bytes.size > 500_000) return null
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    private fun imagenLocal(d: DocumentSnapshot, actual: String?): String? {
        if (actual != null && File(Uri.parse(actual).path.orEmpty()).exists()) return actual
        val base64 = d.getString("imageBase64") ?: return actual
        return runCatching {
            val carpeta = File(context.filesDir, "activity_photos").apply { mkdirs() }
            val archivo = File(carpeta, "${d.id}.jpg")
            archivo.writeBytes(Base64.decode(base64, Base64.DEFAULT))
            Uri.fromFile(archivo).toString()
        }.getOrDefault(actual)
    }

    private companion object {
        const val TAG = "FirestoreSync"
    }
}