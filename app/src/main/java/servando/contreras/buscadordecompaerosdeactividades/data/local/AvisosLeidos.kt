package servando.contreras.buscadordecompaerosdeactividades.data.local

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * Recuerda qué avisos calculados (solicitudes, respuestas, recordatorios) ya leyó cada perfil.
 * Los avisos guardados en la tabla "notificaciones" usan su propia columna "leida".
 */
class AvisosLeidos(context: Context, archivo: String = "avisos_leidos") {

    private val preferencias = context.getSharedPreferences(archivo, Context.MODE_PRIVATE)

    fun de(perfilId: Long): Flow<Set<String>> = callbackFlow {
        val clave = claveDe(perfilId)
        fun enviar() = trySend(preferencias.getStringSet(clave, emptySet()).orEmpty().toSet())
        val escucha = SharedPreferences.OnSharedPreferenceChangeListener { _, cambiada ->
            if (cambiada == clave) enviar()
        }
        enviar()
        preferencias.registerOnSharedPreferenceChangeListener(escucha)
        awaitClose { preferencias.unregisterOnSharedPreferenceChangeListener(escucha) }
    }

    fun marcar(perfilId: Long, claves: Collection<String>) {
        if (claves.isEmpty()) return
        val clave = claveDe(perfilId)
        val actuales = preferencias.getStringSet(clave, emptySet()).orEmpty()
        preferencias.edit().putStringSet(clave, actuales + claves).apply()
    }

    private fun claveDe(perfilId: Long) = "perfil_$perfilId"
}
