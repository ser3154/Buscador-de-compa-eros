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
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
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
    private val fotos: FotosSync,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val userDao = db.userDao()
    private val activityDao = db.activityDao()
    private val requestDao = db.participationRequestDao()
    private var job: Job? = null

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
        if (job?.isActive == true) return
        val miCorreo = auth.currentUser?.email?.trim()?.lowercase() ?: return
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
                launch { intentar("bajar fotos") { fotos.bajarFotosDe(correosDe(estado)) } }
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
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
        val actividades = e.docsActividades
        for (d in actividades.values) {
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
                confirmed = confirmadosDe(d, organizador),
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
        if (e.actividades.none { it.metadata.isFromCache }) {
            activityDao.remoteIds().filter { it !in actividades.keys }.forEach { activityDao.deleteByRemoteId(it) }
        }

        val vistas = mutableSetOf<Pair<Int, Int>>()
        for (d in e.docsSolicitudes.values) {
            val actividad = d.getString("activityId")?.let { activityDao.findByRemoteId(it) } ?: continue
            val correo = d.getString("requesterEmail")?.trim()?.lowercase() ?: continue
            val solicitanteId = asegurarUsuario(
                correo,
                d.getString("requesterName").orEmpty(),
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
            vistas += actividad.id to solicitanteId
        }
        if (e.solicitudes.none { it.metadata.isFromCache }) {
            requestDao.all()
                .filter { (it.activityId to it.requesterId) !in vistas }
                .filter { activityDao.findById(it.activityId)?.remoteId != null }
                .forEach { requestDao.deleteRequest(it.id) }
        }
    }

    private fun correosDe(e: Estado): List<String> {
        val correos = mutableListOf<String>()
        e.docsActividades.values.forEach { d ->
            d.getString("creatorEmail")?.let(correos::add)
            (d.get(PARTICIPANTES) as? Map<*, *>)?.keys?.mapNotNullTo(correos) { it as? String }
        }
        e.docsSolicitudes.values.forEach { d -> d.getString("requesterEmail")?.let(correos::add) }
        return correos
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
            publicarSolicitud(actividad.id, yo.id)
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
                        publicarParticipacion(actividad.id, r.requesterId)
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
            ),
            SetOptions.merge()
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
            "creatorEmail" to creador.trim().lowercase(),
            "requiresApproval" to a.requiresApproval,
            "isPublic" to a.isPublic,
            "priceRange" to a.priceRange
        )
        withContext(Dispatchers.IO) { imagenABase64(a.imageUri) }?.let { datos["imageBase64"] = it }
        // merge: si en este dispositivo no está el archivo, no borra la foto que ya está en la nube
        firestore.collection(ACTIVIDADES).document(remoteId)
            .set(datos, SetOptions.merge())
            .addOnFailureListener { Log.w(TAG, "publicarActividad", it) }
    }

    suspend fun publicarParticipacion(activityLocalId: Int, userLocalId: Int) {
        val a = activityDao.findById(activityLocalId) ?: return
        val remoteId = a.remoteId ?: return
        val persona = userDao.findById(userLocalId) ?: return
        val correo = persona.email.trim().lowercase()
        val r = requestDao.findByActivityAndRequester(activityLocalId, userLocalId)
        val valor: Any = if (r?.status == ParticipationStatus.ACCEPTED.name) persona.fullName.trim()
        else FieldValue.delete()
        firestore.collection(ACTIVIDADES).document(remoteId)
            .update(FieldPath.of(PARTICIPANTES, correo), valor)
            .addOnFailureListener { Log.w(TAG, "publicarParticipacion", it) }
    }

    suspend fun publicarSolicitud(activityLocalId: Int, requesterLocalId: Int) {
        val a = activityDao.findById(activityLocalId) ?: return
        val remoteId = a.remoteId ?: return
        val solicitante = userDao.findById(requesterLocalId) ?: return
        val correo = solicitante.email.trim().lowercase()
        val creador = a.creatorId?.let { userDao.findById(it) }?.email?.trim()?.lowercase() ?: return
        val r = requestDao.findByActivityAndRequester(activityLocalId, requesterLocalId)
        val ref = firestore.collection(SOLICITUDES).document("${remoteId}_$correo")
        val tarea = if (r == null) ref.delete() else ref.set(
            mapOf(
                "activityId" to remoteId,
                "requesterEmail" to correo,
                "creatorEmail" to creador,
                "requesterName" to solicitante.fullName,
                "requesterNickname" to solicitante.nickname,
                "status" to r.status,
                "createdAtMillis" to r.createdAtMillis
            )
        )
        tarea.addOnFailureListener { Log.w(TAG, "publicarSolicitud", it) }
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
        const val ACTIVIDADES = "activities"
        const val SOLICITUDES = "requests"
        const val PARTICIPANTES = "participants"
    }
}
