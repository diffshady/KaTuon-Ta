package com.katuonta.app.ui.shop

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.vector.ImageVector
import com.katuonta.app.ui.components.IconBadge
import com.katuonta.app.ui.components.Stat
import com.katuonta.app.ui.components.StatGrid
import com.katuonta.app.ui.components.LocationField
import com.katuonta.app.ui.components.IconText
import com.katuonta.app.ui.components.StarRow
import com.katuonta.app.ui.components.menuIcon
import com.katuonta.app.ui.components.placeIcon
import androidx.compose.material.icons.rounded.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import com.katuonta.app.ui.components.LocalPhoto
import com.katuonta.app.ui.components.rememberPhotoPicker
import com.katuonta.app.ui.theme.BrandTint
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
import com.katuonta.app.ui.components.ActivityLog
import com.katuonta.app.ui.components.BookingProgress
import com.katuonta.app.ui.components.PaymentReceipt
import com.katuonta.app.ui.components.PaymentSummary
import com.katuonta.app.data.BookingDates
import com.katuonta.app.data.Payment
import com.katuonta.app.data.PaymentState
import com.katuonta.app.data.balanceFor
import com.katuonta.app.data.paidFor
import com.katuonta.app.data.stateFor
import com.katuonta.app.ui.theme.DangerTint
import androidx.compose.foundation.horizontalScroll
import com.katuonta.app.ui.components.StatusPill
import com.katuonta.app.ui.components.ToggleRow
import com.katuonta.app.ui.components.Tone
import com.katuonta.app.ui.theme.DangerInk
import com.katuonta.app.ui.theme.Ink
import com.katuonta.app.ui.theme.MutedInk
import com.katuonta.app.ui.theme.WarningInk

