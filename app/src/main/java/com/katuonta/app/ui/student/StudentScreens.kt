package com.katuonta.app.ui.student

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.draw.shadow
import com.katuonta.app.ui.components.SoftStudioBackdrop
import com.katuonta.app.ui.theme.SuccessTint
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.katuonta.app.data.BookingDates
import com.katuonta.app.data.CancellationPolicy
import com.katuonta.app.ui.components.ActionRow
import com.katuonta.app.data.MenuItem
import com.katuonta.app.data.Payment
import com.katuonta.app.data.Promotion
import com.katuonta.app.data.Reservation
import com.katuonta.app.data.ReservationStatus
import com.katuonta.app.data.Review
import com.katuonta.app.data.StudyPlace
import com.katuonta.app.data.UserAccount
import com.katuonta.app.data.BookingHours
import com.katuonta.app.data.DaySeats
import com.katuonta.app.data.daySeats
import com.katuonta.app.data.openHours
import com.katuonta.app.data.TableType
import com.katuonta.app.data.label
import com.katuonta.app.data.peso
import com.katuonta.app.data.priceFor
import com.katuonta.app.data.seatsLeftAt
import com.katuonta.app.data.tablesLeftFor
import com.katuonta.app.ui.components.AmenityChips
import com.katuonta.app.ui.components.BrandGradient
import com.katuonta.app.ui.components.EmojiBadge
import com.katuonta.app.ui.components.EmptyState
import com.katuonta.app.ui.components.HubDivider
import com.katuonta.app.ui.components.HubField
import com.katuonta.app.ui.components.HubScaffold
import com.katuonta.app.ui.components.InfoRow
import com.katuonta.app.ui.components.Pill
import com.katuonta.app.ui.components.PrimaryAction
import com.katuonta.app.ui.components.ReservationPill
import com.katuonta.app.ui.components.ScreenPadding
import com.katuonta.app.ui.components.SecondaryAction
import com.katuonta.app.ui.components.SectionCard
import com.katuonta.app.ui.components.SegmentedToggle
import com.katuonta.app.ui.components.Tone
import com.katuonta.app.ui.theme.BlueMid
import com.katuonta.app.ui.theme.BrandTint
import com.katuonta.app.ui.theme.DangerInk
import com.katuonta.app.ui.theme.DangerTint
import com.katuonta.app.ui.theme.Hairline
import com.katuonta.app.ui.theme.Ink
import com.katuonta.app.ui.theme.MutedInk
import com.katuonta.app.ui.theme.NeutralTint
import com.katuonta.app.ui.theme.SuccessInk
import com.katuonta.app.ui.theme.WarningInk
import com.katuonta.app.ui.theme.WarningTint
import java.util.Calendar

