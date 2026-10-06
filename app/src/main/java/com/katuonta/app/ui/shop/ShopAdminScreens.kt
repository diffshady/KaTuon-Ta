package com.katuonta.app.ui.shop

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.katuonta.app.data.MenuItem
import com.katuonta.app.data.NoiseLevel
import com.katuonta.app.data.OpeningHours
import com.katuonta.app.data.PlaceStatus
import com.katuonta.app.data.Promotion
import com.katuonta.app.data.Reservation
import com.katuonta.app.data.ReservationStatus
import com.katuonta.app.data.Review
import com.katuonta.app.data.SocialLinks
import com.katuonta.app.data.StudyArea
import com.katuonta.app.data.StudyHubRepository
import com.katuonta.app.data.StudyPlace
import com.katuonta.app.data.TableType
import com.katuonta.app.data.UserAccount
import com.katuonta.app.data.peso
import com.katuonta.app.ui.components.ActionRow
import com.katuonta.app.ui.components.EmptyState
import com.katuonta.app.ui.components.HubDivider
import com.katuonta.app.ui.components.HubField
import com.katuonta.app.ui.components.HubScaffold
import com.katuonta.app.ui.components.InfoRow
import com.katuonta.app.ui.components.NavTile
import com.katuonta.app.ui.components.PageHeader
import com.katuonta.app.ui.components.Pill
import com.katuonta.app.ui.components.PlaceHeader
import com.katuonta.app.ui.components.PrimaryAction
import com.katuonta.app.ui.components.ReservationPill
import com.katuonta.app.ui.components.RoleCaption
import com.katuonta.app.ui.components.ScreenPadding
import com.katuonta.app.ui.components.SecondaryAction
import com.katuonta.app.ui.components.SectionCard
import com.katuonta.app.ui.components.SegmentedToggle
import com.katuonta.app.ui.components.StatTile
import com.katuonta.app.ui.components.StatusPill
import com.katuonta.app.ui.components.ToggleRow
import com.katuonta.app.ui.components.Tone
import com.katuonta.app.ui.theme.DangerInk
import com.katuonta.app.ui.theme.Ink
import com.katuonta.app.ui.theme.MutedInk
import com.katuonta.app.ui.theme.WarningInk

/** Standard scrolling body for shop screens. */
@Composable
private fun ShopColumn(padding: androidx.compose.foundation.layout.PaddingValues, content: @Composable () -> Unit) {
    Column(
        Modifier
            .padding(padding)
            .verticalScroll(rememberScrollState())
            .padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) { content() }
}