/** Standard scrolling body for shop screens. */
@Composable
internal fun ShopColumn(padding: androidx.compose.foundation.layout.PaddingValues, content: @Composable () -> Unit) {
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
    onReports: () -> Unit,
    onServices: () -> Unit,
    onSchedule: () -> Unit,
    onBilling: () -> Unit,
    onResubmit: (permitNumber: String, permitPhoto: String?) -> Unit,
    onChangePassword: () -> Unit
) {
    HubScaffold(title = "Shop Admin", snackbarHostState = snackbar, onLogout = onLogout) { padding ->
        ShopColumn(padding) {
            PageHeader("Hi, ${user.name}", "Manage what students see for your study place.")
            if (place == null) {
                EmptyState(Icons.Rounded.LinkOff, "No study place linked", "Ask a Super Admin to link your account to a place.")
            } else {
                SectionCard("", trailing = null) {
                    PlaceHeader(place)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusPill(place.status)
                    }
                    if (place.status == PlaceStatus.DISABLED) {
                        Text("A Super Admin has disabled this listing. Students can't see it.", fontSize = 13.sp, color = WarningInk)
                    }
                }
                if (place.status == PlaceStatus.PENDING || place.status == PlaceStatus.REJECTED) {
                    ApplicationStatus(place) { permit, photo -> onResubmit(permit, photo) }
                }
                StatGrid(listOf(
                    Stat("$pendingReservations", "Pending bookings", Icons.Outlined.PendingActions),
                    Stat("$reviewCount", "Reviews", Icons.Outlined.RateReview)
                ))
                Text("Manage", fontWeight = FontWeight.Bold, color = Ink, fontSize = 17.sp, modifier = Modifier.padding(top = 4.dp))
                if (place.status == PlaceStatus.APPROVED) {
                    NavTile(Icons.Outlined.PointOfSale, "Billing", "Walk-ins, check-in, add items, checkout & receipts", onClick = onBilling)
                }
                NavTile(Icons.Outlined.Storefront, "Place profile", "Name, logo, photos, contact", onClick = onProfile)
                NavTile(Icons.Outlined.Schedule, "Schedule", "Operating hours and closed days", onClick = onSchedule)
                NavTile(Icons.Outlined.EventSeat, "Study information", "Areas, Wi-Fi, outlets, seats, noise, rules", onClick = onStudyInfo)
                NavTile(Icons.Outlined.RoomService, "Services", "Printing, lockers, rooms and other extras", onClick = onServices)
                NavTile(Icons.Outlined.RestaurantMenu, "Menu & prices", "Food, drinks, availability", onClick = onMenu)
                NavTile(Icons.Outlined.LocalOffer, "Promotions", "Discounts and student deals", onClick = onPromos)
                NavTile(
                    Icons.Outlined.EventAvailable, "Reservations", "Accept, reject or complete bookings",
                    badge = pendingReservations.takeIf { it > 0 }?.toString(),
                    onClick = onReservations
                )
                NavTile(Icons.Outlined.StarOutline, "Reviews & feedback", "Reply to students", onClick = onReviews)
                NavTile(Icons.Outlined.BarChart, "Reports", "Income receipts, reservations, cancellations", onClick = onReports)
            }
            Text("Account", fontWeight = FontWeight.Bold, color = Ink, fontSize = 17.sp, modifier = Modifier.padding(top = 4.dp))
            NavTile(Icons.Outlined.Lock, "Change password", "Update your sign-in password", onClick = onChangePassword)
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
    var description by rememberSaveable(place.id, place.description) { mutableStateOf(place.description) }
    var address by rememberSaveable(place.id, place.address) { mutableStateOf(place.address) }
    var phone by rememberSaveable(place.id, place.contactPhone) { mutableStateOf(place.contactPhone) }
    var email by rememberSaveable(place.id, place.contactEmail) { mutableStateOf(place.contactEmail) }
    var neighborhood by rememberSaveable(place.id, place.neighborhood) { mutableStateOf(place.neighborhood) }
    var type by rememberSaveable(place.id, place.type) { mutableStateOf(place.type) }
    var fb by rememberSaveable { mutableStateOf(place.socials.facebook) }
    var ig by rememberSaveable { mutableStateOf(place.socials.instagram) }
    var tiktok by rememberSaveable { mutableStateOf(place.socials.tiktok) }
    var web by rememberSaveable { mutableStateOf(place.socials.website) }
    var lat by rememberSaveable(place.id, place.latitude) { mutableStateOf(place.latitude) }
    var lng by rememberSaveable(place.id, place.longitude) { mutableStateOf(place.longitude) }
    var amenities by rememberSaveable { mutableStateOf(place.amenities.joinToString(", ")) }
    var cover by rememberSaveable(place.id) { mutableStateOf(place.coverPhoto) }
    var logoPhoto by rememberSaveable(place.id) { mutableStateOf(place.logoPhoto) }
    val pickCover = rememberPhotoPicker { cover = it }
    val pickLogo = rememberPhotoPicker(maxSide = 600) { logoPhoto = it }

    HubScaffold(title = "Place profile", snackbarHostState = snackbar, onBack = onBack) { padding ->
        ShopColumn(padding) {
            SectionCard("Photos") {
                Text("Cover photo", fontSize = 13.sp, color = MutedInk, fontWeight = FontWeight.SemiBold)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(BrandTint)
                        .clickable(onClick = pickCover),
                    contentAlignment = Alignment.Center
                ) {
                    cover?.let { LocalPhoto(it, "Cover photo", Modifier.fillMaxSize()) }
                        ?: IconText(Icons.Rounded.AddPhotoAlternate, "Tap to add a cover photo", MutedInk, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
                ActionRow {
                    SecondaryAction(if (cover == null) "Upload cover" else "Change cover", onClick = pickCover)
                    if (cover != null) SecondaryAction("Remove", tone = Tone.Danger) { cover = null }
                }
                HubDivider()
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(Modifier.clickable(onClick = pickLogo)) { IconBadge(placeIcon(type), 72, logoPhoto) }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Shop picture", fontSize = 13.sp, color = MutedInk, fontWeight = FontWeight.SemiBold)
                        Text("Shown on your listing card. Without one, an icon for your type of place is used.", fontSize = 12.sp, color = MutedInk)
                        ActionRow {
                            SecondaryAction(if (logoPhoto == null) "Upload" else "Change", onClick = pickLogo)
                            if (logoPhoto != null) SecondaryAction("Remove", tone = Tone.Danger) { logoPhoto = null }
                        }
                    }
                }
                Text("Tap Save profile below to publish your photos.", fontSize = 12.sp, color = MutedInk)
            }
            SectionCard("Basics") {
                HubField(name, { name = it }, "Study place name")
                HubField(type, { type = it }, "Type")
                HubField(description, { description = it }, "Description", singleLine = false, minLines = 3)
                HubField(amenities, { amenities = it }, "Facilities (comma-separated)")
            }
            SectionCard("Location & contact") {
                HubField(address, { address = it }, "Address")
                HubField(neighborhood, { neighborhood = it }, "Neighborhood / area")
                HubField(phone, { phone = it }, "Contact phone", keyboardType = KeyboardType.Phone)
                HubField(email, { email = it }, "Contact email", keyboardType = KeyboardType.Email)
                LocationField(
                    lat, lng, { a, b -> lat = a; lng = b },
                    hint = "Without a pin your place only shows in List and Swipe, not on the map."
                )
                if (lat == null) Text("Not on the map yet. Add a pin so nearby students can find you.", fontSize = 12.sp, color = WarningInk)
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
                        coverPhoto = cover,
                        logoPhoto = logoPhoto,
                        description = description,
                        address = address,
                        neighborhood = neighborhood,
                        latitude = lat,
                        longitude = lng,
                        contactPhone = phone,
                        contactEmail = email,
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
    var ac by rememberSaveable(place.id, place.airConditioning) { mutableStateOf(place.airConditioning == true) }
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
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Remove table size",
                    tint = DangerInk,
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
    var category by rememberSaveable { mutableStateOf("Drinks") }
    var photo by rememberSaveable { mutableStateOf<String?>(null) }

    HubScaffold(title = "Menu & prices", snackbarHostState = snackbar, onBack = onBack) { padding ->
        ShopColumn(padding) {
            if (items.isEmpty()) EmptyState(Icons.Rounded.RestaurantMenu, "No products yet", "Add your first item below.")
            items.forEach { item -> MenuRow(item, onSave, onDelete) }
            SectionCard("Add product") {
                ProductPhoto(menuIcon(MenuItem("", "", name, "", 0.0, "", true, category)), photo) { photo = it }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HubField(name, { name = it }, "Product name", modifier = Modifier.weight(1f))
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
                            imageEmoji = "",
                            available = true,
                            category = category,
                            photo = photo
                        )
                    )
                    name = ""
                    desc = ""
                    price = ""
                    photo = null
                }
            }
        }
    }
}

