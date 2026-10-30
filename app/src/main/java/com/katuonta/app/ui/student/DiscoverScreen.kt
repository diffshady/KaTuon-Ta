package com.katuonta.app.ui.student

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.EventSeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.text.style.TextOverflow
import com.katuonta.app.ui.theme.BrandTint
import com.katuonta.app.ui.theme.NeutralTint
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.vector.ImageVector
import com.katuonta.app.ui.components.IconText
import com.katuonta.app.ui.components.icon
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.katuonta.app.data.BookingDates
import com.katuonta.app.data.BookingHours
import com.katuonta.app.data.NoiseLevel
import com.katuonta.app.data.seatsBookedAt
import com.katuonta.app.data.PlaceStatus
import com.katuonta.app.data.ReservationStatus
import com.katuonta.app.data.StudyHubState
import com.katuonta.app.data.StudyPlace
import com.katuonta.app.data.UserAccount
import com.katuonta.app.data.UserRole
import com.katuonta.app.data.openStatus
import com.katuonta.app.ui.components.LocalPhoto
import com.katuonta.app.ui.components.SegmentedToggle
import com.katuonta.app.ui.components.UserLocation
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import com.katuonta.app.ui.theme.BlueMid
import com.katuonta.app.ui.components.distanceLabel
import com.katuonta.app.ui.components.rememberUserLocation
import com.katuonta.app.ui.components.SoftStudioBackdrop
import com.katuonta.app.ui.theme.BlueStart
import com.katuonta.app.ui.theme.DangerInk
import com.katuonta.app.ui.theme.Ink
import com.katuonta.app.ui.theme.MutedInk
import com.katuonta.app.ui.theme.PurpleEnd

/** Category chip that shows only the student's favourite places. */
private const val SAVED = "Saved"

/** Discover views; the map is the default. */
private const val MAP = "Map"
private const val LIST = "List"
private const val SWIPE = "Swipe"

@Composable
fun DiscoverScreen(
    user: UserAccount?,
    hub: StudyHubState,
    favoriteIds: Set<String>,
    snackbar: SnackbarHostState,
    onOpenPlace: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onMyReservations: () -> Unit,
    onNotifications: () -> Unit,
    onAccount: () -> Unit,
    onLogout: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("All") }

    val places = hub.places.filter { it.status == PlaceStatus.APPROVED }.filter { place ->
        val q = query.trim()
        val matchesQuery = q.isBlank() ||
            place.name.contains(q, true) ||
            place.type.contains(q, true) ||
            place.neighborhood.contains(q, true) ||
            place.address.contains(q, true) ||
            place.amenities.any { it.contains(q, true) }
        val matchesCategory = when (category) {
            "Cafés" -> place.type.contains("coffee", true) || place.type.contains("cafe", true)
            "Libraries" -> place.type.contains("library", true)
            "Coworking" -> listOf("cowork", "work space", "study hub").any { place.type.contains(it, true) }
            "Quiet" -> place.noiseLevel == NoiseLevel.QUIET
            SAVED -> place.id in favoriteIds
            else -> true
        }
        matchesQuery && matchesCategory
    }

    val here = rememberUserLocation()
    var nearestFirst by rememberSaveable { mutableStateOf(false) }
    var radiusKm by rememberSaveable { mutableStateOf<Int?>(null) }
    val distances = places.associate { it.id to here.kmTo(it) }
    val radius = radiusKm.takeIf { here.location != null }
    val shown = places
        .filter { place -> radius == null || distances[place.id]?.let { it <= radius } == true }
        .let { list -> if (nearestFirst) list.sortedBy { distances[it.id] ?: Double.MAX_VALUE } else list }
    // Distance filters need a fix; ask for one (and permission) the first time they're used.
    val needLocation = { if (here.location == null) here.request() }
    var view by rememberSaveable { mutableStateOf(MAP) }
    val ratings = shown.associate { place ->
        place.id to hub.reviews.filter { it.studyPlaceId == place.id }.map { it.rating }.takeIf { it.isNotEmpty() }?.average()
    }

    Box(Modifier.fillMaxSize()) {
        SoftStudioBackdrop()
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            DiscoverHeader(user, user?.let { u -> hub.notifications.count { it.isFor(u) && u.id !in it.readBy } } ?: 0, onAccount, onLogout, onMyReservations, onNotifications)
            SearchField(query) { query = it }
            Box(Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
                SegmentedToggle(
                    listOf(MAP, LIST, SWIPE),
                    view,
                    icons = mapOf(MAP to Icons.Rounded.Map, LIST to Icons.AutoMirrored.Rounded.ViewList, SWIPE to Icons.Rounded.Style)
                ) { view = it }
            }
            FilterRow(
                category = category,
                onCategory = { category = it },
                nearestFirst = nearestFirst,
                radiusKm = radiusKm,
                onNearest = { nearestFirst = !nearestFirst; needLocation() },
                onRadius = { km -> radiusKm = km.takeIf { it != radiusKm }; needLocation() }
            )
            val wantsDistance = nearestFirst || radiusKm != null
            // Only show this line when it says something the view itself doesn't: problems, distance results, or the
            // count in List (Map and Swipe show their own counts).
            val status = when {
                wantsDistance && here.denied -> "Allow location access to filter by distance."
                wantsDistance && here.location == null -> "Finding your location…"
                category == SAVED && places.isEmpty() -> "No saved places yet. Swipe right or tap the heart to save one."
                radius != null && shown.isEmpty() -> "No places within $radius km. Try a wider distance."
                radius != null -> "${shown.size} places within $radius km"
                view == LIST -> "${shown.size} places ready to study"
                else -> null
            }
            if (status != null) {
                Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(status, color = MutedInk, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f).padding(vertical = 6.dp))
                    if (wantsDistance && here.denied) {
                        TextButton(onClick = here::request) { Text("Allow location", fontWeight = FontWeight.SemiBold) }
                    }
                }
            } else {
                Spacer(Modifier.height(6.dp))
            }
            when (view) {
                MAP -> MapPane(
                    places = shown,
                    hub = hub,
                    ratings = ratings,
                    distances = distances,
                    favoriteIds = favoriteIds,
                    here = here,
                    onOpenPlace = onOpenPlace,
                    modifier = Modifier.weight(1f)
                )
                SWIPE -> SwipeDeck(
                    places = shown,
                    ratings = ratings,
                    distances = distances,
                    favoriteIds = favoriteIds,
                    onSave = onToggleFavorite,
                    onOpen = onOpenPlace,
                    modifier = Modifier.weight(1f)
                )
                else -> LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(shown, key = { it.id }) { place ->
                        PlaceCard(place, hub, ratings[place.id], place.id in favoriteIds, distances[place.id], onOpenPlace)
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }
}