@Composable
fun ShopDashboardScreen(
    user: UserAccount,
    place: StudyPlace?,
    pendingReservations: Int,
    reviewCount: Int,
    snackbar: SnackbarHostState,
    onLogout: () -> Unit,
    onProfile: () -> Unit,
    onStudyInfo: () -> Unit,
    onMenu: () -> Unit,
    onPromos: () -> Unit,
    onReservations: () -> Unit,
    onReviews: () -> Unit,
    onChangePassword: () -> Unit
) {
    HubScaffold(title = "Shop Admin", snackbarHostState = snackbar, onLogout = onLogout) { padding ->
        ShopColumn(padding) {
            PageHeader("Hi, ${user.name}", "Manage what students see for your study place.")
            RoleCaption(user.role, place?.name)
            if (place == null) {
                EmptyState("🔗", "No study place linked", "Ask a Super Admin to link your account to a place.")
            } else {
                SectionCard("", trailing = null) {
                    PlaceHeader(place)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusPill(place.status)
                    }
                    if (place.status != PlaceStatus.APPROVED) {
                        Text(
                            "Students can't see this listing until a Super Admin approves it.",
                            fontSize = 13.sp,
                            color = WarningInk
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile("$pendingReservations", "Pending bookings", Modifier.weight(1f), if (pendingReservations > 0) Tone.Warning else Tone.Brand)
                    StatTile("$reviewCount", "Reviews", Modifier.weight(1f))
                }
                Text("Manage", fontWeight = FontWeight.Bold, color = Ink, fontSize = 17.sp, modifier = Modifier.padding(top = 4.dp))
                NavTile("🏪", "Place profile", "Name, logo, photos, hours, contact", onClick = onProfile)
                NavTile("📶", "Study information", "Areas, Wi-Fi, outlets, seats, noise, rules", onClick = onStudyInfo)
                NavTile("☕", "Menu & prices", "Food, drinks, availability", onClick = onMenu)
                NavTile("🏷️", "Promotions", "Discounts and student deals", onClick = onPromos)
                NavTile(
                    "🗓️", "Reservations", "Accept, reject or complete bookings",
                    badge = pendingReservations.takeIf { it > 0 }?.toString(),
                    onClick = onReservations
                )
                NavTile("⭐", "Reviews & feedback", "Reply to students", onClick = onReviews)
            }
            Text("Account", fontWeight = FontWeight.Bold, color = Ink, fontSize = 17.sp, modifier = Modifier.padding(top = 4.dp))
            NavTile("🔒", "Change password", "Update your sign-in password", onClick = onChangePassword)
        }
    }
}

@Composable
fun ShopProfileScreen(
    place: StudyPlace,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onSave: (StudyPlace) -> Unit
) {
    var name by rememberSaveable(place.id, place.name) { mutableStateOf(place.name) }
    var logo by rememberSaveable(place.id, place.logoEmoji) { mutableStateOf(place.logoEmoji) }
    var photos by rememberSaveable(place.id) { mutableStateOf(place.photos.joinToString(" ")) }
    var description by rememberSaveable(place.id, place.description) { mutableStateOf(place.description) }
    var address by rememberSaveable(place.id, place.address) { mutableStateOf(place.address) }
    var phone by rememberSaveable(place.id, place.contactPhone) { mutableStateOf(place.contactPhone) }
    var email by rememberSaveable(place.id, place.contactEmail) { mutableStateOf(place.contactEmail) }
    var neighborhood by rememberSaveable(place.id, place.neighborhood) { mutableStateOf(place.neighborhood) }
    var type by rememberSaveable(place.id, place.type) { mutableStateOf(place.type) }
    var mon by rememberSaveable { mutableStateOf(place.openingHours.monday) }
    var tue by rememberSaveable { mutableStateOf(place.openingHours.tuesday) }
    var wed by rememberSaveable { mutableStateOf(place.openingHours.wednesday) }
    var thu by rememberSaveable { mutableStateOf(place.openingHours.thursday) }
    var fri by rememberSaveable { mutableStateOf(place.openingHours.friday) }
    var sat by rememberSaveable { mutableStateOf(place.openingHours.saturday) }
    var sun by rememberSaveable { mutableStateOf(place.openingHours.sunday) }
    var fb by rememberSaveable { mutableStateOf(place.socials.facebook) }
    var ig by rememberSaveable { mutableStateOf(place.socials.instagram) }
    var tiktok by rememberSaveable { mutableStateOf(place.socials.tiktok) }
    var web by rememberSaveable { mutableStateOf(place.socials.website) }
    var lat by rememberSaveable { mutableStateOf(place.latitude?.toString().orEmpty()) }
    var lng by rememberSaveable { mutableStateOf(place.longitude?.toString().orEmpty()) }
    val coordinate = { s: String -> s.filter { it.isDigit() || it == '.' || it == '-' }.take(12) }
    var amenities by rememberSaveable { mutableStateOf(place.amenities.joinToString(", ")) }

    HubScaffold(title = "Place profile", snackbarHostState = snackbar, onBack = onBack) { padding ->
        ShopColumn(padding) {
            SectionCard("Basics") {
                HubField(name, { name = it }, "Study place name")
                HubField(type, { type = it }, "Type")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HubField(logo, { logo = it }, "Logo (emoji)", modifier = Modifier.weight(1f))
                    HubField(photos, { photos = it }, "Photos (emoji)", modifier = Modifier.weight(2f))
                }
                HubField(description, { description = it }, "Description", singleLine = false, minLines = 3)
                HubField(amenities, { amenities = it }, "Facilities (comma-separated)")
            }
            SectionCard("Location & contact") {
                HubField(address, { address = it }, "Address")
                HubField(neighborhood, { neighborhood = it }, "Neighborhood / area")
                HubField(phone, { phone = it }, "Contact phone", keyboardType = KeyboardType.Phone)
                HubField(email, { email = it }, "Contact email", keyboardType = KeyboardType.Email)
                Text(
                    "Map pin (optional): in Google Maps, long-press your shop and copy the numbers shown, e.g. 10.3302, 123.9058.",
                    fontSize = 13.sp,
                    color = MutedInk
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HubField(lat, { lat = coordinate(it) }, "Latitude", modifier = Modifier.weight(1f), keyboardType = KeyboardType.Decimal)
                    HubField(lng, { lng = coordinate(it) }, "Longitude", modifier = Modifier.weight(1f), keyboardType = KeyboardType.Decimal)
                }
            }
            SectionCard("Opening hours") {
                HubField(mon, { mon = it }, "Monday")
                HubField(tue, { tue = it }, "Tuesday")
                HubField(wed, { wed = it }, "Wednesday")
                HubField(thu, { thu = it }, "Thursday")
                HubField(fri, { fri = it }, "Friday")
                HubField(sat, { sat = it }, "Saturday")
                HubField(sun, { sun = it }, "Sunday")
            }
            SectionCard("Social accounts") {
                HubField(fb, { fb = it }, "Facebook")
                HubField(ig, { ig = it }, "Instagram")
                HubField(tiktok, { tiktok = it }, "TikTok")
                HubField(web, { web = it }, "Website", keyboardType = KeyboardType.Uri)
            }
            PrimaryAction("Save profile") {
                onSave(
                    place.copy(
                        name = name,
                        type = type,
                        logoEmoji = logo,
                        photos = photos.split(" ").map { it.trim() }.filter { it.isNotEmpty() },
                        description = description,
                        address = address,
                        neighborhood = neighborhood,
                        // Only keep a pin when both numbers are valid coordinates; otherwise fall back to address search.
                        latitude = lat.toDoubleOrNull()?.takeIf { it in -90.0..90.0 && lng.toDoubleOrNull() != null },
                        longitude = lng.toDoubleOrNull()?.takeIf { it in -180.0..180.0 && lat.toDoubleOrNull() != null },
                        contactPhone = phone,
                        contactEmail = email,
                        openingHours = OpeningHours(mon, tue, wed, thu, fri, sat, sun),
                        socials = SocialLinks(fb, ig, tiktok, web),
                        amenities = amenities.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    )
                )
            }
            Text("Students see changes as soon as you save.", fontSize = 13.sp, color = MutedInk)
        }
    }
}

