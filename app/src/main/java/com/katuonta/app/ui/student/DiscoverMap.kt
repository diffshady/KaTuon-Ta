package com.katuonta.app.ui.student

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.BitmapDrawable
import android.location.Location
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.katuonta.app.data.StudyPlace
import com.katuonta.app.ui.theme.BlueMid
import com.katuonta.app.ui.theme.PurpleEnd
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import java.io.File

/** General Santos City centre: where the map opens before places or a location fix are known. */
internal val DefaultCenter = GeoPoint(6.1164, 125.1716)

/**
 * OpenStreetMap of [places] as lettered pins, plus a blue dot for the student. Tapping a pin selects it;
 * tapping empty map clears the selection. The camera re-fits whenever the filtered set of places changes.
 */
@Composable
fun PlacesMap(
    places: List<StudyPlace>,
    userLocation: Location?,
    selectedId: String?,
    recenterRequest: Int,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val mapView = remember { createMapView(context) }
    val icons = remember { mutableMapOf<String, BitmapDrawable>() }

    @Suppress("DEPRECATION")
    val lifecycle = androidx.compose.ui.platform.LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            mapView.onDetach()
        }
    }

    val pinned = places.mapNotNull { p -> p.latitude?.let { lat -> p.longitude?.let { lng -> p to GeoPoint(lat, lng) } } }
    val user = userLocation?.let { GeoPoint(it.latitude, it.longitude) }
    // Only frame the student too when they're actually near the places (an emulator default can be another continent).
    val userNearby = user?.takeIf { u -> pinned.any { (_, p) -> p.distanceToAsDouble(u) < 30_000 } }

    LaunchedEffect(pinned.map { it.first.id }.sorted(), userNearby != null) {
        fit(mapView, pinned.map { it.second } + listOfNotNull(userNearby))
    }
    LaunchedEffect(recenterRequest, user != null) {
        if (recenterRequest > 0) {
            if (user != null) mapView.controller.animateTo(user, 16.0, 600L)
            else fit(mapView, pinned.map { it.second })
        }
    }

    AndroidView(factory = { mapView }, modifier = modifier, update = { map ->
        map.overlays.clear()
        map.overlays.add(MapEventsOverlay(object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean { onSelect(null); return true }
            override fun longPressHelper(p: GeoPoint?) = false
        }))
        // Selected pin last so it draws on top.
        pinned.sortedBy { it.first.id == selectedId }.forEach { (place, point) ->
            val selected = place.id == selectedId
            map.overlays.add(Marker(map).apply {
                position = point
                val letter = place.name.trim().firstOrNull()?.uppercase() ?: "•"
                icon = icons.getOrPut("$letter|$selected") { pinIcon(context, letter, selected) }
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                infoWindow = null
                setOnMarkerClickListener { _, _ -> onSelect(place.id); true }
            })
        }
        user?.let { point ->
            map.overlays.add(Marker(map).apply {
                position = point
                icon = icons.getOrPut("you") { userDot(context) }
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                infoWindow = null
                setOnMarkerClickListener { _, _ -> true }
            })
        }
        map.invalidate()
    })
}

internal fun createMapView(context: Context): MapView {
    Configuration.getInstance().apply {
        userAgentValue = context.packageName
        // Keep the tile cache in app storage so no storage permission is needed.
        osmdroidBasePath = File(context.cacheDir, "osmdroid")
        osmdroidTileCache = File(osmdroidBasePath, "tiles")
    }
    return MapView(context).apply {
        setTileSource(TileSourceFactory.MAPNIK)
        setMultiTouchControls(true)
        zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
        minZoomLevel = 4.0
        maxZoomLevel = 19.0
        controller.setZoom(14.0)
        controller.setCenter(DefaultCenter)
    }
}

private fun fit(map: MapView, points: List<GeoPoint>) {
    val apply = {
        when (points.size) {
            0 -> Unit
            1 -> { map.controller.setZoom(16.0); map.controller.setCenter(points.first()) }
            // Padding keeps edge pins clear of the attribution label and the hint card over the map.
            else -> map.zoomToBoundingBox(BoundingBox.fromGeoPointsSafe(points), false, (72 * map.resources.displayMetrics.density).toInt())
        }
    }
    // Run after layout settles: framing too early centres the map on the wrong spot.
    if (map.width > 0 && map.height > 0) map.post { apply() } else map.addOnFirstLayoutListener { _, _, _, _, _ -> map.post { apply() } }
}

/** A round pin with the place's initial and a pointer at the bottom; the selected one is larger and purple. */
internal fun pinIcon(context: Context, letter: String, selected: Boolean): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val size = ((if (selected) 58 else 44) * density).toInt()
    val tip = (10 * density)
    val bitmap = Bitmap.createBitmap(size, (size + tip).toInt(), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val r = size / 2f
    val stroke = 3 * density
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (selected) PurpleEnd.toArgb() else android.graphics.Color.WHITE }
    val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (selected) android.graphics.Color.WHITE else BlueMid.toArgb()
        style = Paint.Style.STROKE
        strokeWidth = stroke
    }
    val pointer = Path().apply {
        moveTo(r - tip, size - tip * 1.2f)
        lineTo(r, size + tip - stroke)
        lineTo(r + tip, size - tip * 1.2f)
        close()
    }
    canvas.drawPath(pointer, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (selected) PurpleEnd.toArgb() else BlueMid.toArgb() })
    canvas.drawCircle(r, r, r - stroke, fill)
    canvas.drawCircle(r, r, r - stroke, border)
    val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size * 0.44f
        textAlign = Paint.Align.CENTER
        typeface = android.graphics.Typeface.DEFAULT_BOLD
        color = if (selected) android.graphics.Color.WHITE else BlueMid.toArgb()
    }
    if (letter.isEmpty()) {
        // Plain location pin (picker previews): a white centre dot.
        canvas.drawCircle(r, r, r * 0.3f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE })
    } else {
        canvas.drawText(letter, r, r - (text.ascent() + text.descent()) / 2, text)
    }
    return BitmapDrawable(context.resources, bitmap)
}

private fun userDot(context: Context): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val size = (22 * density).toInt()
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val r = size / 2f
    canvas.drawCircle(r, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE })
    canvas.drawCircle(r, r, r - 4 * density, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF2F80ED.toInt() })
    return BitmapDrawable(context.resources, bitmap)
}
