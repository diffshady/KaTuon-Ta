package com.katuonta.app.ui.shop

import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import com.katuonta.app.ui.components.IconBadge
import com.katuonta.app.ui.components.IconText
import com.katuonta.app.ui.components.serviceIcon
import androidx.compose.material.icons.rounded.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.katuonta.app.data.BookingDates
import com.katuonta.app.data.BookingHours
import com.katuonta.app.data.Closure
import com.katuonta.app.data.DayHours
import com.katuonta.app.data.OwnerApplication
import com.katuonta.app.data.PlaceService
import com.katuonta.app.data.PlaceStatus
import com.katuonta.app.data.StudyPlace
import com.katuonta.app.data.WeeklySchedule
import com.katuonta.app.data.weekly
import com.katuonta.app.ui.components.ActionRow
import com.katuonta.app.ui.components.BrandGradient
import com.katuonta.app.ui.components.EmptyState
import com.katuonta.app.ui.components.HubDivider
import com.katuonta.app.ui.components.HubField
import com.katuonta.app.ui.components.HubScaffold
import com.katuonta.app.ui.components.InfoRow
import com.katuonta.app.ui.components.LocalPhoto
import com.katuonta.app.ui.components.Pill
import com.katuonta.app.ui.components.PrimaryAction
import com.katuonta.app.ui.components.SecondaryAction
import com.katuonta.app.ui.components.SectionCard
import com.katuonta.app.ui.components.ToggleRow
import com.katuonta.app.ui.components.Tone
import com.katuonta.app.ui.components.rememberPhotoPicker
import com.katuonta.app.ui.theme.BlueMid
import com.katuonta.app.ui.theme.BrandTint
import com.katuonta.app.ui.theme.DangerInk
import com.katuonta.app.ui.theme.DangerTint
import com.katuonta.app.ui.theme.Ink
import com.katuonta.app.ui.theme.MutedInk
import com.katuonta.app.ui.theme.NeutralTint
import com.katuonta.app.ui.theme.WarningInk
import com.katuonta.app.ui.theme.WarningTint

// ---------------------------------------------------------------------------------------------
// Application status (dashboard)
// ---------------------------------------------------------------------------------------------

/**
 * Where the owner's application stands. Pending: what the Super Admin checks. Rejected: the reason,
 * plus a form to fix the permit details and resubmit.
 */
