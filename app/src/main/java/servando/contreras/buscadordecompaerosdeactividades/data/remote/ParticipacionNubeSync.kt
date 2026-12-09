package servando.contreras.buscadordecompaerosdeactividades.data.remote

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import servando.contreras.buscadordecompaerosdeactividades.data.local.AppDatabase
import servando.contreras.buscadordecompaerosdeactividades.domain.model.ParticipationStatus

sealed interface RemoteSyncResult {
    data object Confirmed : RemoteSyncResult
    data object PendingSync : RemoteSyncResult
    data class Rejected(val reason: String) : RemoteSyncResult
}

private class RemoteQuotaRejectedException(message: String) : Exception(message)

/**
 * Ejecuta las escrituras y transacciones de participación en Firestore.
 * Mantiene juntas la validación del último lugar y su asignación para evitar cupos duplicados.
 */
class ParticipacionNubeSync(
    db: AppDatabase,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val userDao = db.userDao()
    private val activityDao = db.activityDao()
    private val requestDao = db.participationRequestDao()

    suspend fun sincronizarParticipacion(activityLocalId: Int, requesterLocalId: Int): RemoteSyncResult {
        if (auth.currentUser == null) return RemoteSyncResult.PendingSync
        val a = activityDao.findById(activityLocalId) ?: return RemoteSyncResult.PendingSync
        val remoteId = a.remoteId ?: return RemoteSyncResult.PendingSync
        val solicitante = userDao.findById(requesterLocalId) ?: return RemoteSyncResult.PendingSync
        val creador = a.creatorId?.let { userDao.findById(it) }?.email?.trim()?.lowercase()
            ?: return RemoteSyncResult.PendingSync
        val correo = solicitante.email.trim().lowercase()
        val r = requestDao.findByActivityAndRequester(activityLocalId, requesterLocalId)

        val actRef = firestore.collection(ACTIVIDADES).document(remoteId)
        val reqRef = firestore.collection(SOLICITUDES).document("${remoteId}_$correo")
        val payloadSolicitud = r?.let {
            mapOf(
                "activityId" to remoteId,
                "requesterEmail" to correo,
                "creatorEmail" to creador,
                "requesterName" to solicitante.fullName,
                "requesterNickname" to solicitante.nickname,
                "status" to it.status,
                "createdAtMillis" to it.createdAtMillis
            )
        }

        return try {
            if (r?.status == ParticipationStatus.ACCEPTED.name && payloadSolicitud != null) {
                firestore.runTransaction { tx ->
                    val snap = tx.get(actRef)
                    if (!snap.exists()) {
                        throw RemoteQuotaRejectedException("La actividad ya no existe en el servidor.")
                    }
                    val dateMillis = snap.getLong("dateTimeMillis") ?: 0L
                    if (dateMillis <= System.currentTimeMillis()) {
                        throw RemoteQuotaRejectedException("La actividad ya inició y no admite nuevos participantes.")
                    }
                    val maxParticipants = snap.getLong("maxParticipants")?.toInt() ?: a.maxParticipants
                    val currentMap = snap.get(PARTICIPANTES) as? Map<*, *> ?: emptyMap<Any, Any>()
                    val yaTieneLugar = currentMap.containsKey(correo)
                    // +1 porque el organizador ocupa el primer lugar.
                    if (!yaTieneLugar && currentMap.size + 1 >= maxParticipants) {
                        throw RemoteQuotaRejectedException(
                            "El cupo de «${a.title}» se llenó en el servidor (${currentMap.size + 1} de $maxParticipants)."
                        )
                    }
                    tx.set(reqRef, payloadSolicitud)
                    tx.update(actRef, FieldPath.of(PARTICIPANTES, correo), solicitante.fullName.trim())
                }.await()
                RemoteSyncResult.Confirmed
            } else {
                val batch = firestore.batch()
                if (payloadSolicitud == null) batch.delete(reqRef) else batch.set(reqRef, payloadSolicitud)
                batch.update(actRef, FieldPath.of(PARTICIPANTES, correo), FieldValue.delete())
                batch.commit().await()
                RemoteSyncResult.Confirmed
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: RemoteQuotaRejectedException) {
            RemoteSyncResult.Rejected(e.message ?: "El cupo está completo en el servidor.")
        } catch (e: Exception) {
            Log.w(TAG, "sincronizarParticipacion pendiente de red", e)
            RemoteSyncResult.PendingSync
        }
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

    suspend fun solicitudDe(requestId: Int): Pair<Int, Int>? =
        requestDao.findById(requestId)?.let { it.activityId to it.requesterId }

    private companion object {
        const val TAG = "ParticipacionNubeSync"
        const val ACTIVIDADES = "activities"
        const val SOLICITUDES = "requests"
        const val PARTICIPANTES = "participants"
    }
}