/** What the student filled in on the reservation form. */
data class BookingRequest(
    val area: String,
    val date: String,
    val startHour: Int,
    val hours: Int,
    val partySize: Int,
    val tableTypeId: String,
    val notes: String
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PlaceDetailScreen(
    user: UserAccount,
    place: StudyPlace,
    menu: List<MenuItem>,
    promos: List<Promotion>,
    reviews: List<Review>,
    reservations: List<Reservation>,
    isFavorite: Boolean,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onBook: (BookingRequest) -> Unit,
    onReview: (Int, String) -> Unit,
    onReport: (String) -> Unit
) {
    var date by rememberSaveable { mutableStateOf("") }
    var startHour by rememberSaveable { mutableIntStateOf(-1) }
    var hours by rememberSaveable { mutableIntStateOf(2) }
    var party by rememberSaveable { mutableIntStateOf(1) }
    var tableId by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var area by rememberSaveable { mutableStateOf(place.studyAreas.firstOrNull()?.name.orEmpty()) }
    var rating by rememberSaveable { mutableIntStateOf(5) }
    var comment by rememberSaveable { mutableStateOf("") }
    var showBooking by rememberSaveable { mutableStateOf(false) }
    val avg = if (reviews.isEmpty()) null else reviews.map { it.rating }.average()
    val activePromos = promos.filter { it.active }
    val context = LocalContext.current

    val chosenArea = place.studyAreas.find { it.name == area }
    val areaMax = chosenArea?.largestTable ?: 1
    // Picking a smaller area brings the party down to what its tables can hold.
    LaunchedEffect(areaMax) { if (party > areaMax) party = areaMax }
    // Availability views only count tables big enough for this party.
    val selectedArea = chosenArea?.copy(tables = chosenArea.tables.filter { it.seats >= party })
    val ready = selectedArea != null && date.isNotEmpty() && startHour >= 0

    Box(Modifier.fillMaxSize()) {
        SoftStudioBackdrop()
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            HubHeader(place, isFavorite, onBack, onToggleFavorite)

            Column(
                Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Name, location and rating, as in the mockup.
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(place.name, color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Bold, lineHeight = 30.sp)
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClickLabel = "Open in maps") { openInMaps(context, place) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("📍", fontSize = 15.sp)
                        Spacer(Modifier.width(6.dp))
                        Text(cityLine(place), color = MutedInk, fontSize = 15.sp)
                        Text("  ·  Map ›", color = BlueMid, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("★", color = WarningInk, fontSize = 16.sp)
                        Spacer(Modifier.width(6.dp))
                        if (avg != null) {
                            Text(String.format("%.1f", avg), color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text(" (${reviews.size} review${if (reviews.size == 1) "" else "s"})", color = MutedInk, fontSize = 15.sp)
                        } else {
                            Text("New · no reviews yet", color = MutedInk, fontSize = 15.sp)
                        }
                    }
                }

                if (place.reservationsAvailable && chosenArea != null) {
                    SectionCard("Availability") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            place.studyAreas.forEach { studyArea ->
                                FilterChip(
                                    selected = area == studyArea.name,
                                    onClick = { area = studyArea.name },
                                    label = { Text("${studyArea.name} · up to ${studyArea.largestTable}") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = BrandTint,
                                        selectedLabelColor = BlueMid
                                    )
                                )
                            }
                        }
                        DateField(
                            date = date,
                            isFull = { d -> selectedArea != null && reservations.openHours(place.id, selectedArea, d) == 0 },
                            onPick = { date = it }
                        )
                        if (selectedArea != null) {
                            AvailabilityStrip(
                                daySeats = { d -> reservations.daySeats(place.id, selectedArea, d) },
                                capacity = selectedArea.capacity,
                                selected = date,
                                onPick = { date = it }
                            )
                        }
                        if (selectedArea == null || date.isEmpty()) {
                            Text("Pick a date to see available times.", fontSize = 13.sp, color = MutedInk)
                        } else {
                            HourPicker(
                                seatsLeftAt = { h -> reservations.seatsLeftAt(place.id, selectedArea, date, h) },
                                start = startHour,
                                hours = if (startHour >= 0) hours else 1,
                                onPick = { h ->
                                    startHour = h
                                    hours = hours.coerceAtMost(BookingHours.maxHoursFrom(h))
                                }
                            )
                        }
                    }
                }

                Text(place.description, color = Ink, fontSize = 15.sp, lineHeight = 22.sp)
                AmenityChips(place.amenities)

                activePromos.forEach { promo ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(WarningTint)
                            .padding(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("🏷️ ${promo.title}", color = WarningInk, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            if (promo.studentDeal) Pill("Student deal", Tone.Brand)
                        }
                        Text(promo.details, color = Ink, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                }

                SectionCard("Study information") {
                    InfoRow("Wi-Fi", if (place.wifi) "Available" else "Not available")
                    InfoRow("Power", place.powerOutlets)
                    InfoRow("Air-con", if (place.airConditioning) "Yes" else "No")
                    InfoRow("Seats", place.seatingCapacity.toString())
                    InfoRow("Noise", place.noiseLevel.name.lowercase().replaceFirstChar { it.uppercase() })
                    InfoRow("Booking", if (place.reservationsAvailable) "Reservations open" else "Walk-in only")
                    InfoRow("Rules", place.studyRules)
                }

                if (place.studyAreas.isNotEmpty()) {
                    SectionCard("Study areas & prices") {
                        place.studyAreas.forEachIndexed { i, studyArea ->
                            if (i > 0) HubDivider()
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(studyArea.name, fontWeight = FontWeight.SemiBold, color = Ink)
                                    Text(studyArea.description, fontSize = 13.sp, color = MutedInk)
                                }
                                Pill("${studyArea.capacity} seats", Tone.Neutral)
                            }
                            studyArea.tables.sortedBy { it.seats }.forEach { table ->
                                Row(Modifier.padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("${table.count} × ${table.label}", fontSize = 14.sp, color = Ink, modifier = Modifier.weight(1f))
                                    Text(
                                        if (table.pricePerHour > 0) "${peso(table.pricePerHour)}/hr" else "Free",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = BlueMid
                                    )
                                }
                            }
                        }
                    }
                }

                SectionCard("Hours & contact") {
                    val h = place.openingHours
                    listOf("Mon" to h.monday, "Tue" to h.tuesday, "Wed" to h.wednesday, "Thu" to h.thursday,
                        "Fri" to h.friday, "Sat" to h.saturday, "Sun" to h.sunday).forEach { (day, open) -> InfoRow(day, open) }
                    HubDivider()
                    InfoRow("Address", place.address)
                    if (place.contactPhone.isNotBlank()) InfoRow("Phone", place.contactPhone)
                    InfoRow("Email", place.contactEmail)
                    val social = listOf(place.socials.instagram, place.socials.facebook, place.socials.tiktok, place.socials.website)
                        .filter { it.isNotBlank() }
                    if (social.isNotEmpty()) InfoRow("Social", social.joinToString("\n"))
                }

                SectionCard("Menu & prices") {
                    if (menu.isEmpty()) Text("No menu listed yet.", color = MutedInk)
                    menu.forEachIndexed { i, item ->
                        if (i > 0) HubDivider()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            EmojiBadge(item.imageEmoji, 40)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(item.name, fontWeight = FontWeight.SemiBold, color = Ink)
                                Text(item.description, fontSize = 13.sp, color = MutedInk)
                            }
                            if (item.available) {
                                Text(if (item.price == 0.0) "Free" else "₱${item.price.toInt()}", fontWeight = FontWeight.Bold, color = BlueMid)
                            } else {
                                Pill("Sold out", Tone.Neutral)
                            }
                        }
                    }
                }

                SectionCard(
                    "Ratings & reviews",
                    trailing = { avg?.let { Pill(String.format("%.1f ★ · %d", it, reviews.size), Tone.Warning) } }
                ) {
                    if (reviews.isEmpty()) Text("No reviews yet — be the first.", color = MutedInk)
                    reviews.forEach { review ->
                        Column(Modifier.padding(bottom = 6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(review.studentName, fontWeight = FontWeight.SemiBold, color = Ink, modifier = Modifier.weight(1f))
                                Text("★".repeat(review.rating), color = WarningInk, fontSize = 13.sp)
                            }
                            Text(review.comment, color = Ink, fontSize = 14.sp)
                            review.shopReply?.let {
                                Text(
                                    "Shop reply: $it",
                                    fontSize = 13.sp,
                                    color = BlueMid,
                                    modifier = Modifier
                                        .padding(top = 6.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(BrandTint)
                                        .padding(10.dp)
                                )
                            }
                        }
                    }
                    HubDivider()
                    Text("Leave a review", fontWeight = FontWeight.Bold, color = Ink)
                    StarPicker(rating) { rating = it }
                    HubField(comment, { comment = it }, "Your feedback", singleLine = false, minLines = 2)
                    PrimaryAction("Post review") { onReview(rating, comment) }
                }

                SecondaryAction(
                    "Report this place",
                    modifier = Modifier.fillMaxWidth(),
                    tone = Tone.Danger
                ) { onReport("Inappropriate listing or review") }
                // Room so the last card isn't hidden behind the Book Now bar.
                Spacer(Modifier.height(if (place.reservationsAvailable) 110.dp else 24.dp))
            }
        }

        if (place.reservationsAvailable) {
            BookNowBar(
                summary = if (ready) "${BookingDates.display(date)} · from ${BookingHours.hourLabel(startHour)}" else null,
                enabled = ready,
                onClick = { showBooking = true },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 96.dp, start = 16.dp, end = 16.dp))
    }

    if (showBooking && ready && chosenArea != null && selectedArea != null) {
        ModalBottomSheet(
            onDismissRequest = { showBooking = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color.White
        ) {
            // Free tables of each type for the whole stay.
            val freeFor: (TableType) -> Int? = { t -> reservations.tablesLeftFor(place.id, t, date, startHour, hours) }
            val usable = chosenArea.tables.sortedBy { it.seats }.filter { it.seats >= party && (freeFor(it) ?: 0) > 0 }
            // Keep the student's pick while it still fits; otherwise suggest the smallest table that does.
            val chosenTable = usable.find { it.id == tableId } ?: usable.firstOrNull()
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Book ${place.name}", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Ink)
                Text("${chosenArea.name} · ${BookingDates.display(date)}", fontSize = 14.sp, color = MutedInk)

                Text("How long", fontSize = 13.sp, color = MutedInk, fontWeight = FontWeight.SemiBold)
                CountStepper(
                    value = hours,
                    max = BookingHours.maxHoursFrom(startHour),
                    label = "$hours hour${if (hours == 1) "" else "s"}",
                    caption = "${BookingHours.hourLabel(startHour)} until ${BookingHours.hourLabel(startHour + hours)}",
                    onChange = { hours = it }
                )
                Text("How many people?", fontSize = 13.sp, color = MutedInk, fontWeight = FontWeight.SemiBold)
                CountStepper(
                    value = party,
                    max = areaMax,
                    label = "$party ${if (party == 1) "person" else "people"}",
                    caption = "${chosenArea.name}: up to $areaMax per table",
                    onChange = { party = it }
                )
                Text("Table", fontSize = 13.sp, color = MutedInk, fontWeight = FontWeight.SemiBold)
                TablePicker(
                    tables = chosenArea.tables.sortedBy { it.seats },
                    party = party,
                    hours = hours,
                    freeFor = freeFor,
                    selectedId = chosenTable?.id,
                    onPick = { tableId = it }
                )
                if (chosenTable == null) {
                    Pill("No table for $party is free for that whole stay — try fewer hours or another time", Tone.Danger)
                } else {
                    PriceSummary(chosenTable, startHour, hours)
                }
                HubField(notes, { notes = it }, "Notes for the shop (optional)")
                PrimaryAction(
                    if (chosenTable != null) "Request reservation · ${peso(chosenTable.priceFor(hours))}" else "Request reservation",
                    enabled = chosenTable != null
                ) {
                    onBook(BookingRequest(area, date, startHour, hours, party, chosenTable!!.id, notes))
                    showBooking = false
                }
            }
        }
    }
}

