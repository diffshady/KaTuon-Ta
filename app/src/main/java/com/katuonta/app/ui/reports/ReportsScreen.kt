package com.katuonta.app.ui.reports

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.*
import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.katuonta.app.data.BookingDates
import com.katuonta.app.data.CancellationReport
import com.katuonta.app.data.IncomeReport
import com.katuonta.app.data.PaymentKind
import com.katuonta.app.data.ReportPeriod
import com.katuonta.app.data.Reports
import com.katuonta.app.data.ReservationReport
import com.katuonta.app.data.ReservationStatus
import com.katuonta.app.data.StudyHubState
import com.katuonta.app.data.StudyPlace
import com.katuonta.app.data.balanceFor
import com.katuonta.app.data.paidFor
import com.katuonta.app.data.peso
import com.katuonta.app.ui.components.BrandGradient
import com.katuonta.app.ui.components.EmptyState
import com.katuonta.app.ui.components.HubDivider
import com.katuonta.app.ui.components.HubScaffold
import com.katuonta.app.ui.components.Pill
import com.katuonta.app.ui.components.ReservationPill
import com.katuonta.app.ui.components.ScreenPadding
import com.katuonta.app.ui.components.SecondaryAction
import com.katuonta.app.ui.components.SectionCard
import com.katuonta.app.ui.components.SegmentedToggle
import com.katuonta.app.ui.components.Stat
import com.katuonta.app.ui.components.StatGrid
import com.katuonta.app.ui.components.Tone
import com.katuonta.app.ui.theme.Ink
import com.katuonta.app.ui.theme.MutedInk
import com.katuonta.app.ui.theme.NeutralTint
import java.io.File

private const val INCOME = "Income"
private const val BOOKINGS = "Bookings"
private const val CANCELS = "Cancelled"
private const val ALL_PLACES = "all"

/**
 * Income & receipts, reservations and cancellations for [places]. A shop sees only its own place;
 * the Super Admin can switch between all places and any single one. Each tab can be shared as a CSV file.
 */
@Composable
fun ReportsScreen(
    hub: StudyHubState,
    places: List<StudyPlace>,
    showPlacePicker: Boolean,
    snackbar: SnackbarHostState,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var tab by rememberSaveable { mutableStateOf(INCOME) }
    var period by rememberSaveable { mutableStateOf(ReportPeriod.MONTH) }
    var placeFilter by rememberSaveable { mutableStateOf(ALL_PLACES) }
    val now = System.currentTimeMillis()
    val placeIds = if (placeFilter == ALL_PLACES) places.map { it.id }.toSet() else setOf(placeFilter)
    val scopeName = if (placeFilter == ALL_PLACES) (places.singleOrNull()?.name ?: "All places") else places.find { it.id == placeFilter }?.name.orEmpty()

    HubScaffold(title = "Reports", snackbarHostState = snackbar, onBack = onBack) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SegmentedToggle(listOf(INCOME, BOOKINGS, CANCELS), tab) { tab = it }
            ChipRow {
                ReportPeriod.entries.forEach { p -> Chip(p.label, period == p) { period = p } }
            }
            if (showPlacePicker) {
                ChipRow {
                    Chip("All places", placeFilter == ALL_PLACES) { placeFilter = ALL_PLACES }
                    places.forEach { p -> Chip(p.name, placeFilter == p.id) { placeFilter = p.id } }
                }
            }
            Text(
                "$scopeName · ${period.label}" + period.startMillis(now)?.let { " (from ${BookingDates.stamp(it).substringBeforeLast(",")})" }.orEmpty(),
                fontSize = 13.sp,
                color = MutedInk
            )
            when (tab) {
                INCOME -> {
                    val report = Reports.income(hub, placeIds, period, now)
                    IncomeTab(report)
                    ShareButton(report.receipts.isNotEmpty()) { shareCsv(context, "income", scopeName, period, Reports.incomeCsv(report)) }
                }
                BOOKINGS -> {
                    val report = Reports.reservations(hub, placeIds, period, now)
                    ReservationsTab(report, hub, showPlace = placeIds.size > 1)
                    ShareButton(report.rows.isNotEmpty()) { shareCsv(context, "reservations", scopeName, period, Reports.reservationsCsv(report, hub)) }
                }
                else -> {
                    val report = Reports.cancellations(hub, placeIds, period, now)
                    CancellationsTab(report, showPlace = placeIds.size > 1)
                    ShareButton(report.lines.isNotEmpty()) { shareCsv(context, "cancellations", scopeName, period, Reports.cancellationsCsv(report)) }
                }
            }
        }
    }
}

