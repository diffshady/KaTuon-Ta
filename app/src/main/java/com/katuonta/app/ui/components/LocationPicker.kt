package com.katuonta.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.EditLocationAlt
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.katuonta.app.ui.student.DefaultCenter
import com.katuonta.app.ui.student.createMapView
import com.katuonta.app.ui.student.pinIcon
import com.katuonta.app.ui.theme.BlueMid
import com.katuonta.app.ui.theme.DangerInk
import com.katuonta.app.ui.theme.Hairline
import com.katuonta.app.ui.theme.Ink
import com.katuonta.app.ui.theme.MutedInk
import com.katuonta.app.ui.theme.PurpleEnd
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.overlay.Marker
import java.util.Locale

/** "6.13020, 125.16870" — five decimals is about a metre. */
fun coordinateLabel(lat: Double, lng: Double): String = String.format(Locale.US, "%.5f, %.5f", lat, lng)

/**
 * Card showing where a place is: a small map with its pin and a button to set or change it in the full-screen
 * picker. [error] outlines the card in red (e.g. a required location that's missing).
 */
@Composable
fun LocationField(
    latitude: Double?,
    longitude: Double?,
    onChange: (Double, Double) -> Unit,
    title: String = "Map location",
    hint: String = "Drop a pin on your entrance so students can find you on the map.",
    error: String? = null
) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val hasPin = latitude != null && longitude != null
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, fontSize = 13.sp, color = MutedInk, fontWeight = FontWeight.SemiBold)
        Box(
            Modifier
                .fillMaxWidth()
                .height(160.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(if (error != null) 1.5.dp else 1.dp, if (error != null) DangerInk else Hairline, RoundedCornerShape(16.dp))
                .clickable { picking = true }
        ) {
            if (hasPin) {
                MapPreview(latitude!!, longitude!!, Modifier.fillMaxSize())
                // Tap layer on top: the preview itself ignores touches.
                Box(Modifier.matchParentSize().clickable { picking = true })
            } else {
                Column(
                    Modifier
                        .fillMaxSize()
                        .background(Color(0xFFF4F3FB)),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    IconBadge(Icons.Rounded.AddLocationAlt, 52)
                    Spacer(Modifier.height(8.dp))
                    Text("Tap to drop a pin", fontWeight = FontWeight.SemiBold, color = Ink)
                    Text(hint, fontSize = 12.sp, color = MutedInk, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp))
                }
            }
        }
        if (hasPin) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconText(Icons.Rounded.LocationOn, coordinateLabel(latitude!!, longitude!!), MutedInk, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                SecondaryAction("Change", onClick = { picking = true })
            }
        }
        error?.let { Text(it, color = DangerInk, fontSize = 12.sp) }
    }
    if (picking) {
        LocationPickerDialog(latitude, longitude, onDismiss = { picking = false }) { lat, lng ->
            onChange(lat, lng)
            picking = false
        }
    }
}

/** Small, non-interactive map centred on a pin. */
@Composable
fun MapPreview(latitude: Double, longitude: Double, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val point = GeoPoint(latitude, longitude)
    val map = remember {
        createMapView(context).apply {
            // A preview only: touches open the picker instead of moving the map.
            setOnTouchListener { _, _ -> true }
            isClickable = false
            setMultiTouchControls(false)
        }
    }
    DisposableEffect(Unit) {
        map.onResume()
        onDispose { map.onDetach() }
    }
    AndroidView(factory = { map }, modifier = modifier, update = { m ->
        m.overlays.clear()
        m.overlays.add(Marker(m).apply {
            position = point
            icon = pinIcon(context, "", true)
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            infoWindow = null
            setOnMarkerClickListener { _, _ -> true }
        })
        m.controller.setZoom(17.0)
        m.controller.setCenter(point)
        m.invalidate()
    })
}

/**
 * Full-screen picker: the pin stays fixed in the middle while the owner drags the map under it, like setting a
 * pickup point. "Use my current location" jumps to the phone's position.
 */
@Composable
fun LocationPickerDialog(
    latitude: Double?,
    longitude: Double?,
    onDismiss: () -> Unit,
    onConfirm: (Double, Double) -> Unit
) {
    val context = LocalContext.current
    val here = rememberUserLocation()
    var wantMine by remember { mutableStateOf(false) }
    val start = if (latitude != null && longitude != null) GeoPoint(latitude, longitude) else DefaultCenter
    var center by remember { mutableStateOf(start) }
    val map = remember {
        createMapView(context).apply {
            controller.setZoom(if (latitude != null) 18.0 else 15.0)
            controller.setCenter(start)
            addMapListener(object : MapListener {
                override fun onScroll(event: ScrollEvent?): Boolean { center = GeoPoint(mapCenter.latitude, mapCenter.longitude); return false }
                override fun onZoom(event: ZoomEvent?): Boolean { center = GeoPoint(mapCenter.latitude, mapCenter.longitude); return false }
            })
        }
    }
    DisposableEffect(Unit) {
        map.onResume()
        onDispose { map.onDetach() }
    }
    LaunchedEffect(wantMine, here.location) {
        val fix = here.location
        if (wantMine && fix != null) {
            map.controller.animateTo(GeoPoint(fix.latitude, fix.longitude), 18.0, 600L)
            wantMine = false
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Color.White)) {
            AndroidView(factory = { map }, modifier = Modifier.fillMaxSize())

            // Fixed centre pin; its tip marks the chosen spot, so lift it by half its height.
            Icon(
                Icons.Rounded.LocationOn,
                contentDescription = null,
                tint = PurpleEnd,
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = (-22).dp)
                    .size(48.dp)
            )
            Box(
                Modifier
                    .align(Alignment.Center)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(PurpleEnd.copy(alpha = 0.35f))
            )

            // Top bar.
            Row(
                Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.shadow(6.dp, CircleShape).clip(CircleShape).background(Color.White)) {
                    IconButton(onClick = onDismiss) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Ink) }
                }
                Spacer(Modifier.width(10.dp))
                Column(
                    Modifier
                        .weight(1f)
                        .shadow(6.dp, RoundedCornerShape(16.dp))
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text("Set your location", fontWeight = FontWeight.Bold, color = Ink)
                    Text("Drag the map so the pin sits on your entrance.", fontSize = 12.sp, color = MutedInk)
                }
            }

            // Bottom sheet with my-location and confirm.
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(16.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    Modifier
                        .size(52.dp)
                        .shadow(8.dp, CircleShape)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable(onClickLabel = "Use my current location") {
                            wantMine = true
                            here.request()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (wantMine && here.location == null && !here.denied) CircularProgressIndicator(Modifier.size(22.dp), color = BlueMid, strokeWidth = 2.dp)
                    else Icon(Icons.Rounded.MyLocation, contentDescription = null, tint = BlueMid)
                }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .shadow(12.dp, RoundedCornerShape(24.dp))
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.White)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Rounded.EditLocationAlt, 40)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Pinned location", fontSize = 12.sp, color = MutedInk)
                            Text(coordinateLabel(center.latitude, center.longitude), fontWeight = FontWeight.SemiBold, color = Ink)
                        }
                    }
                    if (here.denied) {
                        Text("Location access is off. Drag the map to your shop instead.", fontSize = 12.sp, color = DangerInk)
                    }
                    PrimaryAction("Confirm location") { onConfirm(center.latitude, center.longitude) }
                }
            }
        }
    }
}