@Composable
internal fun ApplicationStatus(place: StudyPlace, onResubmit: (String, String?) -> Unit) {
    val reg = place.registration
    val rejected = place.status == PlaceStatus.REJECTED
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(if (rejected) DangerTint else WarningTint)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        IconText(
            if (rejected) Icons.Rounded.ErrorOutline else Icons.Rounded.HourglassTop,
            if (rejected) "Application needs changes" else "Application under review",
            if (rejected) DangerInk else WarningInk,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )
        if (!rejected) {
            Text(
                "A Super Admin is checking your business permit. Students will see your listing once it's approved. " +
                    "Meanwhile, set up your schedule, services and menu.",
                fontSize = 13.sp,
                color = Ink
            )
            reg?.let {
                InfoRow("Submitted", it.submittedAt)
                InfoRow("Permit no.", it.permitNumber)
            }
            return@Column
        }
        reg?.reviewNote?.takeIf { it.isNotBlank() }?.let {
            Text("Reason: $it", fontSize = 14.sp, color = Ink, fontWeight = FontWeight.SemiBold)
        }
        if (reg == null) return@Column
        var permit by rememberSaveable { mutableStateOf(reg.permitNumber) }
        var photo by rememberSaveable { mutableStateOf(reg.permitPhoto) }
        val pick = rememberPhotoPicker { photo = it }
        val permitError = OwnerApplication.permitProblem(permit)
        Text("Fix the details below, then resubmit. You can also update your name or address in Place profile.", fontSize = 13.sp, color = Ink)
        HubField(permit, { permit = it }, "Business permit or DTI/SEC number", error = permitError)
        Box(
            Modifier
                .fillMaxWidth()
                .height(150.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White)
                .clickable(onClick = pick),
            contentAlignment = Alignment.Center
        ) {
            photo?.let { LocalPhoto(it, "Business permit", Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                ?: IconText(Icons.Rounded.AddAPhoto, "Tap to add a permit photo", MutedInk, fontWeight = FontWeight.Medium)
        }
        ActionRow {
            SecondaryAction("Change photo", onClick = pick)
            SecondaryAction("Resubmit for review", tone = Tone.Success) {
                if (permitError == null && photo != null) onResubmit(permit, photo)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Services
// ---------------------------------------------------------------------------------------------

private val UNITS = listOf("", "per hour", "per page", "per day", "per use")

/** Quick-add ideas so owners don't start from a blank form. */
private val PRESETS = listOf(
    PlaceService("", "Printing", "Black and white, A4", "🖨️", 5.0, "per page"),
    PlaceService("", "Charging station", "Phones and laptops", "🔌", 0.0),
    PlaceService("", "Personal locker", "Store your things", "🔒", 20.0, "per day"),
    PlaceService("", "Meeting room", "For group study", "📽️", 150.0, "per hour"),
    PlaceService("", "Headphones", "Borrow at the counter", "🎧", 0.0, "per use"),
    PlaceService("", "Coffee refills", "Brewed coffee while you study", "☕", 99.0, "per day")
)

@Composable
fun ShopServicesScreen(
    place: StudyPlace,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onSave: (PlaceService) -> Unit,
    onDelete: (String) -> Unit
) {
    HubScaffold(title = "Services", snackbarHostState = snackbar, onBack = onBack) { padding ->
        ShopColumn(padding) {
            Text(
                "Extras you offer besides seats and food. Students see them on your page; hidden ones show as unavailable.",
                fontSize = 13.sp,
                color = MutedInk
            )
            if (place.services.isEmpty()) EmptyState(Icons.Rounded.RoomService, "No services yet", "Add one below or pick a quick idea.")
            place.services.forEach { service -> ServiceEditor(service, onSave, onDelete) }
            NewService(onSave)
        }
    }
}

@Composable
private fun ServiceEditor(service: PlaceService, onSave: (PlaceService) -> Unit, onDelete: (String) -> Unit) {
    var name by rememberSaveable(service) { mutableStateOf(service.name) }
    var desc by rememberSaveable(service) { mutableStateOf(service.description) }
    var emoji by rememberSaveable(service) { mutableStateOf(service.emoji) }
    var price by rememberSaveable(service) { mutableStateOf(if (service.price > 0) service.price.toString().removeSuffix(".0") else "") }
    var unit by rememberSaveable(service) { mutableStateOf(service.unit) }
    var available by rememberSaveable(service) { mutableStateOf(service.available) }
    val priceValue = price.toDoubleOrNull()
    SectionCard(
        service.name,
        trailing = { if (service.available) Pill(service.priceLabel, Tone.Success) else Pill("Hidden", Tone.Neutral) }
    ) {
        ServiceFields(name, { name = it }, desc, { desc = it }, emoji, { emoji = it }, price, { price = it }, unit, { unit = it })
        ToggleRow("Available to students", available, { available = it })
        ActionRow {
            SecondaryAction("Save") {
                onSave(service.copy(name = name, description = desc, emoji = emoji.ifBlank { "✨" }, price = priceValue ?: 0.0, unit = unit, available = available))
            }
            SecondaryAction("Delete", tone = Tone.Danger) { onDelete(service.id) }
        }
    }
}

@Composable
private fun NewService(onSave: (PlaceService) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var desc by rememberSaveable { mutableStateOf("") }
    var emoji by rememberSaveable { mutableStateOf("✨") }
    var price by rememberSaveable { mutableStateOf("") }
    var unit by rememberSaveable { mutableStateOf("") }
    SectionCard("Add a service") {
        Text("Quick ideas", fontSize = 13.sp, color = MutedInk, fontWeight = FontWeight.SemiBold)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PRESETS.forEach { p ->
                Text(
                    "+ ${p.name}",
                    fontSize = 13.sp,
                    color = Ink,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(NeutralTint)
                        .clickable {
                            name = p.name; desc = p.description; emoji = p.emoji
                            price = if (p.price > 0) p.price.toString().removeSuffix(".0") else ""; unit = p.unit
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
        ServiceFields(name, { name = it }, desc, { desc = it }, emoji, { emoji = it }, price, { price = it }, unit, { unit = it })
        PrimaryAction("Add service", enabled = name.isNotBlank() && (price.isBlank() || (price.toDoubleOrNull() ?: -1.0) >= 0)) {
            onSave(PlaceService("", name, desc, emoji.ifBlank { "✨" }, price.toDoubleOrNull() ?: 0.0, unit))
            name = ""; desc = ""; emoji = "✨"; price = ""; unit = ""
        }
    }
}

@Composable
private fun ServiceFields(
    name: String, onName: (String) -> Unit,
    desc: String, onDesc: (String) -> Unit,
    emoji: String, onEmoji: (String) -> Unit,
    price: String, onPrice: (String) -> Unit,
    unit: String, onUnit: (String) -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.align(Alignment.CenterVertically)) { IconBadge(serviceIcon(name), 52) }
        HubField(name, onName, "Service name", modifier = Modifier.weight(1f))
    }
    HubField(desc, onDesc, "Short description (optional)")
    HubField(
        price,
        { onPrice(it.filter { c -> c.isDigit() || c == '.' }.take(8)) },
        "Price in ₱ (leave empty if free)",
        keyboardType = KeyboardType.Decimal,
        error = if (price.isNotBlank() && price.toDoubleOrNull() == null) "Enter a number, like 5 or 12.50." else null
    )
    if (price.toDoubleOrNull()?.let { it > 0 } == true) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            UNITS.forEach { u -> SmallChoice(if (u.isBlank()) "flat price" else u, unit == u) { onUnit(u) } }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Schedule
// ---------------------------------------------------------------------------------------------

/**
 * Weekly operating hours (open/closed and times per day) plus one-off closed dates. Students can only
 * book inside these hours, and closed dates can't be booked at all.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShopScheduleScreen(
    place: StudyPlace,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onSave: (WeeklySchedule) -> Unit
) {
    val original = place.weekly
    val days = remember(place.id, original) { original.days.toMutableStateList() }
    val closures = remember(place.id, original) { original.closures.toMutableStateList() }
    var addingClosure by rememberSaveable { mutableStateOf(false) }
    var closureNote by rememberSaveable { mutableStateOf("") }
    val draft = WeeklySchedule(days.toList(), closures.toList())
    val problem = draft.problem()

    HubScaffold(title = "Schedule", snackbarHostState = snackbar, onBack = onBack) { padding ->
        ShopColumn(padding) {
            Text("Students can only book during these hours. Changes don't affect bookings already made.", fontSize = 13.sp, color = MutedInk)
            SectionCard("Weekly hours") {
                days.forEachIndexed { i, d ->
                    if (i > 0) HubDivider()
                    DayRow(WeeklySchedule.DAY_NAMES[i], d) { days[i] = it }
                }
                HubDivider()
                ActionRow {
                    SecondaryAction("Copy Monday to weekdays") { (1..4).forEach { days[it] = days[0] } }
                    SecondaryAction("Same every day", tone = Tone.Neutral) { (1..6).forEach { days[it] = days[0] } }
                }
                SecondaryAction("Open 24/7 (every day, all day)", modifier = Modifier.fillMaxWidth(), tone = Tone.Neutral) {
                    (0..6).forEach { days[it] = DayHours.ALL_DAY }
                }
            }
            SectionCard("Closed dates") {
                Text("Holidays, events or maintenance. Students can't book these days.", fontSize = 13.sp, color = MutedInk)
                if (closures.isEmpty()) Text("No closed dates.", fontSize = 14.sp, color = MutedInk)
                closures.sortedBy { it.date }.forEach { c ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(BookingDates.display(c.date), fontWeight = FontWeight.SemiBold, color = Ink)
                            if (c.note.isNotBlank()) Text(c.note, fontSize = 13.sp, color = MutedInk)
                        }
                        SecondaryAction("Remove", tone = Tone.Danger) { closures.remove(c) }
                    }
                }
                HubField(closureNote, { closureNote = it }, "Note for students (optional), e.g. Holiday")
                SecondaryAction("+ Add a closed date", modifier = Modifier.fillMaxWidth()) { addingClosure = true }
            }
            problem?.let { Text(it, color = DangerInk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
            PrimaryAction("Save schedule", enabled = problem == null) { onSave(draft) }
        }
    }

    if (addingClosure) {
        val today = remember { BookingDates.todayUtcMillis() }
        val state = rememberDatePickerState(selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= today
        })
        DatePickerDialog(
            onDismissRequest = { addingClosure = false },
            confirmButton = {
                TextButton(enabled = state.selectedDateMillis != null, onClick = {
                    state.selectedDateMillis?.let { millis ->
                        val date = BookingDates.format(millis)
                        closures.removeAll { it.date == date }
                        closures.add(Closure(date, closureNote.trim()))
                        closureNote = ""
                    }
                    addingClosure = false
                }) { Text("Add", color = BlueMid, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = { TextButton(onClick = { addingClosure = false }) { Text("Cancel", color = MutedInk) } }
        ) { DatePicker(state = state, showModeToggle = false) }
    }
}

@Composable
private fun DayRow(name: String, hours: DayHours, onChange: (DayHours) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(name, fontWeight = FontWeight.SemiBold, color = Ink)
            Text(if (hours.open) hours.label else "Closed", fontSize = 12.sp, color = if (hours.open) MutedInk else DangerInk)
        }
        Switch(
            checked = hours.open,
            onCheckedChange = { onChange(hours.copy(open = it)) },
            colors = SwitchDefaults.colors(checkedTrackColor = BlueMid)
        )
    }
    if (hours.open) {
        // Turning 24 hours off goes back to a normal day.
        SmallChoice("Open 24 hours", hours.is24Hours) { onChange(if (hours.is24Hours) DayHours() else DayHours.ALL_DAY) }
        if (!hours.is24Hours) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HourSelect("Opens", hours.openHour, 0..23) { onChange(hours.copy(openHour = it, closeHour = maxOf(hours.closeHour, it + 1))) }
                Text("to", color = MutedInk)
                HourSelect("Closes", hours.closeHour, (hours.openHour + 1)..24) { onChange(hours.copy(closeHour = it)) }
            }
        }
    }
}

/** A tappable time chip that opens a list of whole hours. */
@Composable
private fun HourSelect(label: String, value: Int, range: IntRange, onPick: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Column(
            Modifier
                .width(120.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(BrandTint)
                .clickable { open = true }
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(label, fontSize = 11.sp, color = MutedInk)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(BookingHours.hourLabel(value), fontWeight = FontWeight.Bold, color = BlueMid)
                Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, tint = BlueMid)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            range.forEach { h ->
                DropdownMenuItem(
                    text = { Text(BookingHours.hourLabel(h) + if (h == 24) " (midnight)" else "") },
                    onClick = { onPick(h); open = false }
                )
            }
        }
    }
}

@Composable
private fun SmallChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        color = if (selected) Color.White else Ink,
        fontSize = 13.sp,
        modifier = Modifier
            .clip(CircleShape)
            .then(if (selected) Modifier.background(BrandGradient) else Modifier.background(NeutralTint))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    )
}