@Composable
private fun IncomeTab(report: IncomeReport) {
    StatGrid(listOf(
        Stat(money(report.net), "Net income", Icons.Outlined.AccountBalanceWallet),
        Stat(money(report.gross), "Collected", Icons.Outlined.Payments),
        Stat(money(report.refunded), "Refunded", Icons.Outlined.CurrencyExchange),
        Stat(money(report.outstanding), "Balances due", Icons.Outlined.PendingActions)
    ))
    if (report.receipts.isEmpty()) {
        EmptyState(Icons.AutoMirrored.Rounded.ReceiptLong, "No payments in this period", "Receipts appear here as students pay.")
        return
    }
    SectionCard("Breakdown") {
        Text("By payment method", fontSize = 13.sp, color = MutedInk, fontWeight = FontWeight.SemiBold)
        report.byMethod.forEach { (method, amount) -> LineItem(method, money(amount)) }
        HubDivider()
        Text("By payment type", fontSize = 13.sp, color = MutedInk, fontWeight = FontWeight.SemiBold)
        report.byKind.forEach { (kind, amount) -> LineItem(kind, money(amount)) }
    }
    SectionCard("Income receipts (${report.receipts.size})") {
        report.receipts.forEachIndexed { i, line ->
            if (i > 0) HubDivider()
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("${line.reservation?.studentName ?: "—"} · ${PaymentKind.label(line.payment.kind)}", fontWeight = FontWeight.SemiBold, color = Ink, fontSize = 14.sp)
                    Text("${line.payment.paidAt} · ${line.payment.paymentMethod}", fontSize = 12.sp, color = MutedInk)
                    Text("Ref ${line.payment.transactionRef}" + if (line.placeName.isNotBlank()) " · ${line.placeName}" else "", fontSize = 12.sp, color = MutedInk)
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(money(line.payment.amount), fontWeight = FontWeight.Bold, color = Ink)
                    when {
                        line.payment.refundAmount >= line.payment.amount -> Pill("Refunded", Tone.Neutral)
                        line.payment.refundAmount > 0 -> Pill("−${money(line.payment.refundAmount)}", Tone.Warning)
                        else -> Pill("Paid", Tone.Success)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReservationsTab(report: ReservationReport, hub: StudyHubState, showPlace: Boolean) {
    val c = report.counts
    StatGrid(listOf(
        Stat("${report.rows.size}", "Bookings", Icons.Outlined.EventNote),
        Stat(money(report.bookedValue), "Booked value", Icons.Outlined.Payments),
        Stat("${c.getValue(ReservationStatus.PENDING)}", "Pending", Icons.Outlined.HourglassEmpty),
        Stat("${c.getValue(ReservationStatus.ACCEPTED)}", "Approved", Icons.Outlined.EventAvailable),
        Stat("${c.getValue(ReservationStatus.COMPLETED)}", "Completed", Icons.Outlined.TaskAlt),
        Stat("${c.getValue(ReservationStatus.CANCELLED) + c.getValue(ReservationStatus.REJECTED)}", "Cancelled", Icons.Outlined.EventBusy)
    ))
    report.completionRate?.let {
        Text("Completion rate: ${(it * 100).toInt()}% of decided bookings were completed.", fontSize = 13.sp, color = MutedInk)
    }
    if (report.rows.isEmpty()) {
        EmptyState(Icons.Rounded.EventBusy, "No bookings in this period", "Try a longer period.")
        return
    }
    SectionCard("Reservations (${report.rows.size})") {
        report.rows.forEachIndexed { i, r ->
            if (i > 0) HubDivider()
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(r.studentName + if (r.walkIn) " · Walk-in" else "", fontWeight = FontWeight.SemiBold, color = Ink, fontSize = 14.sp)
                    Text("${BookingDates.display(r.date)} · ${r.timeSlot}", fontSize = 12.sp, color = MutedInk)
                    Text(
                        "${r.areaName} · party of ${r.partySize}" + if (showPlace) " · ${hub.places.find { it.id == r.studyPlaceId }?.name.orEmpty()}" else "",
                        fontSize = 12.sp,
                        color = MutedInk
                    )
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ReservationPill(r.status)
                    Text(money(r.totalPrice), fontWeight = FontWeight.Bold, color = Ink)
                    val balance = hub.payments.balanceFor(r)
                    if (r.status == ReservationStatus.ACCEPTED && balance > 0 && hub.payments.paidFor(r.id) > 0) {
                        Text("${money(balance)} due", fontSize = 12.sp, color = MutedInk)
                    }
                }
            }
        }
    }
}

@Composable
private fun CancellationsTab(report: CancellationReport, showPlace: Boolean) {
    StatGrid(listOf(
        Stat("${report.lines.size}", "Total", Icons.Outlined.EventBusy),
        Stat("${report.rejected}", "Rejected", Icons.Outlined.Block),
        Stat("${report.byStudents}", "By students", Icons.Outlined.Person),
        Stat("${report.byShop}", "By shop", Icons.Outlined.Storefront),
        Stat(money(report.refunded), "Refunded", Icons.Outlined.CurrencyExchange),
        Stat(money(report.kept), "Kept (late fees)", Icons.Outlined.AccountBalance)
    ))
    if (report.lines.isEmpty()) {
        EmptyState(Icons.Rounded.CheckCircle, "No cancellations in this period", "Rejected and cancelled bookings show up here.")
        return
    }
    SectionCard("Cancellations & rejections (${report.lines.size})") {
        report.lines.forEachIndexed { i, l ->
            if (i > 0) HubDivider()
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(l.reservation.studentName, fontWeight = FontWeight.SemiBold, color = Ink, fontSize = 14.sp)
                    Text("${BookingDates.display(l.reservation.date)} · ${l.reservation.timeSlot}" + if (showPlace) " · ${l.placeName}" else "", fontSize = 12.sp, color = MutedInk)
                    Text(
                        (if (l.rejected) "Rejected by the shop" else "Cancelled by: ${l.by.label}") +
                            if (l.reason.isNotBlank()) " — “${l.reason}”" else "",
                        fontSize = 12.sp,
                        color = Ink
                    )
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Pill(if (l.rejected) "Rejected" else "Cancelled", if (l.rejected) Tone.Neutral else Tone.Danger)
                    if (l.paid > 0) {
                        Text("Refund ${money(l.refunded)}", fontSize = 12.sp, color = Ink, fontWeight = FontWeight.SemiBold)
                        if (l.kept > 0) Text("Kept ${money(l.kept)}", fontSize = 12.sp, color = MutedInk)
                    } else {
                        Text("Nothing paid", fontSize = 12.sp, color = MutedInk)
                    }
                }
            }
        }
    }
}

