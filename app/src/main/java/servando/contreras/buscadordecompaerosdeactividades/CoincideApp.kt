package servando.contreras.buscadordecompaerosdeactividades

import android.app.Application
import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import servando.contreras.buscadordecompaerosdeactividades.data.local.AmigosDePrueba
import servando.contreras.buscadordecompaerosdeactividades.data.local.AppDatabase
import servando.contreras.buscadordecompaerosdeactividades.data.local.AvisosLeidos
import servando.contreras.buscadordecompaerosdeactividades.data.remote.AmigosSync
import servando.contreras.buscadordecompaerosdeactividades.data.remote.FirestoreSync
import servando.contreras.buscadordecompaerosdeactividades.data.remote.ParticipacionNubeSync
import servando.contreras.buscadordecompaerosdeactividades.data.remote.PerfilesNubeSync
import servando.contreras.buscadordecompaerosdeactividades.data.repository.AjustesRepositorio
import servando.contreras.buscadordecompaerosdeactividades.data.repository.FirebaseAuthRepository
import servando.contreras.buscadordecompaerosdeactividades.data.repository.MisActividadesRepositorio
import servando.contreras.buscadordecompaerosdeactividades.data.repository.NotificacionesRepositorio
import servando.contreras.buscadordecompaerosdeactividades.data.repository.PerfilConNube
import servando.contreras.buscadordecompaerosdeactividades.data.repository.PerfilRepositorio
import servando.contreras.buscadordecompaerosdeactividades.data.repository.RoomActivityRepository
import servando.contreras.buscadordecompaerosdeactividades.data.repository.RoomAmigosRepository
import servando.contreras.buscadordecompaerosdeactividades.data.repository.SesionConCuenta
import servando.contreras.buscadordecompaerosdeactividades.data.repository.SesionRepositorio
import servando.contreras.buscadordecompaerosdeactividades.data.repository.SyncedActivityRepository
import servando.contreras.buscadordecompaerosdeactividades.data.repository.SyncedAmigosRepository
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.ActivityRepository
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.AjustesRepository
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.AmigosRepository
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.AuthRepository
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.MisActividadesRepository
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.NotificacionesRepository
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.PerfilRepository
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.SessionRepository

/**
 * Aquí se crean los repositorios una sola vez. Los ViewModels solo conocen las interfaces
 * (ActivityRepository, PerfilRepository...), así que cada responsabilidad se ensambla aquí.
 */
class CoincideApp : Application() {

    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val baseDeDatos by lazy { AppDatabase.get(this) }

    private val roomActivityRepository by lazy { RoomActivityRepository(baseDeDatos) }
    val participacionNubeSync: ParticipacionNubeSync by lazy { ParticipacionNubeSync(baseDeDatos) }
    val firestoreSync: FirestoreSync by lazy { FirestoreSync(this, baseDeDatos, participacionNubeSync) }
    val activityRepository: ActivityRepository by lazy {
        SyncedActivityRepository(roomActivityRepository, firestoreSync, participacionNubeSync)
    }
    val authRepository: AuthRepository by lazy {
        FirebaseAuthRepository(this, baseDeDatos.userDao(), firestoreSync)
    }

    val perfilesNubeSync: PerfilesNubeSync by lazy { PerfilesNubeSync(baseDeDatos) }
    val amigosSync: AmigosSync by lazy { AmigosSync(baseDeDatos, perfilesNubeSync) }
    val amigosRepository: AmigosRepository by lazy {
        SyncedAmigosRepository(RoomAmigosRepository(baseDeDatos), amigosSync, perfilesNubeSync)
    }

    private val ajustesRepositorioLocal by lazy { AjustesRepositorio(baseDeDatos) }
    private val perfilRepositorioLocal by lazy { PerfilRepositorio(baseDeDatos, ajustesRepositorioLocal) }
    private val sesionRepositorioLocal by lazy {
        SesionRepositorio(baseDeDatos, ajustesRepositorioLocal, perfilRepositorioLocal)
    }

    val sessionRepository: SessionRepository by lazy { SesionConCuenta(sesionRepositorioLocal, authRepository) }
    val perfilRepository: PerfilRepository by lazy { PerfilConNube(perfilRepositorioLocal, perfilesNubeSync) }
    val ajustesRepository: AjustesRepository get() = ajustesRepositorioLocal

    val misActividadesRepository: MisActividadesRepository by lazy {
        MisActividadesRepositorio(baseDeDatos.actividadDao(), sessionRepository)
    }
    val notificacionesRepository: NotificacionesRepository by lazy {
        NotificacionesRepositorio(
            baseDeDatos.notificacionDao(), ajustesRepository, sessionRepository,
            misActividadesRepository, amigosRepository, AvisosLeidos(this)
        )
    }

    override fun onCreate() {
        super.onCreate()
        limpiarBaseDeDatosAnterior()
        alcance.launch {
            ajustesRepositorioLocal.prepararAjustes()
            perfilRepositorioLocal.limpiarPerfilDeEjemplo()
            AmigosDePrueba.asegurarParaTodosLosPerfiles(baseDeDatos)
        }
        var correoActivo: String? = null
        FirebaseAuth.getInstance().addAuthStateListener { auth ->
            val nuevoCorreo = auth.currentUser?.email?.trim()?.lowercase()
            // Si cambia la cuenta sin pasar por null, cancelamos las escuchas de la sesión anterior.
            if (nuevoCorreo != correoActivo) {
                firestoreSync.stop()
                amigosSync.stop()
                correoActivo = nuevoCorreo
            }
            if (nuevoCorreo != null) {
                firestoreSync.start(alcance)
                amigosSync.start(alcance)
            }
        }
    }

    private fun limpiarBaseDeDatosAnterior() {
        val preferencias = getSharedPreferences("room_consolidation", Context.MODE_PRIVATE)
        val claveLimpieza = "base_perfil_anterior_eliminada"
        if (!preferencias.getBoolean(claveLimpieza, false)) {
            deleteDatabase("coincide_perfil.db")
            preferencias.edit().putBoolean(claveLimpieza, true).apply()
        }
    }
}