@Composable
fun ShopStudyInfoScreen(
    place: StudyPlace,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onSave: (StudyPlace) -> Unit,
    onAddArea: (String, String, List<TableType>) -> Unit,
    onUpdateArea: (StudyArea) -> Unit,
    onRemoveArea: (String) -> Unit
) {
    var wifi by rememberSaveable(place.id, place.wifi) { mutableStateOf(place.wifi) }
    var outlets by rememberSaveable(place.id, place.powerOutlets) { mutableStateOf(place.powerOutlets) }
    var ac by rememberSaveable(place.id, place.airConditioning) { mutableStateOf(place.airConditioning) }
    var seats by rememberSaveable(place.id, place.seatingCapacity) { mutableStateOf(place.seatingCapacity.toString()) }
    var noise by rememberSaveable(place.id, place.noiseLevel.name) { mutableStateOf(place.noiseLevel.name) }
    var reservations by rememberSaveable(place.id, place.reservationsAvailable) { mutableStateOf(place.reservationsAvailable) }
    var rules by rememberSaveable(place.id, place.studyRules) { mutableStateOf(place.studyRules) }
    var areaName by rememberSaveable { mutableStateOf("") }
    var areaDesc by rememberSaveable { mutableStateOf("") }
    val newTables = remember { mutableStateListOf(TableDraft()) }
    val noiseLabel = { level: NoiseLevel -> level.name.lowercase().replaceFirstChar { it.uppercase() } }

    HubScaffold(title = "Study information", snackbarHostState = snackbar, onBack = onBack) { padding ->
        ShopColumn(padding) {
            SectionCard("Facilities") {
                ToggleRow("Wi-Fi available", wifi, { wifi = it })
                ToggleRow("Air conditioning", ac, { ac = it })
                ToggleRow("Accept reservations", reservations, { reservations = it }, "Students can request bookings")
                HubField(outlets, { outlets = it }, "Power outlets")
                HubField(seats, { seats = it }, "Seating capacity", keyboardType = KeyboardType.Number)
            }
            SectionCard("Atmosphere") {
                Text("Noise level", fontSize = 13.sp, color = MutedInk, fontWeight = FontWeight.SemiBold)
                SegmentedToggle(
                    options = NoiseLevel.entries.map(noiseLabel),
                    selected = noiseLabel(NoiseLevel.valueOf(noise)),
                    onSelect = { label -> noise = NoiseLevel.entries.first { noiseLabel(it) == label }.name }
                )
                HubField(rules, { rules = it }, "Study rules and policies", singleLine = false, minLines = 3)
            }
            PrimaryAction("Save study information") {
                onSave(
                    place.copy(
                        wifi = wifi,
                        powerOutlets = outlets,
                        airConditioning = ac,
                        seatingCapacity = seats.toIntOrNull() ?: place.seatingCapacity,
                        noiseLevel = NoiseLevel.valueOf(noise),
                        reservationsAvailable = reservations,
                        studyRules = rules
                    )
                )
            }
            SectionCard("Study areas", trailing = { Pill("${place.studyAreas.size}", Tone.Neutral) }) {
                place.studyAreas.forEachIndexed { i, area ->
                    if (i > 0) HubDivider()
                    AreaEditor(area, onUpdateArea, onRemoveArea)
                }
            }
            SectionCard("Add an area") {
                HubField(areaName, { areaName = it }, "Area name")
                HubField(areaDesc, { areaDesc = it }, "Description")
                TableEditor(newTables)
                PrimaryAction("Add study area", enabled = areaName.isNotBlank()) {
                    onAddArea(areaName, areaDesc, newTables.map { it.toTable() })
                    areaName = ""
                    areaDesc = ""
                    newTables.clear()
                    newTables.add(TableDraft())
                }
            }
        }
    }
}

