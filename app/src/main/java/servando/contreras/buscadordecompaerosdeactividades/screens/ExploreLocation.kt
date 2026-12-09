package servando.contreras.buscadordecompaerosdeactividades.screens

import java.util.Locale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.annotation.SuppressLint
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import servando.contreras.buscadordecompaerosdeactividades.domain.model.MeetingPoint

internal fun distanceMeters(from: MeetingPoint?, to: MeetingPoint?): Float? {
    if (from == null || to == null) return null
    val result = FloatArray(1)
    Location.distanceBetween(from.latitude, from.longitude, to.latitude, to.longitude, result)
    return result[0]
}

internal fun placeWithDistance(place: String, meters: Float?): String =
    if (meters == null) place else String.format(Locale.getDefault(), "%s · %.1f km", place, meters / 1000.0)

/** Devuelve la ubicación mientras la pantalla que necesita distancias está visible. */
@Composable
internal fun currentPlanOrigin(hasMeetingPoints: Boolean): MeetingPoint? {
    if (!hasMeetingPoints || LocalInspectionMode.current) return null
    var origin by remember { mutableStateOf<MeetingPoint?>(null) }
    ObservePlanLocation(onPosition = { origin = it }) { request ->
        TextButton(onClick = request) { Text("Usar mi ubicación para ver distancias") }
    }
    return origin
}

@Composable
@SuppressLint("MissingPermission")
private fun ObservePlanLocation(
    onPosition: (MeetingPoint?) -> Unit,
    permissionButton: @Composable (request: () -> Unit) -> Unit
) {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(LocationManager::class.java) }
    val report by rememberUpdatedState(onPosition)
    var needsPermission by remember { mutableStateOf(false) }
    var permissionRevision by remember { mutableIntStateOf(0) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        permissionRevision++
    }

    LifecycleResumeEffect(manager, permissionRevision) {
        val fine = ContextCompat.checkSelfPermission(context, ACCESS_FINE_LOCATION) == PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, ACCESS_COARSE_LOCATION) == PERMISSION_GRANTED
        needsPermission = !fine && !coarse
        var active = true
        val fixes = mutableMapOf<String, Location>()
        fun publish() {
            if (active) {
                val latest = fixes.values.maxByOrNull { it.elapsedRealtimeNanos }
                report(latest?.let { MeetingPoint(it.latitude, it.longitude) })
            }
        }
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                val provider = location.provider ?: return
                val previous = fixes[provider]
                if (previous == null || location.elapsedRealtimeNanos >= previous.elapsedRealtimeNanos) {
                    fixes[provider] = location
                    publish()
                }
            }
            override fun onProviderDisabled(provider: String) {
                fixes.remove(provider)
                publish()
            }
            override fun onProviderEnabled(provider: String) = Unit
            @Deprecated("Para dispositivos anteriores a Android 10")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        }
        if (!needsPermission && manager != null) {
            val providers = listOfNotNull(LocationManager.GPS_PROVIDER.takeIf { fine }, LocationManager.NETWORK_PROVIDER)
            for (provider in providers.filter { it in manager.allProviders }) {
                try {
                    manager.getLastKnownLocation(provider)?.let { last ->
                        fixes[provider] = last
                    }
                    manager.requestLocationUpdates(provider, 5_000L, 10f, listener, Looper.getMainLooper())
                } catch (_: SecurityException) {
                    // El permiso puede cambiar mientras se registra el proveedor.
                } catch (_: IllegalArgumentException) {
                    // El proveedor dejó de estar disponible.
                }
            }
            publish()
        }
        onPauseOrDispose {
            active = false
            manager?.removeUpdates(listener)
            report(null)
        }
    }
    val prefs = remember(context) { context.getSharedPreferences("location_prompt", 0) }
    LaunchedEffect(needsPermission) {
        if (needsPermission && !prefs.getBoolean("asked", false)) {
            prefs.edit().putBoolean("asked", true).apply()
            launcher.launch(arrayOf(ACCESS_COARSE_LOCATION, ACCESS_FINE_LOCATION))
        }
    }
    if (needsPermission) permissionButton { launcher.launch(arrayOf(ACCESS_COARSE_LOCATION, ACCESS_FINE_LOCATION)) }
}