/** "Lagao, General Santos City" from "20 J. Catolico Ave, Lagao, General Santos City". */
private fun cityLine(place: StudyPlace): String {
    val parts = place.address.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    return if (parts.size >= 2) parts.takeLast(2).joinToString(", ") else place.address
}

/**
 * Photo header from the mockup. Places don't have real photos yet, so it shows the place's photo
 * emoji on the brand gradient, with round back and favourite buttons on top.
 */
@Composable
private fun HubHeader(place: StudyPlace, isFavorite: Boolean, onBack: () -> Unit, onToggleFavorite: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(280.dp)
            .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
            .background(BrandGradient)
    ) {
        Text(
            place.photos.firstOrNull() ?: place.logoEmoji,
            fontSize = 96.sp,
            modifier = Modifier.align(Alignment.Center)
        )
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            (listOf(place.logoEmoji) + place.photos.drop(1)).take(4).forEach {
                Text(
                    it,
                    fontSize = 22.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.22f))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RoundIconButton("←", "Back", onBack)
            Spacer(Modifier.weight(1f))
            RoundIconButton(
                if (isFavorite) "♥" else "♡",
                if (isFavorite) "Remove from favourites" else "Save to favourites",
                onToggleFavorite,
                tint = if (isFavorite) DangerInk else BlueMid
            )
        }
    }
}