/** Editable text form of a [TableType]; parsed on save so the repository can report bad values. */
private data class TableDraft(
    val id: String = "",
    val seats: String = "4",
    val count: String = "1",
    val price: String = "100"
) {
    fun toTable() = TableType(id, seats.toIntOrNull() ?: 0, count.toIntOrNull() ?: 0, price.toDoubleOrNull() ?: -1.0)

    companion object {
        fun of(t: TableType) = TableDraft(t.id, t.seats.toString(), t.count.toString(), t.pricePerHour.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() })
    }
}

/** Rows of seats / how many / ₱ per hour, one per table size, with add and remove. */
@Composable
private fun TableEditor(drafts: MutableList<TableDraft>) {
    Text("Tables", fontSize = 13.sp, color = MutedInk, fontWeight = FontWeight.SemiBold)
    drafts.forEachIndexed { i, d ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            HubField(d.seats, { drafts[i] = d.copy(seats = it.filter(Char::isDigit).take(2)) }, "Seats",
                modifier = Modifier.weight(1f), keyboardType = KeyboardType.Number)
            HubField(d.count, { drafts[i] = d.copy(count = it.filter(Char::isDigit).take(3)) }, "How many",
                modifier = Modifier.weight(1f), keyboardType = KeyboardType.Number)
            HubField(d.price, { drafts[i] = d.copy(price = it.filter { c -> c.isDigit() || c == '.' }.take(7)) }, "₱ / hour",
                modifier = Modifier.weight(1.2f), keyboardType = KeyboardType.Decimal)
            if (drafts.size > 1) {
                Text(
                    "✕",
                    color = DangerInk,
                    fontSize = 18.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { drafts.removeAt(i) }
                        .padding(8.dp)
                )
            }
        }
    }
    SecondaryAction("+ Add table size", tone = Tone.Neutral) { drafts.add(TableDraft()) }
}

