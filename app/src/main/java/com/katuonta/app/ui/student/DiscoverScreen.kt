package com.katuonta.app.ui.student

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
import com.katuonta.app.ui.components.SoftStudioBackdrop
import com.katuonta.app.ui.theme.BlueStart
import com.katuonta.app.ui.theme.Ink
import com.katuonta.app.ui.theme.MutedInk
import com.katuonta.app.ui.theme.PurpleEnd

@Composable
fun DiscoverScreen(
    user: UserAccount?,
    hub: StudyHubState,
    snackbar: SnackbarHostState,
    onOpenPlace: (String) -> Unit,
    onMyReservations: () -> Unit,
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
            "Coworking" -> place.type.contains("cowork", true)
            "Quiet" -> place.noiseLevel == NoiseLevel.QUIET
            else -> true
        }
        matchesQuery && matchesCategory
    }

    Box(Modifier.fillMaxSize()) {
        SoftStudioBackdrop()
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            DiscoverHeader(user, onAccount, onLogout, onMyReservations)
            SearchField(query) { query = it }
            CategoryRow(category) { category = it }
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Text(
                        "${places.size} places ready to study",
                        color = MutedInk,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }
                items(places, key = { it.id }) { place ->
                    val reviews = hub.reviews.filter { it.studyPlaceId == place.id }
                    val avg = if (reviews.isEmpty()) null else reviews.map { it.rating }.average()
                    PlaceCard(place, hub, avg, onOpenPlace)
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }
}

@Composable
private fun DiscoverHeader(
    user: UserAccount?,
    onAccount: () -> Unit,
    onLogout: () -> Unit,
    onMyReservations: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text("Discover", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = Ink, letterSpacing = (-0.5).sp)
            Spacer(Modifier.height(4.dp))
            Text(
                if (user?.role == UserRole.STUDENT) "Hi, ${user.name}" else "Study spots near you",
                color = MutedInk,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
        }
        if (user?.role == UserRole.STUDENT) {
            TextButton(onClick = onMyReservations) { Text("Bookings", fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
            TextButton(onClick = onLogout) { Text("Log out", color = MutedInk, fontSize = 14.sp) }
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

@Composable
private fun CategoryRow(selected: String, onSelect: (String) -> Unit) {
    val options = listOf("All", "Cafés", "Libraries", "Coworking", "Quiet")
    Row(
        Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        options.forEach { label ->
            val active = selected == label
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
                    .clickable { onSelect(label) }
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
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
}

@Composable
private fun PlaceCard(place: StudyPlace, hub: StudyHubState, rating: Double?, onOpen: (String) -> Unit) {
    // Seats held today during the busiest hour; other dates don't affect today's availability.
    val today = BookingDates.format(BookingDates.todayUtcMillis())
    val occupied = BookingHours.starts.maxOf { hour ->
        place.studyAreas.sumOf { hub.reservations.seatsBookedAt(place.id, it, today, hour) }
    }
    val available = (place.seatingCapacity - occupied).coerceAtLeast(0)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(12.dp, RoundedCornerShape(26.dp), ambientColor = Color(0x14000000), spotColor = Color(0x1A000000))
            .clip(RoundedCornerShape(26.dp))
            .background(Color.White)
            .clickable { onOpen(place.id) }
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Brush.linearGradient(listOf(BlueStart.copy(alpha = 0.22f), PurpleEnd.copy(alpha = 0.22f)))),
            contentAlignment = Alignment.Center
        ) {
            Text(place.logoEmoji, fontSize = 30.sp)
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(place.name, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Ink, letterSpacing = (-0.2).sp)
            Spacer(Modifier.height(4.dp))
            Text("${place.type} · ${place.neighborhood}", color = MutedInk, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier
                        .clip(CircleShape)
                        .background(Color(0xFFFFF4D6))
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Text(rating?.let { String.format("%.1f ★", it) } ?: "New", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFB36B00))
                }
                Text("$available/${place.seatingCapacity} open today", fontSize = 12.sp, color = MutedInk, fontWeight = FontWeight.Medium)
                if (place.wifi) Text("Wi-Fi", fontSize = 12.sp, color = BlueStart, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