@Composable
private fun RoundIconButton(symbol: String, description: String, onClick: () -> Unit, tint: Color = Ink) {
    Box(
        Modifier
            .size(44.dp)
            .shadow(6.dp, CircleShape)
            .clip(CircleShape)
            .background(Color.White)
            .clickable(onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(symbol, fontSize = 22.sp, color = tint, fontWeight = FontWeight.Bold)
    }
}

/** Fixed bottom bar with the mockup's "Book Now" button and the picked date/time. */
@Composable
private fun BookNowBar(summary: String?, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .shadow(16.dp, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .background(Color.White)
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            summary ?: "Pick a date and an available time to book.",
            fontSize = 13.sp,
            color = if (summary != null) Ink else MutedInk,
            fontWeight = if (summary != null) FontWeight.SemiBold else FontWeight.Normal
        )
        PrimaryAction("Book Now", enabled = enabled, onClick = onClick)
    }
}

/**
 * Opens the place in the phone's map app (Google Maps if installed). With coordinates it drops a labelled
 * pin on the exact spot; without them it searches the name and address. Falls back to the browser.
 */
private fun openInMaps(context: Context, place: StudyPlace) {
    val lat = place.latitude
    val lng = place.longitude
    val (mapUri, webQuery) = if (lat != null && lng != null) {
        "geo:$lat,$lng?q=$lat,$lng(${Uri.encode(place.name)})" to "$lat,$lng"
    } else {
        val query = Uri.encode("${place.name}, ${place.address}")
        "geo:0,0?q=$query" to query
    }
    val mapApp = Intent(Intent.ACTION_VIEW, Uri.parse(mapUri))
    val browser = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/search/?api=1&query=$webQuery"))
    try {
        context.startActivity(mapApp)
    } catch (_: ActivityNotFoundException) {
        try {
            context.startActivity(browser)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No map or browser app found.", Toast.LENGTH_SHORT).show()
        }
    }
}

