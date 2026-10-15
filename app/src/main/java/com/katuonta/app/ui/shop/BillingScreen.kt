package com.katuonta.app.ui.shop

import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size
import com.katuonta.app.ui.components.IconText
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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
import com.katuonta.app.data.BookingHours
import com.katuonta.app.data.MenuItem
import com.katuonta.app.data.Payment
import com.katuonta.app.data.PaymentKind
import com.katuonta.app.data.Reservation
import com.katuonta.app.data.ReservationStatus
import com.katuonta.app.data.StudyHubRepository
import com.katuonta.app.data.StudyPlace
import com.katuonta.app.data.balanceFor
import com.katuonta.app.data.label
import com.katuonta.app.data.paidFor
import com.katuonta.app.data.peso
import com.katuonta.app.data.priceFor
import com.katuonta.app.data.stateFor
import com.katuonta.app.data.tablesLeftFor
import com.katuonta.app.data.weekly
import com.katuonta.app.ui.components.ActionRow
import com.katuonta.app.ui.components.BrandGradient
import com.katuonta.app.ui.components.EmptyState
import com.katuonta.app.ui.components.HubDivider
import com.katuonta.app.ui.components.HubField
import com.katuonta.app.ui.components.HubScaffold
import com.katuonta.app.ui.components.PaymentPill
import com.katuonta.app.ui.components.Pill
import com.katuonta.app.ui.components.PrimaryAction
import com.katuonta.app.ui.components.SecondaryAction
import com.katuonta.app.ui.components.SectionCard
import com.katuonta.app.ui.components.SegmentedToggle
import com.katuonta.app.ui.components.Tone
import com.katuonta.app.ui.theme.BlueMid
import com.katuonta.app.ui.theme.BrandTint
import com.katuonta.app.ui.theme.DangerInk
import com.katuonta.app.ui.theme.Ink
import com.katuonta.app.ui.theme.MutedInk
import com.katuonta.app.ui.theme.NeutralTint
import com.katuonta.app.ui.theme.SuccessInk
import com.katuonta.app.ui.theme.WarningInk
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Actions the billing screen can take; grouped so the screen's parameter list stays readable. */
class BillingActions(
    val onWalkIn: (name: String, party: Int, area: String, tableId: String, hours: Int) -> Unit,
    val onCheckIn: (id: String) -> Unit,
    val onExtend: (id: String) -> Unit,
    val onAddItem: (id: String, name: String, price: Double, qty: Int, kind: String) -> Unit,
    val onRemoveItem: (id: String, itemId: String) -> Unit,
    val onSettle: (id: String, method: String) -> Unit
)

/**
 * The counter: check in walk-ins and today's reservations, add food and services to their bills, extend stays,
 * then take payment (cash, GCash or Maya) and check them out with an itemized receipt.
 */
@Composable
fun ShopBillingScreen(
    place: StudyPlace,
    reservations: List<Reservation>,
    payments: List<Payment>,
    menu: List<MenuItem>,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    actions: BillingActions
) {
    // Re-read the clock every 30 s so elapsed times and "arriving" lists stay current.
    val now by produceState(System.currentTimeMillis()) { while (true) { delay(30_000); value = System.currentTimeMillis() } }
    val today = BookingDates.format(BookingDates.todayUtcMillis(Calendar.getInstance().apply { timeInMillis = now }))
    val inShop = reservations.filter { it.isCheckedIn }.sortedBy { it.checkedInAt }
    val arriving = reservations.filter { it.status == ReservationStatus.ACCEPTED && !it.walkIn && it.date == today && it.checkedInAt == null }
        .sortedBy { it.startHour }
    val paidToday = reservations.filter { it.checkedOutAt != null && BookingDates.format(BookingDates.todayUtcMillis(Calendar.getInstance().apply { timeInMillis = it.checkedOutAt })) == today }
        .sortedByDescending { it.checkedOutAt }
    val tabs = listOf("In shop (${inShop.size})", "Arriving (${arriving.size})", "Paid today")
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var addingWalkIn by rememberSaveable { mutableStateOf(false) }

    HubScaffold(title = "Billing", snackbarHostState = snackbar, onBack = onBack) { padding ->
        ShopColumn(padding) {
            val collected = paidToday.sumOf { payments.paidFor(it.id) }
            Text(
                "Today: ${inShop.size} in the shop · ${paidToday.size} checked out · ${if (collected > 0) peso(collected) else "₱0"} billed",
                fontSize = 13.sp,
                color = MutedInk
            )
            if (!addingWalkIn) {
                PrimaryAction("+ New walk-in") { addingWalkIn = true }
            } else {
                WalkInForm(place, reservations, today, now, onCancel = { addingWalkIn = false }) { name, party, area, table, hours ->
                    actions.onWalkIn(name, party, area, table, hours)
                    addingWalkIn = false
                    tab = 0
                }
            }
            SegmentedToggle(tabs, tabs[tab]) { tab = tabs.indexOf(it) }
            when (tab) {
                0 -> {
                    if (inShop.isEmpty()) EmptyState(Icons.Rounded.EventSeat, "Nobody checked in", "Check in a walk-in or one of today's reservations.")
                    inShop.forEach { OpenBill(it, place, payments, menu, now, actions) }
                }
                1 -> {
                    if (arriving.isEmpty()) EmptyState(Icons.Rounded.EventBusy, "No more arrivals today", "Approved bookings for today appear here.")
                    arriving.forEach { rsv ->
                        SectionCard(rsv.studentName, trailing = { PaymentPill(payments.stateFor(rsv)) }) {
                            Text("${rsv.timeSlot} · ${rsv.areaName} · ${tableText(rsv)}", fontSize = 14.sp, color = Ink)
                            val due = payments.balanceFor(rsv)
                            Text(if (due > 0) "${peso(due)} still to pay" else "Fully paid online", fontSize = 13.sp, color = if (due > 0) WarningInk else SuccessInk)
                            PrimaryAction("Check in") { actions.onCheckIn(rsv.id) }
                        }
                    }
                }
                else -> {
                    if (paidToday.isEmpty()) EmptyState(Icons.AutoMirrored.Rounded.ReceiptLong, "No bills closed yet today", "Checked-out customers and their receipts appear here.")
                    paidToday.forEach { BillReceipt(it, payments) }
                }
            }
        }
    }
}