@Composable
private fun AreaEditor(area: StudyArea, onUpdate: (StudyArea) -> Unit, onRemove: (String) -> Unit) {
    var name by rememberSaveable(area.id, area.name) { mutableStateOf(area.name) }
    var desc by rememberSaveable(area.id, area.description) { mutableStateOf(area.description) }
    val tables = remember(area) { mutableStateListOf(*area.tables.map(TableDraft::of).toTypedArray()) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(area.name, fontWeight = FontWeight.Bold, color = Ink, modifier = Modifier.weight(1f))
            Pill("${area.capacity} seats", Tone.Neutral)
        }
        HubField(name, { name = it }, "Name")
        HubField(desc, { desc = it }, "Description")
        TableEditor(tables)
        ActionRow {
            SecondaryAction("Save area") {
                onUpdate(area.copy(name = name, description = desc, tables = tables.map { it.toTable() }))
            }
            SecondaryAction("Remove area", tone = Tone.Danger) { onRemove(area.id) }
        }
    }
}

@Composable
fun ShopMenuScreen(
    placeId: String,
    items: List<MenuItem>,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onSave: (MenuItem) -> Unit,
    onDelete: (String) -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    var desc by rememberSaveable { mutableStateOf("") }
    var price by rememberSaveable { mutableStateOf("") }
    var emoji by rememberSaveable { mutableStateOf("🍽️") }
    var category by rememberSaveable { mutableStateOf("Drinks") }

    HubScaffold(title = "Menu & prices", snackbarHostState = snackbar, onBack = onBack) { padding ->
        ShopColumn(padding) {
            if (items.isEmpty()) EmptyState("☕", "No products yet", "Add your first item below.")
            items.forEach { item -> MenuRow(item, onSave, onDelete) }
            SectionCard("Add product") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HubField(emoji, { emoji = it }, "Emoji", modifier = Modifier.weight(1f))
                    HubField(name, { name = it }, "Product name", modifier = Modifier.weight(3f))
                }
                HubField(desc, { desc = it }, "Description")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HubField(price, { price = it }, "Price (₱)", modifier = Modifier.weight(1f), keyboardType = KeyboardType.Decimal)
                    HubField(category, { category = it }, "Category", modifier = Modifier.weight(1f))
                }
                PrimaryAction("Add to menu", enabled = name.isNotBlank()) {
                    onSave(
                        MenuItem(
                            id = StudyHubRepository.newId("menu"),
                            studyPlaceId = placeId,
                            name = name,
                            description = desc,
                            price = price.toDoubleOrNull() ?: 0.0,
                            imageEmoji = emoji,
                            available = true,
                            category = category
                        )
                    )
                    name = ""
                    desc = ""
                    price = ""
                }
            }
        }
    }
}

