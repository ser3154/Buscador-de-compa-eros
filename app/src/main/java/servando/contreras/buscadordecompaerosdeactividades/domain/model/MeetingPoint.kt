package servando.contreras.buscadordecompaerosdeactividades.domain.model

import java.io.Serializable

data class MeetingPoint(val latitude: Double, val longitude: Double) : Serializable {
    fun displayText(): String = java.lang.String.format(java.util.Locale.US, "%.5f, %.5f", latitude, longitude)
}