/**
 * Time tiles like the mockup: "8AM–9AM / Available" in green, "Booked" in grey. The chosen start hour is
 * filled with the brand gradient and the rest of the stay is outlined, so the whole block is visible.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HourPicker(seatsLeftAt: (Int) -> Int, start: Int, hours: Int, onPick: (Int) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        maxItemsInEachRow = 3
    ) {
        BookingHours.starts.forEach { h ->
            val booked = seatsLeftAt(h) == 0
            val isStart = h == start
            val inStay = start >= 0 && h > start && h < start + hours
            val shape = RoundedCornerShape(14.dp)
            Column(
                Modifier
                    .weight(1f)
                    .clip(shape)
                    .then(
                        when {
                            isStart -> Modifier.background(BrandGradient)
                            booked && inStay -> Modifier.background(DangerTint).border(2.dp, DangerInk, shape)
                            booked -> Modifier.background(NeutralTint)
                            inStay -> Modifier.background(BrandTint).border(1.5.dp, BlueMid, shape)
                            else -> Modifier.background(SuccessTint).border(1.dp, SuccessInk.copy(alpha = 0.35f), shape)
                        }
                    )
                    .clickable(enabled = !booked) { onPick(h) }
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "${compactHour(h)}–${compactHour(h + 1)}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = when {
                        isStart -> Color.White
                        booked -> MutedInk
                        inStay -> BlueMid
                        else -> Ink
                    }
                )
                Text(
                    when {
                        isStart -> "Selected"
                        booked -> "Booked"
                        inStay -> "Included"
                        else -> "Available"
                    },
                    fontSize = 12.sp,
                    color = when {
                        isStart -> Color.White
                        booked -> MutedInk
                        inStay -> BlueMid
                        else -> SuccessInk
                    }
                )
            }
        }
    }
}

/** "8AM", "12PM" — the compact form used on the time tiles. */
private fun compactHour(hour: Int) = BookingHours.hourLabel(hour).replace(" ", "")

