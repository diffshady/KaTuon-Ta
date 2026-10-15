package com.katuonta.app.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.katuonta.app.data.StudyPlace

/** The phone's position for distance filters. [request] asks for permission first when needed. */
class UserLocation internal constructor() {
    var location by mutableStateOf<Location?>(null)
        internal set
    var denied by mutableStateOf(false)
        internal set
    var locating by mutableStateOf(false)
        internal set
    internal var launch: () -> Unit = {}

    fun request() = launch()

    /** Straight-line distance to [place] in km, or null without a fix or map pin. */
    fun kmTo(place: StudyPlace): Double? {
        val here = location ?: return null
        val lat = place.latitude ?: return null
        val lng = place.longitude ?: return null
        val out = FloatArray(1)
        Location.distanceBetween(here.latitude, here.longitude, lat, lng, out)
        return out[0] / 1000.0
    }
}

@Composable
fun rememberUserLocation(): UserLocation {
    val context = LocalContext.current
    val state = remember { UserLocation() }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.any { it }) fetch(context, state) else state.denied = true
    }
    state.launch = {
        if (hasPermission(context)) fetch(context, state)
        else permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }
    // Already allowed earlier: get a fix straight away so distances show without a tap.
    LaunchedEffect(Unit) { if (hasPermission(context)) fetch(context, state) }
    return state
}

private fun hasPermission(context: Context) = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
    .any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

@SuppressLint("MissingPermission")
private fun fetch(context: Context, state: UserLocation) {
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    val providers = manager.getProviders(true)
    state.denied = false
    providers.mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
        .maxByOrNull { it.time }
        ?.let { state.location = it }

    val provider = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).firstOrNull { it in providers }
        ?: providers.firstOrNull() ?: return
    state.locating = state.location == null
    val onFix: (Location?) -> Unit = { fix ->
        if (fix != null) state.location = fix
        state.locating = false
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        manager.getCurrentLocation(provider, null, ContextCompat.getMainExecutor(context)) { onFix(it) }
    } else {
        @Suppress("DEPRECATION")
        manager.requestSingleUpdate(provider, { onFix(it) }, Looper.getMainLooper())
    }
}

/** "350 m" under a kilometre, otherwise "2.4 km". */
fun distanceLabel(km: Double): String =
    if (km < 1) "${(km * 1000).toInt().coerceAtLeast(10) / 10 * 10} m" else String.format("%.1f km", km)
