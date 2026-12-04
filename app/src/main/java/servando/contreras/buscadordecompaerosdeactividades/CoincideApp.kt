package servando.contreras.buscadordecompaerosdeactividades

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import servando.contreras.buscadordecompaerosdeactividades.model.data.AppDatabase
import servando.contreras.buscadordecompaerosdeactividades.model.data.CoincideRepositorio

class CoincideApp : Application() {

    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val repositorio: CoincideRepositorio by lazy { CoincideRepositorio(AppDatabase.obtener(this)) }

    override fun onCreate() {
        super.onCreate()
        alcance.launch { repositorio.prepararDatosIniciales() }
    }
}