@Composable
private fun MenuRow(item: MenuItem, onSave: (MenuItem) -> Unit, onDelete: (String) -> Unit) {
    var name by rememberSaveable(item.id, item.name) { mutableStateOf(item.name) }
    var desc by rememberSaveable(item.id, item.description) { mutableStateOf(item.description) }
    var price by rememberSaveable(item.id, item.price) { mutableStateOf(item.price.toString()) }
    var emoji by rememberSaveable(item.id, item.imageEmoji) { mutableStateOf(item.imageEmoji) }
    var available by rememberSaveable(item.id, item.available) { mutableStateOf(item.available) }
    SectionCard(
        "${item.imageEmoji}  ${item.name}",
        trailing = { if (item.available) Pill("On menu", Tone.Success) else Pill("Hidden", Tone.Neutral) }
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HubField(emoji, { emoji = it }, "Emoji", modifier = Modifier.weight(1f))
            HubField(name, { name = it }, "Name", modifier = Modifier.weight(3f))
        }
        HubField(desc, { desc = it }, "Description")
        HubField(price, { price = it }, "Price (₱)", keyboardType = KeyboardType.Decimal)
        ToggleRow("Available", available, { available = it })
        ActionRow {
            SecondaryAction("Save") {
                onSave(
                    item.copy(
                        name = name,
                        description = desc,
                        price = price.toDoubleOrNull() ?: item.price,
                        imageEmoji = emoji,
                        available = available
                    )
                )
            }
            SecondaryAction("Delete", tone = Tone.Danger) { onDelete(item.id) }
        }
    }
}

@Composable
fun ShopPromotionsScreen(
    placeId: String,
    promos: List<Promotion>,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onSave: (Promotion) -> Unit,
    onDelete: (String) -> Unit
) {
    var title by rememberSaveable { mutableStateOf("") }
    var details by rememberSaveable { mutableStateOf("") }
    var studentDeal by rememberSaveable { mutableStateOf(true) }

    HubScaffold(title = "Promotions", snackbarHostState = snackbar, onBack = onBack) { padding ->
        ShopColumn(padding) {
            if (promos.isEmpty()) EmptyState("🏷️", "No promotions yet", "Create a deal to attract students.")
            promos.forEach { promo -> PromoRow(promo, onSave, onDelete) }
            SectionCard("New promotion") {
                HubField(title, { title = it }, "Title")
                HubField(details, { details = it }, "Details", singleLine = false, minLines = 2)
                ToggleRow("Student-friendly deal", studentDeal, { studentDeal = it })
                PrimaryAction("Create promotion", enabled = title.isNotBlank()) {
                    onSave(
                        Promotion(
                            id = StudyHubRepository.newId("promo"),
                            studyPlaceId = placeId,
                            title = title,
                            details = details,
                            studentDeal = studentDeal,
                            active = true
                        )
                    )
                    title = ""
                    details = ""
                }
            }
        }
    }
}

@Composable
private fun PromoRow(promo: Promotion, onSave: (Promotion) -> Unit, onDelete: (String) -> Unit) {
    var title by rememberSaveable(promo.id, promo.title) { mutableStateOf(promo.title) }
    var details by rememberSaveable(promo.id, promo.details) { mutableStateOf(promo.details) }
    var studentDeal by rememberSaveable(promo.id, promo.studentDeal) { mutableStateOf(promo.studentDeal) }
    var active by rememberSaveable(promo.id, promo.active) { mutableStateOf(promo.active) }
    SectionCard(
        promo.title,
        trailing = { if (promo.active) Pill("Active", Tone.Success) else Pill("Paused", Tone.Neutral) }
    ) {
        HubField(title, { title = it }, "Title")
        HubField(details, { details = it }, "Details", singleLine = false, minLines = 2)
        ToggleRow("Student-friendly deal", studentDeal, { studentDeal = it })
        ToggleRow("Active", active, { active = it })
        ActionRow {
            SecondaryAction("Save") {
                onSave(promo.copy(title = title, details = details, studentDeal = studentDeal, active = active))
            }
            SecondaryAction("Delete", tone = Tone.Danger) { onDelete(promo.id) }
        }
    }
}