/**
 * One card per table size with its hourly rate and how many are free for the stay. Tables too small for the
 * party, or all taken during the stay, are greyed out / red and can't be picked.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TablePicker(
    tables: List<TableType>,
    party: Int,
    hours: Int?,
    freeFor: (TableType) -> Int?,
    selectedId: String?,
    onPick: (String) -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        maxItemsInEachRow = 2
    ) {
        tables.forEach { table ->
            val free = freeFor(table)
            val tooSmall = table.seats < party
            val taken = free == 0
            val enabled = !tooSmall && !taken
            val isSelected = enabled && table.id == selectedId
            val shape = RoundedCornerShape(16.dp)
            Column(
                Modifier
                    .weight(1f)
                    .clip(shape)
                    .then(
                        when {
                            isSelected -> Modifier.background(BrandGradient)
                            taken -> Modifier.background(DangerTint)
                            tooSmall -> Modifier.background(NeutralTint)
                            else -> Modifier.background(Color.White).border(1.dp, Hairline, shape)
                        }
                    )
                    .clickable(enabled = enabled) { onPick(table.id) }
                    .padding(12.dp)
            ) {
                val main = when {
                    isSelected -> Color.White
                    taken -> DangerInk
                    tooSmall -> MutedInk
                    else -> Ink
                }
                Text(table.label, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = main)
                Text(
                    if (table.pricePerHour > 0) "${peso(table.pricePerHour)} / hour" else "Free",
                    fontSize = 13.sp,
                    color = if (isSelected) Color.White else BlueMid,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    when {
                        tooSmall -> "Too small for $party"
                        taken -> "All taken then"
                        free != null -> "$free free"
                        else -> "${table.count} ${if (table.seats == 1) "desk" else "table"}${if (table.count == 1) "" else "s"}"
                    },
                    fontSize = 12.sp,
                    color = when {
                        isSelected -> Color.White
                        taken -> DangerInk
                        tooSmall -> MutedInk
                        else -> SuccessInk
                    }
                )
                if (hours != null && enabled && table.pricePerHour > 0) {
                    Text(
                        "${peso(table.priceFor(hours))} for $hours hr${if (hours == 1) "" else "s"}",
                        fontSize = 12.sp,
                        color = if (isSelected) Color.White else MutedInk
                    )
                }
            }
        }
    }
}

/** Price breakdown for the chosen table and stay: rate × hours = total. */
@Composable
private fun PriceSummary(table: TableType, start: Int, hours: Int) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(BrandTint)
            .padding(14.dp)
    ) {
        Text("${table.label} · ${BookingHours.rangeLabel(start, hours)}", fontSize = 13.sp, color = BlueMid, fontWeight = FontWeight.SemiBold)
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (table.pricePerHour > 0) "${peso(table.pricePerHour)} × $hours hr${if (hours == 1) "" else "s"}" else "No charge",
                fontSize = 14.sp,
                color = MutedInk,
                modifier = Modifier.weight(1f)
            )
            Text(peso(table.priceFor(hours)), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Ink)
        }
        Text("Pay after the shop accepts your booking.", fontSize = 12.sp, color = MutedInk)
    }
}

/** − / + control for a whole number between 1 and [max]; no typing, so the value is always valid. */
@Composable
private fun CountStepper(value: Int, max: Int, label: String, caption: String, onChange: (Int) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, Hairline, RoundedCornerShape(16.dp))
            .background(Color.White)
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StepButton("−", enabled = value > 1) { onChange(value - 1) }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ink)
            Text(caption, fontSize = 12.sp, color = MutedInk)
        }
        StepButton("+", enabled = value < max) { onChange(value + 1) }
    }
}

@Composable
private fun StepButton(symbol: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (enabled) BrandTint else NeutralTint)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(symbol, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = if (enabled) BlueMid else MutedInk.copy(alpha = 0.5f))
    }
}

/**
 * Horizontally scrolling day cards showing the most seats still bookable that day. Green = every hour is
 * wide open, amber = some hours are busy (see the hour grid), red = full all day and can't be tapped.
 */
@Composable
private fun AvailabilityStrip(
    daySeats: (String) -> DaySeats,
    capacity: Int,
    selected: String,
    onPick: (String) -> Unit
) {
    val today = remember { BookingDates.todayUtcMillis() }
    val dayMillis = 24L * 60 * 60 * 1000
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        (0 until 14).forEach { offset ->
            val millis = today + offset * dayMillis
            val day = BookingDates.format(millis)
            val seats = daySeats(day)
            val full = seats.most == 0
            val isSelected = day == selected
            val tone = when {
                full -> Tone.Danger
                seats.fewest < capacity -> Tone.Warning
                else -> Tone.Success
            }
            Column(
                Modifier
                    .width(64.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .then(
                        when {
                            isSelected -> Modifier.background(BrandGradient)
                            else -> Modifier
                                .background(if (full) DangerTint else Color.White)
                                .border(1.dp, if (full) DangerTint else Hairline, RoundedCornerShape(16.dp))
                        }
                    )
                    .clickable(enabled = !full) { onPick(day) }
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val ink = if (isSelected) Color.White else if (full) DangerInk else Ink
                Text(BookingDates.weekday(day), fontSize = 12.sp, color = if (isSelected) Color.White else MutedInk)
                Text(BookingDates.dayOfMonth(day), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = ink)
                Text(
                    if (full) "Full" else "${seats.most} seat${if (seats.most == 1) "" else "s"}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isSelected) Color.White else tone.ink
                )
            }
        }
    }
}