/** Round white icon button with a label underneath, for the Discover header. */
@Composable
private fun HeaderIcon(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    Column(
        Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClickLabel = label, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(40.dp)
                .shadow(4.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White),
            contentAlignment = Alignment.Center
        ) { Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp)) }
        Text(label, fontSize = 11.sp, color = MutedInk, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun DiscoverHeader(
    user: UserAccount?,
    unread: Int,
    onAccount: () -> Unit,
    onLogout: () -> Unit,
    onMyReservations: () -> Unit,
    onNotifications: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 12.dp, top = 10.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text("Discover", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Ink, letterSpacing = (-0.5).sp)
            Text(
                if (user?.role == UserRole.STUDENT) "Hi, ${user.name}" else "Study spots near you",
                color = MutedInk,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (user?.role == UserRole.STUDENT) {
            HeaderIcon(Icons.Rounded.EventNote, "My bookings", BlueMid, onMyReservations)
            HeaderIcon(Icons.Rounded.Notifications, if (unread > 0) "Alerts ($unread)" else "Alerts", if (unread > 0) BlueMid else MutedInk, onNotifications)
            HeaderIcon(Icons.AutoMirrored.Rounded.Logout, "Log out", MutedInk, onLogout)
        } else {
            TextButton(onClick = onAccount) { Text("Sign in", fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
        }
    }
}

@Composable
private fun SearchField(value: String, onChange: (String) -> Unit) {
    androidx.compose.material3.OutlinedTextField(
        value = value,
        onValueChange = onChange,
        placeholder = { Text("Search cafés, libraries, Wi-Fi…", color = MutedInk.copy(alpha = 0.7f)) },
        singleLine = true,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
            focusedBorderColor = BlueStart,
            unfocusedBorderColor = MutedInk.copy(alpha = 0.3f)
        )
    )
}

/**
 * One scrolling row of filters: categories, then "Nearest first" and a single-choice distance limit
 * (tapping the active limit clears it). Shared by the map, list and swipe views.
 */
@Composable
private fun FilterRow(
    category: String,
    onCategory: (String) -> Unit,
    nearestFirst: Boolean,
    radiusKm: Int?,
    onNearest: () -> Unit,
    onRadius: (Int) -> Unit
) {
    Row(
        Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf("All", SAVED, "Cafés", "Libraries", "Coworking", "Quiet").forEach { label ->
            FilterPill(label, category == label, icon = if (label == SAVED) Icons.Rounded.Favorite else null) { onCategory(label) }
        }
        Box(Modifier.width(1.dp).height(28.dp).background(MutedInk.copy(alpha = 0.25f)))
        FilterPill("Nearest first", nearestFirst, icon = Icons.Rounded.NearMe, onClick = onNearest)
        listOf(1, 3, 5, 10).forEach { km -> FilterPill("Within $km km", radiusKm == km) { onRadius(km) } }
    }
}

/** Map view: pins for the filtered places, a "my location" button, and a preview card for the tapped pin. */
@Composable
private fun MapPane(
    places: List<StudyPlace>,
    hub: StudyHubState,
    ratings: Map<String, Double?>,
    distances: Map<String, Double?>,
    favoriteIds: Set<String>,
    here: UserLocation,
    onOpenPlace: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var recenter by remember { mutableIntStateOf(0) }
    val selected = places.find { it.id == selectedId }

    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
    ) {
        PlacesMap(
            places = places,
            userLocation = here.location,
            selectedId = selected?.id,
            recenterRequest = recenter,
            onSelect = { selectedId = it },
            modifier = Modifier.fillMaxSize()
        )
        Text(
            "© OpenStreetMap contributors",
            fontSize = 10.sp,
            color = MutedInk,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
                .background(Color.White.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        )
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                Modifier
                    .size(50.dp)
                    .shadow(8.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable(onClickLabel = "Show my location") {
                        if (here.location == null) here.request()
                        recenter++
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.MyLocation, contentDescription = null, tint = BlueMid)
            }
            if (selected != null) {
                PlaceCard(selected, hub, ratings[selected.id], selected.id in favoriteIds, distances[selected.id], onOpenPlace)
            } else if (places.isNotEmpty()) {
                val unpinned = places.count { it.latitude == null || it.longitude == null }
                Text(
                    when {
                        unpinned == places.size -> "No map locations yet · see List"
                        unpinned > 0 -> "Tap a pin · $unpinned more in List"
                        else -> "Tap a pin to preview"
                    },
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    color = Ink,
                    fontSize = 12.sp,
                    maxLines = 1,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .shadow(6.dp, CircleShape)
                        .clip(CircleShape)
                        .background(Color.White)
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                )
            }
        }
    }
}

@Composable
private fun FilterPill(label: String, active: Boolean, icon: ImageVector? = null, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(22.dp))
            .then(
                if (active) {
                    Modifier.background(Brush.horizontalGradient(listOf(BlueStart, PurpleEnd)))
                } else {
                    Modifier
                        .background(Color.White.copy(alpha = 0.8f))
                        .shadow(2.dp, RoundedCornerShape(22.dp), ambientColor = Color(0x10000000), spotColor = Color(0x10000000))
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = if (active) Color.White else if (icon == Icons.Rounded.Favorite) DangerInk else BlueMid, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(
                label,
                color = if (active) Color.White else Ink,
                fontSize = 14.sp,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                letterSpacing = 0.1.sp
            )
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun PlaceCard(place: StudyPlace, hub: StudyHubState, rating: Double?, isFavorite: Boolean, distanceKm: Double?, onOpen: (String) -> Unit) {
    // Seats held today during the busiest hour; other dates don't affect today's availability.
    val today = BookingDates.format(BookingDates.todayUtcMillis())
    val occupied = BookingHours.starts.maxOf { hour ->
        place.studyAreas.sumOf { hub.reservations.seatsBookedAt(place.id, it, today, hour) }
    }
    val available = (place.seatingCapacity - occupied).coerceAtLeast(0)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(12.dp, RoundedCornerShape(24.dp), ambientColor = Color(0x14000000), spotColor = Color(0x1A000000))
            .clip(RoundedCornerShape(24.dp))
            .background(Color.White)
            .clickable { onOpen(place.id) }
            .padding(16.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.linearGradient(listOf(BlueStart.copy(alpha = 0.18f), PurpleEnd.copy(alpha = 0.18f)))),
            contentAlignment = Alignment.Center
        ) {
            val photo = place.logoPhoto ?: place.coverPhoto
            if (photo != null) LocalPhoto(photo, null, Modifier.fillMaxSize()) else Icon(place.icon, contentDescription = null, tint = BlueMid, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    place.name,
                    fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Ink, lineHeight = 22.sp,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (isFavorite) Icon(Icons.Rounded.Favorite, contentDescription = "Saved", tint = DangerInk, modifier = Modifier.padding(start = 8.dp).size(20.dp))
            }
            Text(
                "${place.type} · ${place.neighborhood}",
                color = MutedInk, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
            Spacer(Modifier.height(10.dp))
            // Facts as small chips that wrap as whole chips on narrow screens, never mid-word.
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (rating != null) Fact(Icons.Rounded.Star, String.format("%.1f", rating), Color(0xFFB36B00), Color(0xFFFFF4D6), iconTint = Color(0xFFF2A516))
                else Fact(null, "New", Color(0xFFB36B00), Color(0xFFFFF4D6))
                val (openNow, openText) = place.openStatus()
                Fact(Icons.Rounded.Schedule, openText.replace("Open now · ", "Open · ").replace("Closed · ", ""), if (openNow) Color(0xFF1E8E5A) else MutedInk, if (openNow) Color(0xFFE3F6EC) else NeutralTint)
                distanceKm?.let { Fact(Icons.Rounded.Place, distanceLabel(it), BlueMid, BrandTint) }
                if (place.reservationsAvailable) Fact(Icons.Rounded.EventSeat, "$available seats free", MutedInk, NeutralTint)
                if (place.wifi) Fact(Icons.Rounded.Wifi, "Wi-Fi", MutedInk, NeutralTint)
            }
        }
    }
}

/** One compact fact on a place card: optional icon and a short, single-line label. */
@Composable
private fun Fact(icon: ImageVector?, text: String, color: Color, background: Color, iconTint: Color = color) {
    Row(
        Modifier
            .clip(CircleShape)
            .background(background)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(text, color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
    }
}