@Composable
private fun LineItem(label: String, value: String) {
    Row {
        Text(label, fontSize = 14.sp, color = Ink, modifier = Modifier.weight(1f))
        Text(value, fontSize = 14.sp, color = Ink, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) { content() }
}

@Composable
private fun Chip(label: String, active: Boolean, onClick: () -> Unit) {
    Text(
        label,
        color = if (active) Color.White else Ink,
        fontSize = 13.sp,
        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
        modifier = Modifier
            .clip(CircleShape)
            .then(if (active) Modifier.background(BrandGradient) else Modifier.background(NeutralTint))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}

@Composable
private fun ShareButton(enabled: Boolean, onShare: () -> Unit) {
    if (enabled) SecondaryAction("Share as spreadsheet (CSV)", modifier = Modifier.fillMaxWidth(), onClick = onShare)
}

/** "₱1,250" with thousands separators; "₱0" for nothing. */
private fun money(amount: Double): String =
    if (amount <= 0.0) "₱0" else if (amount % 1.0 == 0.0) "₱%,d".format(amount.toLong()) else "₱%,.2f".format(amount)

/** Writes [csv] to the app cache and opens the share sheet (email, Drive, Sheets, Messenger…). */
private fun shareCsv(context: Context, kind: String, scope: String, period: ReportPeriod, csv: String) {
    val dir = File(context.cacheDir, "reports").apply { mkdirs() }
    val safeScope = scope.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
    val file = File(dir, "katuonta-$kind-$safeScope-${period.name.lowercase()}.csv").apply { writeText(csv) }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/csv"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, "KaTuon Ta ${kind} report · $scope · ${period.label}")
        // ClipData carries the read grant through the chooser to the app the user picks.
        clipData = android.content.ClipData.newRawUri(file.name, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, "Share ${kind} report"))
}