/** New walk-in: who, how many, which table (with what's free right now) and for how long. */
@Composable
private fun WalkInForm(
    place: StudyPlace,
    reservations: List<Reservation>,
    today: String,
    now: Long,
    onCancel: () -> Unit,
    onCheckIn: (String, Int, String, String, Int) -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    var party by rememberSaveable { mutableIntStateOf(1) }
    var areaName by rememberSaveable { mutableStateOf(place.studyAreas.firstOrNull()?.name.orEmpty()) }
    var tableId by rememberSaveable { mutableStateOf("") }
    var hours by rememberSaveable { mutableIntStateOf(1) }
    val hour = Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY)
    val open = place.weekly.hoursOn(today)
    val maxHours = open?.let { (it.closeHour - hour).coerceAtLeast(0) } ?: 0
    val area = place.studyAreas.find { it.name == areaName }
    val table = area?.tables?.find { it.id == tableId && it.seats >= party }

    SectionCard("New walk-in") {
        if (open == null || hour !in open.openHour until open.closeHour) {
            Text("You're closed right now (${open?.label ?: "closed today"}), so walk-ins can't be checked in.", color = DangerInk, fontSize = 13.sp)
            SecondaryAction("Close", tone = Tone.Neutral, onClick = onCancel)
            return@SectionCard
        }
        HubField(name, { name = it }, "Customer name (optional)")
        Stepper("Party", party, 1, area?.largestTable ?: 1) { party = it }
        Label("Area")
        ChipRow { place.studyAreas.forEach { a -> Choice(a.name, a.name == areaName) { areaName = a.name; tableId = "" } } }
        Label("Table · free now for $hours hr${if (hours == 1) "" else "s"}")
        ChipRow {
            area?.tables?.sortedBy { it.seats }?.forEach { t ->
                val free = reservations.tablesLeftFor(place.id, t, today, hour, hours.coerceAtMost(maxHours.coerceAtLeast(1)))
                val fits = t.seats >= party && free > 0
                Choice("${t.label} · ${if (t.seats < party) "too small" else "$free free"}", t.id == tableId && fits, enabled = fits) { tableId = t.id }
            }
        }
        Stepper("Hours", hours, 1, maxHours.coerceAtLeast(1)) { hours = it }
        Text("Until ${BookingHours.hourLabel(hour + hours)} · closes ${BookingHours.hourLabel(open.closeHour)}", fontSize = 12.sp, color = MutedInk)
        if (table != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${peso(table.pricePerHour)}/hr × $hours", color = MutedInk, modifier = Modifier.weight(1f))
                Text(peso(table.priceFor(hours)), fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Ink)
            }
        }
        ActionRow {
            SecondaryAction(if (table != null) "Check in" else "Pick a table", tone = if (table != null) Tone.Success else Tone.Neutral) {
                if (table != null) onCheckIn(name, party, areaName, table.id, hours)
            }
            SecondaryAction("Cancel", tone = Tone.Neutral, onClick = onCancel)
        }
    }
}