@Composable
fun ShopChangePasswordScreen(
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onChangePassword: (String, String, String) -> Unit
) {
    var currentPassword by rememberSaveable { mutableStateOf("") }
    var newPassword by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }

    HubScaffold(title = "Change password", snackbarHostState = snackbar, onBack = onBack) { padding ->
        ShopColumn(padding) {
            PageHeader("Update your password", "Use at least 6 characters.")
            SectionCard("") {
                HubField(currentPassword, { currentPassword = it }, "Current password", password = true)
                HubField(newPassword, { newPassword = it }, "New password", password = true)
                HubField(confirmPassword, { confirmPassword = it }, "Confirm new password", password = true)
                PrimaryAction("Update password") {
                    onChangePassword(currentPassword, newPassword, confirmPassword)
                }
            }
        }
    }
}

@Composable
fun ShopReservationsScreen(
    reservations: List<Reservation>,
    studentEmail: (studentId: String) -> String?,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onStatus: (String, ReservationStatus) -> Unit
) {
    val open = setOf(ReservationStatus.PENDING, ReservationStatus.ACCEPTED)
    HubScaffold(title = "Reservations", snackbarHostState = snackbar, onBack = onBack) { padding ->
        ShopColumn(padding) {
            if (reservations.isEmpty()) EmptyState("🗓️", "No reservations yet", "Bookings from students will show up here.")
            reservations.sortedBy { it.status != ReservationStatus.PENDING }.forEach { rsv ->
                SectionCard(rsv.studentName, trailing = { ReservationPill(rsv.status) }) {
                    // Names aren't unique, so show the email that identifies the student's account.
                    studentEmail(rsv.studentId)?.let { InfoRow("Email", it) }
                    InfoRow("Area", rsv.areaName)
                    InfoRow("When", "${rsv.date} · ${rsv.timeSlot}")
                    InfoRow("Party", "${rsv.partySize}")
                    if (rsv.tableSeats > 0) InfoRow("Table", "${rsv.tableSeats}-seat ${if (rsv.tableSeats == 1) "desk" else "table"}")
                    InfoRow("Price", peso(rsv.totalPrice))
                    if (rsv.notes.isNotBlank()) InfoRow("Notes", rsv.notes)
                    if (rsv.status in open) {
                        ActionRow {
                            if (rsv.status == ReservationStatus.PENDING) {
                                SecondaryAction("Accept", tone = Tone.Success) { onStatus(rsv.id, ReservationStatus.ACCEPTED) }
                                SecondaryAction("Reject", tone = Tone.Danger) { onStatus(rsv.id, ReservationStatus.REJECTED) }
                            } else {
                                SecondaryAction("Mark completed") { onStatus(rsv.id, ReservationStatus.COMPLETED) }
                                SecondaryAction("Cancel", tone = Tone.Neutral) { onStatus(rsv.id, ReservationStatus.CANCELLED) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ShopReviewsScreen(
    reviews: List<Review>,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onReply: (String, String) -> Unit
) {
    HubScaffold(title = "Reviews", snackbarHostState = snackbar, onBack = onBack) { padding ->
        ShopColumn(padding) {
            if (reviews.isEmpty()) {
                EmptyState("⭐", "No feedback yet", "Student reviews will appear here.")
            } else {
                val avg = reviews.map { it.rating }.average()
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile(String.format("%.1f ★", avg), "Average rating", Modifier.weight(1f), Tone.Warning)
                    StatTile("${reviews.size}", "Reviews", Modifier.weight(1f))
                }
            }
            reviews.forEach { review ->
                var reply by rememberSaveable(review.id, review.shopReply) { mutableStateOf(review.shopReply.orEmpty()) }
                SectionCard(review.studentName, trailing = { Text("★".repeat(review.rating), color = WarningInk) }) {
                    Text(review.comment, color = Ink, fontSize = 15.sp)
                    HubField(reply, { reply = it }, if (review.shopReply == null) "Write a reply" else "Edit your reply", singleLine = false)
                    ActionRow {
                        SecondaryAction(if (review.shopReply == null) "Post reply" else "Update reply") { onReply(review.id, reply) }
                    }
                }
            }
        }
    }
}
