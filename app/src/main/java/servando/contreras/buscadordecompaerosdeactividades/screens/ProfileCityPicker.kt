package servando.contreras.buscadordecompaerosdeactividades.screens

import android.location.Geocoder
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import servando.contreras.buscadordecompaerosdeactividades.components.MeetingPointPicker
import servando.contreras.buscadordecompaerosdeactividades.domain.model.MeetingPoint
import java.io.IOException
import java.util.Locale

/** Las coordenadas solo se usan para sugerir una ciudad editable. */
@Composable
internal fun ProfileCityPicker(onCity: (String) -> Unit) {
    val context = LocalContext.current
    val select by rememberUpdatedState(onCity)
    var acquiring by remember { mutableStateOf(false) }
    var point by remember { mutableStateOf<MeetingPoint?>(null) }
    var message by remember { mutableStateOf("") }
    MeetingPointPicker(null, point == null, acquiring, { acquiring = it }) { point = it }
    point?.let { fix ->
        LaunchedEffect(fix) {
            val city = withContext(Dispatchers.IO) {
                if (!Geocoder.isPresent()) return@withContext null
                try {
                    @Suppress("DEPRECATION")
                    val address = Geocoder(context, Locale.getDefault())
                        .getFromLocation(fix.latitude, fix.longitude, 1)?.firstOrNull()
                    address?.locality ?: address?.subAdminArea
                } catch (_: IOException) {
                    null
                }
            }
            if (city.isNullOrBlank()) message = "Escribe tu ciudad. No se pudo identificar con el GPS."
            else {
                select(city)
                message = "Revisa la ciudad y guarda los cambios."
            }
            point = null
        }
    }
    if (message.isNotEmpty()) Text(message)
}