/** Read-only field that opens a calendar; past and fully booked days cannot be selected. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateField(date: String, isFull: (String) -> Boolean, onPick: (String) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { open = true }) {
        OutlinedTextField(
            value = if (date.isEmpty()) "" else BookingDates.display(date),
            onValueChange = {},
            label = { Text("Date") },
            placeholder = { Text("Tap to pick a date") },
            trailingIcon = { Text("📅", fontSize = 18.sp) },
            enabled = false,
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                disabledTextColor = Ink,
                disabledBorderColor = Hairline,
                disabledLabelColor = MutedInk,
                disabledPlaceholderColor = MutedInk,
                disabledContainerColor = Color.White
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
    if (open) {
        val today = remember { BookingDates.todayUtcMillis() }
        val state = rememberDatePickerState(
            initialSelectedDateMillis = BookingDates.parse(date),
            yearRange = Calendar.getInstance().get(Calendar.YEAR)..Calendar.getInstance().get(Calendar.YEAR) + 1,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) =
                    utcTimeMillis >= today && !isFull(BookingDates.format(utcTimeMillis))
            }
        )
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(
                    enabled = state.selectedDateMillis != null,
                    onClick = {
                        state.selectedDateMillis?.let { onPick(BookingDates.format(it)) }
                        open = false
                    }
                ) { Text("Select", color = BlueMid, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text("Cancel", color = MutedInk) } }
        ) {
            DatePicker(state = state, showModeToggle = false)
        }
    }
}

@Composable
private fun StarPicker(rating: Int, onPick: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        (1..5).forEach { star ->
            Text(
                if (star <= rating) "★" else "☆",
                fontSize = 30.sp,
                color = if (star <= rating) WarningInk else MutedInk.copy(alpha = 0.5f),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onPick(star) }
                    .padding(2.dp)
            )
        }
    }
}

@Composable
fun StudentReservationsScreen(
    reservations: List<Reservation>,
    places: List<StudyPlace>,
    payments: List<Payment>,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onOpenPayment: (reservationId: String) -> Unit,
    onCancel: (reservationId: String) -> Unit,
    onRemove: (reservationIds: List<String>) -> Unit
) {
    // Upcoming/active bookings first, finished ones (cancelled, rejected, completed) after.
    val ordered = reservations.sortedWith(compareBy({ it.isFinished }, { it.date }, { it.startHour }))
    val finished = reservations.filter { it.isFinished }
    HubScaffold(title = "My reservations", snackbarHostState = snackbar, onBack = onBack) { padding ->
        LazyColumn(
            Modifier.padding(padding),
            contentPadding = ScreenPadding,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (reservations.isEmpty()) {
                item { EmptyState("🗓️", "No reservations yet", "Book a study space from any place page.") }
            }
            if (finished.isNotEmpty()) {
                item(key = "clear") {
                    ConfirmAction(
                        label = "Clear ${finished.size} past booking${if (finished.size == 1) "" else "s"}",
                        question = "Remove all cancelled, rejected and completed bookings from your list?",
                        detail = "Active bookings stay. Receipts for removed bookings will no longer show here.",
                        confirmLabel = "Clear them"
                    ) { onRemove(finished.map { it.id }) }
                }
            }
            items(ordered, key = { it.id }) { rsv ->
                val place = places.find { it.id == rsv.studyPlaceId }
                val payment = payments.find { it.reservationId == rsv.id }
                val msUntilStart = (BookingDates.startMillis(rsv.date, rsv.startHour) ?: 0L) - System.currentTimeMillis()
                val cancellable = (rsv.status == ReservationStatus.PENDING || rsv.status == ReservationStatus.ACCEPTED) && msUntilStart > 0
                SectionCard(place?.name ?: rsv.studyPlaceId, trailing = { ReservationPill(rsv.status) }) {
                    InfoRow("Area", rsv.areaName)
                    InfoRow("When", "${BookingDates.display(rsv.date)}\n${rsv.timeSlot}")
                    InfoRow("Party", "${rsv.partySize}")
                    if (rsv.tableSeats > 0) InfoRow("Table", "${rsv.tableSeats}-seat ${if (rsv.tableSeats == 1) "desk" else "table"}")
                    InfoRow("Price", peso(rsv.totalPrice))
                    if (rsv.notes.isNotBlank()) InfoRow("Notes", rsv.notes)
                    when {
                        payment != null -> Receipt(payment)
                        rsv.status == ReservationStatus.ACCEPTED && rsv.totalPrice <= 0.0 ->
                            Text("Free booking — no payment needed.", fontSize = 13.sp, color = MutedInk)
                        rsv.status == ReservationStatus.ACCEPTED ->
                            PrimaryAction("Pay ${peso(rsv.totalPrice)}") { onOpenPayment(rsv.id) }
                        rsv.status == ReservationStatus.PENDING ->
                            Text("Waiting for the shop to accept. You can pay once it's accepted.", fontSize = 13.sp, color = MutedInk)
                    }
                    if (cancellable) {
                        CancelBooking(paid = payment?.takeIf { it.status == "SUCCESS" }?.amount, msUntilStart = msUntilStart) { onCancel(rsv.id) }
                    }
                    if (rsv.isFinished) {
                        ConfirmAction(
                            label = "Remove from my list",
                            question = "Remove this booking?",
                            detail = "It disappears from My reservations. The shop keeps its own record.",
                            confirmLabel = "Remove"
                        ) { onRemove(listOf(rsv.id)) }
                    }
                }
            }
        }
    }
}

/** Neutral button that expands into an inline "are you sure?" box before doing something irreversible. */
@Composable
private fun ConfirmAction(label: String, question: String, detail: String, confirmLabel: String, onConfirm: () -> Unit) {
    var confirming by rememberSaveable { mutableStateOf(false) }
    if (!confirming) {
        SecondaryAction(label, modifier = Modifier.fillMaxWidth(), tone = Tone.Neutral) { confirming = true }
        return
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(NeutralTint)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(question, fontWeight = FontWeight.Bold, color = Ink)
        Text(detail, fontSize = 13.sp, color = MutedInk)
        ActionRow {
            SecondaryAction(confirmLabel, tone = Tone.Danger) {
                confirming = false
                onConfirm()
            }
            SecondaryAction("Keep", tone = Tone.Brand) { confirming = false }
        }
    }
}

