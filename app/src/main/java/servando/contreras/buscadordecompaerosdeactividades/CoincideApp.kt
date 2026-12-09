package servando.contreras.buscadordecompaerosdeactividades

import android.app.Application
import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import servando.contreras.buscadordecompaerosdeactividades.data.local.AppDatabase
import servando.contreras.buscadordecompaerosdeactividades.data.local.AvisosLeidos
import servando.contreras.buscadordecompaerosdeactividades.data.remote.FirestoreSync
import servando.contreras.buscadordecompaerosdeactividades.data.remote.FotosSync
import servando.contreras.buscadordecompaerosdeactividades.data.repository.CoincideRepositorio
import servando.contreras.buscadordecompaerosdeactividades.data.repository.FirebaseAuthRepository
import servando.contreras.buscadordecompaerosdeactividades.data.repository.MisActividadesRepositorio
import servando.contreras.buscadordecompaerosdeactividades.data.repository.NotificacionesRepositorio
import servando.contreras.buscadordecompaerosdeactividades.data.repository.RoomActivityRepository
import servando.contreras.buscadordecompaerosdeactividades.data.repository.RoomAuthRepository
import servando.contreras.buscadordecompaerosdeactividades.data.repository.SesionConCuenta
import servando.contreras.buscadordecompaerosdeactividades.data.repository.SyncedActivityRepository
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.ActivityRepository
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.AjustesRepository
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.AuthRepository
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.MisActividadesRepository
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.NotificacionesRepository
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.PerfilRepository
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.SessionRepository
import servando.contreras.buscadordecompaerosdeactividades.data.remote.AmigosSync
import servando.contreras.buscadordecompaerosdeactividades.data.repository.PerfilConNube
import servando.contreras.buscadordecompaerosdeactividades.data.repository.RoomAmigosRepository
import servando.contreras.buscadordecompaerosdeactividades.data.repository.SyncedAmigosRepository
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.AmigosRepository

/**
 * Aquí se crean los repositorios una sola vez. Los ViewModels solo conocen las interfaces
 * (ActivityRepository, PerfilRepository...), así que cambiar Room por Firebase se hace aquí.
 */
class CoincideApp : Application() {

    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val baseDeDatos by lazy { AppDatabase.get(this) }

    private val roomActivityRepository by lazy { RoomActivityRepository(baseDeDatos) }
    val fotosSync: FotosSync by lazy { FotosSync(this, baseDeDatos) }
    val firestoreSync: FirestoreSync by lazy { FirestoreSync(this, baseDeDatos, fotosSync) }
    val activityRepository: ActivityRepository by lazy {
        SyncedActivityRepository(roomActivityRepository, firestoreSync)
    }
    val authRepository: AuthRepository by lazy {
        FirebaseAuthRepository(this, baseDeDatos.userDao(), firestoreSync)
    }
    val amigosSync: AmigosSync by lazy { AmigosSync(baseDeDatos, fotosSync) }
    val amigosRepository: AmigosRepository by lazy {
        SyncedAmigosRepository(RoomAmigosRepository(baseDeDatos), amigosSync)
    }

    private val repositorio: CoincideRepositorio by lazy { CoincideRepositorio(baseDeDatos) }
    val sessionRepository: SessionRepository by lazy { SesionConCuenta(repositorio, authRepository) }
    val perfilRepository: PerfilRepository by lazy { PerfilConNube(repositorio, amigosSync, fotosSync) }
    val ajustesRepository: AjustesRepository get() = repositorio

    /** nombre completo -> uri de la foto; lo usa MainActivity para repartirlo a las pantallas. */
    val fotosPorNombre: Flow<Map<String, String>> by lazy {
        baseDeDatos.userDao().observarFotos().map { lista -> lista.associate { it.nombre to it.foto } }
    }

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
        alcance.launch { repositorio.prepararBaseDeDatos() }
        FirebaseAuth.getInstance().addAuthStateListener { auth ->
            if (auth.currentUser != null) {
                firestoreSync.start(alcance)
                amigosSync.start(alcance)
            } else {
                firestoreSync.stop()
                amigosSync.stop()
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