/** A customer in the shop: time so far, items on the bill, and checkout with payment. */
@Composable
private fun OpenBill(
    rsv: Reservation,
    place: StudyPlace,
    payments: List<Payment>,
    menu: List<MenuItem>,
    now: Long,
    actions: BillingActions
) {
    val paid = payments.paidFor(rsv.id)
    val due = payments.balanceFor(rsv)
    val endHour = rsv.startHour + rsv.durationHours
    val nowHour = Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY)
    val overtime = nowHour >= endHour
    var checkingOut by rememberSaveable(rsv.id) { mutableStateOf(false) }
    var method by rememberSaveable(rsv.id) { mutableStateOf(StudyHubRepository.COUNTER_CASH) }
    var tendered by rememberSaveable(rsv.id) { mutableStateOf("") }
    var customName by rememberSaveable(rsv.id) { mutableStateOf("") }
    var customPrice by rememberSaveable(rsv.id) { mutableStateOf("") }

    SectionCard(rsv.studentName, trailing = { Pill(if (rsv.walkIn) "Walk-in" else "Reservation", if (rsv.walkIn) Tone.Warning else Tone.Brand) }) {
        Text("${rsv.areaName} · ${tableText(rsv)} · party of ${rsv.partySize}", fontSize = 14.sp, color = Ink)
        Text(
            "In since ${time(rsv.checkedInAt ?: now)} · ${elapsed(now - (rsv.checkedInAt ?: now))} · booked until ${BookingHours.hourLabel(endHour)}",
            fontSize = 13.sp,
            color = if (overtime) DangerInk else MutedInk
        )
        if (overtime) Text("⏰ Past the booked time — add an hour or check out.", fontSize = 13.sp, color = DangerInk, fontWeight = FontWeight.SemiBold)

        // The bill so far.
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(BrandTint.copy(alpha = 0.6f))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Line("${tableText(rsv)} × ${rsv.durationHours} hr${if (rsv.durationHours == 1) "" else "s"}", peso(rsv.totalPrice))
            rsv.extras.forEach { item ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${item.qty}× ${item.name}", fontSize = 14.sp, color = Ink, modifier = Modifier.weight(1f))
                    Text(peso(item.total), fontSize = 14.sp, color = Ink)
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Remove ${item.name}",
                        tint = DangerInk,
                        modifier = Modifier.padding(start = 8.dp).size(26.dp).clip(CircleShape).clickable { actions.onRemoveItem(rsv.id, item.id) }.padding(4.dp)
                    )
                }
            }
            HubDivider()
            Line("Total", peso(rsv.billTotal), bold = true)
            if (paid > 0) Line("Paid already", "−${peso(paid)}")
            Line("Balance due", if (due > 0) peso(due) else "₱0", bold = true, color = if (due > 0) BlueMid else SuccessInk)
        }

        // Quick add from the menu and services.
        val quick = menu.filter { it.available }.map { Triple(it.name, it.price, "MENU") } +
            place.services.filter { it.available && it.price > 0 }.map { Triple(it.name, it.price, "SERVICE") }
        if (quick.isNotEmpty()) {
            Label("Add to bill")
            ChipRow {
                quick.forEach { (name, price, kind) ->
                    Choice("+ $name · ${peso(price)}", false) { actions.onAddItem(rsv.id, name, price, 1, kind) }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            HubField(customName, { customName = it }, "Other item", modifier = Modifier.weight(2f))
            HubField(customPrice, { customPrice = it.filter { c -> c.isDigit() || c == '.' }.take(7) }, "₱", modifier = Modifier.weight(1f), keyboardType = KeyboardType.Decimal)
        }
        ActionRow {
            SecondaryAction("Add item") {
                val price = customPrice.toDoubleOrNull()
                if (customName.isNotBlank() && price != null) {
                    actions.onAddItem(rsv.id, customName, price, 1, "OTHER"); customName = ""; customPrice = ""
                }
            }
            SecondaryAction("+1 hour", tone = Tone.Neutral) { actions.onExtend(rsv.id) }
        }

        if (!checkingOut) {
            PrimaryAction(if (due > 0) "Check out · ${peso(due)} due" else "Check out") { checkingOut = true }
            return@SectionCard
        }
        if (due > 0) {
            Label("Payment")
            ChipRow { StudyHubRepository.COUNTER_METHODS.forEach { m -> Choice(m, method == m) { method = m } } }
            if (method == StudyHubRepository.COUNTER_CASH) {
                HubField(tendered, { tendered = it.filter { c -> c.isDigit() || c == '.' }.take(8) }, "Cash received (₱)", keyboardType = KeyboardType.Decimal)
                val cash = tendered.toDoubleOrNull()
                when {
                    cash == null -> Unit
                    cash < due -> Text("Short by ${peso(due - cash)}.", color = DangerInk, fontSize = 13.sp)
                    else -> Text("Change: ${if (cash - due <= 0.0) "₱0" else peso(cash - due)}", color = SuccessInk, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            } else {
                Text("Have the customer pay ${peso(due)} to your $method QR, then confirm.", fontSize = 13.sp, color = MutedInk)
            }
        }
        val cashOk = method != StudyHubRepository.COUNTER_CASH || due <= 0 || (tendered.toDoubleOrNull() ?: 0.0) >= due
        ActionRow {
            SecondaryAction(if (due > 0) "Confirm ${peso(due)} & check out" else "Confirm check out", tone = if (cashOk) Tone.Success else Tone.Neutral) {
                if (cashOk) { actions.onSettle(rsv.id, method); checkingOut = false }
            }
            SecondaryAction("Back", tone = Tone.Neutral) { checkingOut = false }
        }
    }
}

/** Itemized receipt for a closed bill: seat time, items, and how it was paid. */
@Composable
private fun BillReceipt(rsv: Reservation, payments: List<Payment>) {
    var open by rememberSaveable(rsv.id) { mutableStateOf(false) }
    val mine = payments.filter { it.reservationId == rsv.id }
    SectionCard(rsv.studentName, trailing = { Text(peso(rsv.billTotal), fontWeight = FontWeight.Bold, color = Ink) }) {
        Text(
            "${if (rsv.walkIn) "Walk-in" else "Reservation"} · ${time(rsv.checkedInAt ?: 0)}–${time(rsv.checkedOutAt ?: 0)} · ${mine.joinToString { it.paymentMethod.substringBefore(" ·") }.ifBlank { "No payment needed" }}",
            fontSize = 13.sp,
            color = MutedInk
        )
        IconText(
            if (open) Icons.Rounded.ExpandLess else Icons.AutoMirrored.Rounded.ReceiptLong,
            if (open) "Hide receipt" else "View receipt",
            BlueMid,
            fontSize = 14.sp,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { open = !open }.padding(vertical = 4.dp)
        )
        if (!open) return@SectionCard
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(NeutralTint)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("OFFICIAL RECEIPT", fontWeight = FontWeight.Black, color = Ink, fontSize = 13.sp, letterSpacing = 1.sp)
            Text(BookingDates.display(rsv.date), fontSize = 12.sp, color = MutedInk)
            HubDivider()
            Line("${tableText(rsv)} × ${rsv.durationHours} hr${if (rsv.durationHours == 1) "" else "s"}", peso(rsv.totalPrice))
            rsv.extras.forEach { Line("${it.qty}× ${it.name}", peso(it.total)) }
            HubDivider()
            Line("TOTAL", peso(rsv.billTotal), bold = true)
            mine.forEach { p ->
                Line("${PaymentKind.label(p.kind)} · ${p.paymentMethod}", peso(p.amount))
                Text("Ref ${p.transactionRef} · ${p.paidAt}", fontSize = 11.sp, color = MutedInk)
            }
        }
    }
}

@Composable
private fun Line(label: String, value: String, bold: Boolean = false, color: Color = Ink) {
    Row {
        Text(label, fontSize = 14.sp, color = Ink, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.weight(1f))
        Text(value, fontSize = 14.sp, color = color, fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold)
    }
}

@Composable
private fun Label(text: String) = Text(text, fontSize = 13.sp, color = MutedInk, fontWeight = FontWeight.SemiBold)

@Composable
private fun ChipRow(content: @Composable () -> Unit) =
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }

