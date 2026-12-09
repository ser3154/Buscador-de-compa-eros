package servando.contreras.buscadordecompaerosdeactividades.data.repository

import android.util.Log
import kotlinx.coroutines.CancellationException
import servando.contreras.buscadordecompaerosdeactividades.data.remote.FirestoreSync
import servando.contreras.buscadordecompaerosdeactividades.data.remote.ParticipacionNubeSync
import servando.contreras.buscadordecompaerosdeactividades.data.remote.RemoteSyncResult
import servando.contreras.buscadordecompaerosdeactividades.domain.model.MeetingPoint
import servando.contreras.buscadordecompaerosdeactividades.domain.model.NewActivityData
import servando.contreras.buscadordecompaerosdeactividades.domain.model.ParticipationStatus
import servando.contreras.buscadordecompaerosdeactividades.domain.model.RequestFeedback
import servando.contreras.buscadordecompaerosdeactividades.domain.model.SyncStatus
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.ActivityRepository

class SyncedActivityRepository(
    private val local: RoomActivityRepository,
    private val sync: FirestoreSync,
    private val participacion: ParticipacionNubeSync
) : ActivityRepository by local {

    override suspend fun create(data: NewActivityData, organizer: String, creatorId: Int?) {
        val remoteId = sync.nuevoIdActividad()
        val id = local.createLocal(data, organizer, creatorId, remoteId)
        sync.publicarActividad(id)
    }

    override suspend fun edit(
        activityId: Int,
        userId: Int,
        title: String,
        description: String,
        place: String,
        meetingPoint: MeetingPoint?
    ): Boolean {
        if (!local.edit(activityId, userId, title, description, place, meetingPoint)) return false
        try {
            sync.publicarActividad(activityId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("SyncedActivityRepository", "Error al publicar la actividad ya guardada en Room", e)
        }
        return true
    }

    override suspend fun delete(activityId: Int, userId: Int) {
        val remoteId = sync.remoteIdDe(activityId)
        local.delete(activityId, userId)
        if (remoteId != null && !sync.existe(activityId)) sync.eliminarActividad(remoteId)
    }

    override suspend fun join(activityId: Int, userId: Int, userName: String) {
        local.join(activityId, userId, userName)
        if (participacion.sincronizarParticipacion(activityId, userId) is RemoteSyncResult.Rejected) {
            local.revertAcceptedTo(activityId, userId, fallbackStatus = null)
        }
    }

    override suspend fun leave(activityId: Int, userId: Int) {
        local.leave(activityId, userId)
        participacion.sincronizarParticipacion(activityId, userId)
    }

    override suspend fun requestParticipation(activityId: Int, requesterId: Int): RequestFeedback {
        val feedback = local.requestParticipation(activityId, requesterId)
        if (feedback.isError) return feedback
        return when (val remote = participacion.sincronizarParticipacion(activityId, requesterId)) {
            RemoteSyncResult.Confirmed -> feedback.copy(syncStatus = SyncStatus.CONFIRMED)
            RemoteSyncResult.PendingSync -> feedback.copy(
                message = "${feedback.message} Guardado en el dispositivo; pendiente de sincronizar.",
                syncStatus = SyncStatus.PENDING_SYNC
            )
            is RemoteSyncResult.Rejected -> {
                local.revertAcceptedTo(activityId, requesterId, fallbackStatus = null)
                RequestFeedback(remote.reason, isError = true, syncStatus = SyncStatus.REJECTED)
            }
        }
    }

    override suspend fun updateRequestStatus(
        requestId: Int,
        organizerId: Int,
        status: ParticipationStatus
    ): RequestFeedback {
        val ids = participacion.solicitudDe(requestId)
        val feedback = local.updateRequestStatus(requestId, organizerId, status)
        if (feedback.isError || ids == null) return feedback
        return when (val remote = participacion.sincronizarParticipacion(ids.first, ids.second)) {
            RemoteSyncResult.Confirmed -> feedback.copy(syncStatus = SyncStatus.CONFIRMED)
            RemoteSyncResult.PendingSync -> feedback.copy(
                message = "${feedback.message} Guardado en el dispositivo; pendiente de sincronizar.",
                syncStatus = SyncStatus.PENDING_SYNC
            )
            is RemoteSyncResult.Rejected -> {
                if (status == ParticipationStatus.ACCEPTED) {
                    local.revertAcceptedTo(ids.first, ids.second, fallbackStatus = ParticipationStatus.PENDING)
                }
                RequestFeedback(remote.reason, isError = true, syncStatus = SyncStatus.REJECTED)
            }
        }
    }
}