/** Product picture with upload/change/remove; shows an icon for the item until a photo is picked. */
@Composable
private fun ProductPhoto(icon: ImageVector, photo: String?, onChange: (String?) -> Unit) {
    val pick = rememberPhotoPicker(maxSide = 800) { onChange(it) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.clickable(onClick = pick)) { IconBadge(icon, 72, photo) }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Product photo", fontSize = 13.sp, color = MutedInk, fontWeight = FontWeight.SemiBold)
            ActionRow {
                SecondaryAction(if (photo == null) "Add photo" else "Change", onClick = pick)
                if (photo != null) SecondaryAction("Remove", tone = Tone.Danger) { onChange(null) }
            }
        }
    }
}

@Composable
private fun MenuRow(item: MenuItem, onSave: (MenuItem) -> Unit, onDelete: (String) -> Unit) {
    var name by rememberSaveable(item.id, item.name) { mutableStateOf(item.name) }
    var desc by rememberSaveable(item.id, item.description) { mutableStateOf(item.description) }
    var price by rememberSaveable(item.id, item.price) { mutableStateOf(item.price.toString()) }
    var available by rememberSaveable(item.id, item.available) { mutableStateOf(item.available) }
    var photo by rememberSaveable(item.id, item.photo) { mutableStateOf(item.photo) }
    SectionCard(
        item.name,
        trailing = { if (item.available) Pill("On menu", Tone.Success) else Pill("Hidden", Tone.Neutral) }
    ) {
        ProductPhoto(menuIcon(item), photo) { photo = it }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HubField(name, { name = it }, "Name", modifier = Modifier.weight(1f))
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
                        available = available,
                        photo = photo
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
            if (promos.isEmpty()) EmptyState(Icons.Rounded.LocalOffer, "No promotions yet", "Create a deal to attract students.")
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
    payments: List<Payment>,
    studentEmail: (studentId: String) -> String?,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onStatus: (id: String, status: ReservationStatus, note: String) -> Unit,
    onCollectBalance: (id: String) -> Unit
) {
    val pending = reservations.filter { it.status == ReservationStatus.PENDING }
    val upcoming = reservations.filter { it.status == ReservationStatus.ACCEPTED }
    val history = reservations.filter { it.isFinished }
    val tabs = listOf("Pending (${pending.size})", "Upcoming (${upcoming.size})", "History")
    var tab by rememberSaveable { mutableStateOf(if (pending.isEmpty() && upcoming.isNotEmpty()) 1 else 0) }
    val shown = when (tab) {
        0 -> pending
        1 -> upcoming
        else -> history
    }.sortedWith(compareBy({ it.date }, { it.startHour }))

    HubScaffold(title = "Reservations", snackbarHostState = snackbar, onBack = onBack) { padding ->
        ShopColumn(padding) {
            SegmentedToggle(tabs, tabs[tab]) { tab = tabs.indexOf(it) }
            if (shown.isEmpty()) {
                when (tab) {
                    0 -> EmptyState(Icons.Rounded.TaskAlt, "All caught up", "New booking requests will appear here for approval.")
                    1 -> EmptyState(Icons.Rounded.EventBusy, "No upcoming bookings", "Approved bookings show here until they're completed.")
                    else -> EmptyState(Icons.Rounded.History, "No history yet", "Completed, rejected and cancelled bookings end up here.")
                }
            }
            shown.forEach { rsv ->
                val paid = payments.paidFor(rsv.id)
                val balance = payments.balanceFor(rsv)
                val state = payments.stateFor(rsv)
                SectionCard(rsv.studentName) {
                    BookingProgress(rsv, state)
                    // Names aren't unique, so show the email that identifies the student's account.
                    studentEmail(rsv.studentId)?.let { InfoRow("Email", it) }
                    InfoRow("Area", rsv.areaName)
                    InfoRow("When", "${BookingDates.display(rsv.date)}\n${rsv.timeSlot}")
                    InfoRow("Seat", (if (rsv.tableSeats > 0) "${rsv.tableSeats}-seat ${if (rsv.tableSeats == 1) "desk" else "table"} · " else "") + "party of ${rsv.partySize}")
                    if (rsv.notes.isNotBlank()) InfoRow("Notes", rsv.notes)
                    PaymentSummary(rsv.billTotal, paid, balance, state)
                    when (rsv.status) {
                        ReservationStatus.PENDING -> {
                            ActionRow {
                                SecondaryAction("Approve", tone = Tone.Success) { onStatus(rsv.id, ReservationStatus.ACCEPTED, "") }
                            }
                            ReasonAction(
                                label = "Reject",
                                title = "Reject this request?",
                                detail = "The student is told why. Nothing has been paid yet.",
                                reasons = listOf("Fully booked", "Closed that day", "Party too large"),
                                confirmLabel = "Reject request"
                            ) { reason -> onStatus(rsv.id, ReservationStatus.REJECTED, reason) }
                        }
                        ReservationStatus.ACCEPTED -> {
                            if (state == PaymentState.UNPAID) {
                                Text("Waiting for the student to pay (in full or a downpayment).", fontSize = 13.sp, color = MutedInk)
                            }
                            ActionRow {
                                if (balance > 0) SecondaryAction("Collect ${peso(balance)} cash") { onCollectBalance(rsv.id) }
                                if (balance <= 0) SecondaryAction("Mark completed", tone = Tone.Success) { onStatus(rsv.id, ReservationStatus.COMPLETED, "") }
                            }
                            if (balance > 0) {
                                Text("Collect the balance when the student arrives, then mark it completed.", fontSize = 12.sp, color = MutedInk)
                            }
                            ReasonAction(
                                label = "Cancel booking",
                                title = "Cancel this booking?",
                                detail = if (paid > 0) "The student gets the full ${peso(paid)} back." else "Nothing has been paid, so there's nothing to refund.",
                                reasons = listOf("Closed unexpectedly", "Area under maintenance", "Student no-show"),
                                confirmLabel = "Cancel booking"
                            ) { reason -> onStatus(rsv.id, ReservationStatus.CANCELLED, reason) }
                        }
                        else -> Unit
                    }
                    payments.filter { it.reservationId == rsv.id }.forEach { PaymentReceipt(it) }
                    ActivityLog(rsv.history)
                }
            }
        }
    }
}

/** A danger button that opens a short form asking for a reason (quick picks or typed) before confirming. */
@Composable
private fun ReasonAction(
    label: String,
    title: String,
    detail: String,
    reasons: List<String>,
    confirmLabel: String,
    onConfirm: (String) -> Unit
) {
    var open by rememberSaveable { mutableStateOf(false) }
    var reason by rememberSaveable { mutableStateOf("") }
    if (!open) {
        SecondaryAction(label, modifier = Modifier.fillMaxWidth(), tone = Tone.Danger) { open = true }
        return
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(DangerTint)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(title, fontWeight = FontWeight.Bold, color = DangerInk)
        Text(detail, fontSize = 13.sp, color = Ink)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            reasons.forEach { r ->
                Box(Modifier.clip(RoundedCornerShape(50)).clickable { reason = r }) { Pill(r, if (reason == r) Tone.Danger else Tone.Neutral) }
            }
        }
        HubField(reason, { reason = it }, "Reason (shown to the student)")
        ActionRow {
            SecondaryAction(confirmLabel, tone = Tone.Danger) {
                onConfirm(reason)
                open = false
                reason = ""
            }
            SecondaryAction("Keep", tone = Tone.Neutral) { open = false }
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
                EmptyState(Icons.Rounded.StarBorder, "No feedback yet", "Student reviews will appear here.")
            } else {
                val avg = reviews.map { it.rating }.average()
                StatGrid(listOf(
                    Stat(String.format("%.1f / 5", avg), "Average rating", Icons.Outlined.StarOutline),
                    Stat("${reviews.size}", "Reviews", Icons.Outlined.RateReview)
                ))
            }
            reviews.forEach { review ->
                var reply by rememberSaveable(review.id, review.shopReply) { mutableStateOf(review.shopReply.orEmpty()) }
                SectionCard(review.studentName, trailing = { StarRow(review.rating) }) {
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