@Composable
private fun Choice(label: String, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Text(
        label,
        color = when {
            selected -> Color.White
            enabled -> Ink
            else -> MutedInk.copy(alpha = 0.6f)
        },
        fontSize = 13.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        modifier = Modifier
            .clip(CircleShape)
            .then(if (selected) Modifier.background(BrandGradient) else Modifier.background(NeutralTint))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}

/** − value + for small whole numbers. */
@Composable
private fun Stepper(label: String, value: Int, min: Int, max: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 14.sp, color = Ink, modifier = Modifier.weight(1f))
        Choice("−", false, enabled = value > min) { onChange(value - 1) }
        Text("$value", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Ink, modifier = Modifier.padding(horizontal = 16.dp))
        Choice("+", false, enabled = value < max) { onChange(value + 1) }
    }
}

private fun tableText(rsv: Reservation) =
    if (rsv.tableSeats > 0) "${rsv.tableSeats}-seat ${if (rsv.tableSeats == 1) "desk" else "table"}" else "Seat"

private fun time(millis: Long): String = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(millis))

private fun elapsed(ms: Long): String {
    val minutes = (ms / 60_000).coerceAtLeast(0)
    return if (minutes < 60) "${minutes}m" else "${minutes / 60}h ${minutes % 60}m"
}

