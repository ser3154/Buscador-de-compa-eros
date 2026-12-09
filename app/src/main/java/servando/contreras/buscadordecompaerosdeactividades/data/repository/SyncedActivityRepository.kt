package servando.contreras.buscadordecompaerosdeactividades.data.repository

import servando.contreras.buscadordecompaerosdeactividades.domain.model.MeetingPoint
import android.util.Log
import kotlinx.coroutines.CancellationException
import servando.contreras.buscadordecompaerosdeactividades.data.remote.FirestoreSync
import servando.contreras.buscadordecompaerosdeactividades.domain.model.NewActivityData
import servando.contreras.buscadordecompaerosdeactividades.domain.model.ParticipationStatus
import servando.contreras.buscadordecompaerosdeactividades.domain.model.RequestFeedback
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.ActivityRepository

class SyncedActivityRepository(
    private val local: RoomActivityRepository,
    private val sync: FirestoreSync
) : ActivityRepository by local {

    override suspend fun create(data: NewActivityData, organizer: String, creatorId: Int?) {
        val remoteId = sync.nuevoIdActividad()
        val id = local.createLocal(data, organizer, creatorId, remoteId)
        sync.publicarActividad(id)
    }

    override suspend fun edit(activityId: Int, userId: Int, title: String, description: String, place: String, meetingPoint: MeetingPoint?): Boolean {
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
        sync.publicarSolicitud(activityId, userId)
        sync.publicarParticipacion(activityId, userId)
    }

    override suspend fun leave(activityId: Int, userId: Int) {
        local.leave(activityId, userId)
        sync.publicarSolicitud(activityId, userId)   // la fila ya no existe -> se borra en la nube
        sync.publicarParticipacion(activityId, userId)
    }

    override suspend fun requestParticipation(activityId: Int, requesterId: Int): RequestFeedback {
        val feedback = local.requestParticipation(activityId, requesterId)
        if (!feedback.isError) sync.publicarSolicitud(activityId, requesterId)
        return feedback
    }

    override suspend fun updateRequestStatus(
        requestId: Int,
        organizerId: Int,
        status: ParticipationStatus
    ): RequestFeedback {
        val ids = sync.solicitudDe(requestId)
        val feedback = local.updateRequestStatus(requestId, organizerId, status)
        if (!feedback.isError && ids != null) {
            sync.publicarSolicitud(ids.first, ids.second)
            sync.publicarParticipacion(ids.first, ids.second)
        }
        return feedback
    }
}