package servando.contreras.buscadordecompaerosdeactividades.components

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.CancellationSignal
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.delay
import servando.contreras.buscadordecompaerosdeactividades.domain.model.MeetingPoint

@Composable
internal fun MeetingPointPicker(point: MeetingPoint?, enabled: Boolean, acquiring: Boolean, setAcquiring: (Boolean) -> Unit, onChange: (MeetingPoint?) -> Unit) {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(Context.LOCATION_SERVICE) as LocationManager }
    var message by remember { mutableStateOf("") }
    var settingsAction by remember { mutableStateOf<String?>(null) }
    val latestChange by rememberUpdatedState(onChange)
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (it[ACCESS_FINE_LOCATION] == true || it[ACCESS_COARSE_LOCATION] == true) {
            setAcquiring(true)
        } else {
            message = "Permiso denegado. Puedes conservar solo el nombre del lugar o habilitar el permiso en ajustes."
            settingsAction = Settings.ACTION_APPLICATION_DETAILS_SETTINGS
        }
    }

    if (acquiring && enabled) {
        DisposableEffect(manager) {
            val signal = CancellationSignal()
            try {
                val provider = when {
                    !LocationManagerCompat.isLocationEnabled(manager) -> null
                    hasPermission(context, ACCESS_FINE_LOCATION) && manager.isProviderEnabled(LocationManager.GPS_PROVIDER) ->
                        LocationManager.GPS_PROVIDER
                    manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
                    else -> null
                }
                if (provider == null) {
                    message = "Activa la ubicación del dispositivo o habilita la ubicación precisa y vuelve a intentarlo."
                    settingsAction = Settings.ACTION_LOCATION_SOURCE_SETTINGS
                    setAcquiring(false)
                } else {
                    @SuppressLint("MissingPermission")
                    fun requestFix() = LocationManagerCompat.getCurrentLocation(
                        manager, provider, signal, ContextCompat.getMainExecutor(context)
                    ) { location ->
                        if (!signal.isCanceled) {
                            if (location != null) {
                                latestChange(MeetingPoint(location.latitude, location.longitude))
                                message = ""
                            } else {
                                message = "No se obtuvo la ubicación. Inténtalo otra vez."
                            }
                            setAcquiring(false)
                        }
                    }
                    requestFix()
                }
            } catch (_: SecurityException) {
                message = "Revisa el permiso de ubicación y vuelve a intentarlo."
                setAcquiring(false)
            } catch (_: IllegalArgumentException) {
                message = "El proveedor de ubicación no está disponible."
                setAcquiring(false)
            }
            onDispose { signal.cancel() }
        }
        LaunchedEffect(Unit) {
            delay(20_000)
            message = "Se agotó el tiempo para obtener la ubicación. Puedes volver a intentarlo."
            setAcquiring(false)
        }
    }
    point?.let { Text("Coordenadas del encuentro: " + it.displayText()) }
    TextButton(enabled = enabled && !acquiring, onClick = {
        settingsAction = null
        message = ""
        if (hasPermission(context, ACCESS_COARSE_LOCATION) || hasPermission(context, ACCESS_FINE_LOCATION)) {
            setAcquiring(true)
        } else {
            permissions.launch(arrayOf(ACCESS_COARSE_LOCATION, ACCESS_FINE_LOCATION))
        }
    }) { Text(if (acquiring) "Buscando ubicación…" else "Usar mi ubicación actual") }
    if (point != null) {
        TextButton(enabled = enabled && !acquiring, onClick = { onChange(null) }) { Text("Quitar coordenadas") }
    }
    if (message.isNotEmpty()) Text(message)
    settingsAction?.let { action ->
        TextButton(onClick = {
            val intent = Intent(action)
            if (action == Settings.ACTION_APPLICATION_DETAILS_SETTINGS) {
                intent.data = android.net.Uri.fromParts("package", context.packageName, null)
            }
            try {
                context.startActivity(intent)
            } catch (_: ActivityNotFoundException) {
                message = "Abre los ajustes de ubicación desde la configuración de tu dispositivo."
            }
        }) { Text("Abrir ajustes") }
    }
}

private fun hasPermission(context: Context, permission: String) =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