/** "Cancel booking" that expands into a confirmation stating exactly how much comes back. */
@Composable
private fun CancelBooking(paid: Double?, msUntilStart: Long, onConfirm: () -> Unit) {
    var confirming by rememberSaveable { mutableStateOf(false) }
    if (!confirming) {
        SecondaryAction("Cancel booking", modifier = Modifier.fillMaxWidth(), tone = Tone.Danger) { confirming = true }
        return
    }
    val refund = paid?.let { CancellationPolicy.studentRefund(it, msUntilStart) }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(DangerTint)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Cancel this booking?", fontWeight = FontWeight.Bold, color = DangerInk)
        Text(
            when {
                refund == null -> "You haven't paid, so there's nothing to refund. Your table will be released."
                refund >= paid -> "You'll get your full ${peso(refund)} back to the same payment method."
                else -> "It's less than ${CancellationPolicy.FULL_REFUND_HOURS} hours before your start, so you'll get " +
                    "${peso(refund)} back (${(CancellationPolicy.LATE_REFUND_SHARE * 100).toInt()}% of ${peso(paid)})."
            },
            fontSize = 14.sp,
            color = Ink
        )
        ActionRow {
            SecondaryAction("Yes, cancel", tone = Tone.Danger) {
                confirming = false
                onConfirm()
            }
            SecondaryAction("Keep booking", tone = Tone.Neutral) { confirming = false }
        }
    }
}

@Composable
private fun Receipt(payment: Payment) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(BrandTint)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("E-receipt", fontWeight = FontWeight.Bold, color = BlueMid, modifier = Modifier.weight(1f))
            when (payment.status) {
                "REFUNDED" -> Pill("Refunded", Tone.Neutral)
                "PARTIALLY_REFUNDED" -> Pill("Partly refunded", Tone.Warning)
                else -> Pill("Paid", Tone.Success)
            }
        }
        Text(peso(payment.amount), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Ink)
        Text("via ${payment.paymentMethod}", fontSize = 13.sp, color = MutedInk)
        Text("Ref ${payment.transactionRef} · ${payment.paidAt}", fontSize = 12.sp, color = MutedInk)
        if (payment.refundAmount > 0) {
            Text(
                "Refunded ${peso(payment.refundAmount)} on ${payment.refundedAt}",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = SuccessInk,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}
