package servando.contreras.buscadordecompaerosdeactividades

import android.app.Application
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import servando.contreras.buscadordecompaerosdeactividades.data.local.AppDatabase
import servando.contreras.buscadordecompaerosdeactividades.data.repository.RoomActivityRepository
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.ActivityRepository
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.AuthRepository
import servando.contreras.buscadordecompaerosdeactividades.domain.repository.SessionRepository
import servando.contreras.buscadordecompaerosdeactividades.data.repository.RoomAuthRepository
import servando.contreras.buscadordecompaerosdeactividades.data.repository.CoincideRepositorio

class CoincideApp : Application() {

    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val activityRepository: ActivityRepository by lazy {
        RoomActivityRepository(AppDatabase.get(this))
    }
    val authRepository: AuthRepository by lazy {
        RoomAuthRepository(this, AppDatabase.get(this).userDao())
    }
    val repositorio: CoincideRepositorio by lazy { CoincideRepositorio(AppDatabase.get(this)) }
    val sessionRepository: SessionRepository by lazy { repositorio }

    override fun onCreate() {
        super.onCreate()
        limpiarBaseDeDatosAnterior()
        alcance.launch { repositorio.prepararDatosIniciales() }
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
