package com.katuonta.app.ui.shop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PendingActions
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.katuonta.app.data.Payment
import com.katuonta.app.data.PaymentKind
import com.katuonta.app.data.PaymentStatus
import com.katuonta.app.data.Payout
import com.katuonta.app.data.Reservation
import com.katuonta.app.data.StudyPlace
import com.katuonta.app.data.money
import com.katuonta.app.ui.components.EmptyState
import com.katuonta.app.ui.components.HubDivider
import com.katuonta.app.ui.components.HubScaffold
import com.katuonta.app.ui.components.InfoRow
import com.katuonta.app.ui.components.PageHeader
import com.katuonta.app.ui.components.Pill
import com.katuonta.app.ui.components.ScreenPadding
import com.katuonta.app.ui.components.SectionCard
import com.katuonta.app.ui.components.SegmentedToggle
import com.katuonta.app.ui.components.Stat
import com.katuonta.app.ui.components.StatGrid
import com.katuonta.app.ui.components.Tone
import com.katuonta.app.ui.theme.BlueMid
import com.katuonta.app.ui.theme.Ink
import com.katuonta.app.ui.theme.MutedInk

/**
 * The shop's money with StudyHub: every payment for its bookings (online and at the counter), what StudyHub
 * kept as commission, and the payouts it has sent. Online payments are collected by StudyHub and paid out.
 */
@Composable
fun ShopPaymentsScreen(
    place: StudyPlace,
    reservations: List<Reservation>,
    payments: List<Payment>,
    payouts: List<Payout>,
    owed: Double,
    snackbar: SnackbarHostState,
    onBack: () -> Unit
) {
    val byReservation = reservations.associateBy { it.id }
    val mine = payments.filter { it.reservationId in byReservation }.asReversed()
    val online = mine.filter { it.viaPlatform }
    val confirmed = online.filter { it.counted }
    val awaiting = online.filter { it.status == PaymentStatus.PENDING }.sumOf { it.amount }
    val myPayouts = payouts.filter { it.studyPlaceId == place.id }
    val tabs = listOf("Transactions", "Payouts")
    var tab by rememberSaveable { mutableStateOf(tabs[0]) }

    HubScaffold(title = "Payments", snackbarHostState = snackbar, onBack = onBack) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            PageHeader("Payments & payouts", "Students pay StudyHub by GCash. StudyHub keeps its commission and sends you the rest.")
            StatGrid(
                listOf(
                    Stat(money(owed), "StudyHub owes you", Icons.Outlined.AccountBalanceWallet),
                    Stat(money(awaiting), "Awaiting confirmation", Icons.Outlined.PendingActions),
                    Stat(money(confirmed.sumOf { it.shopNet }), "Your share (confirmed)", Icons.Outlined.Savings),
                    Stat(money(myPayouts.sumOf { it.amount }), "Paid out to you", Icons.Outlined.Payments)
                )
            )
            SectionCard("Statement") {
                InfoRow("Collected by StudyHub", money(confirmed.sumOf { it.amount - it.refundAmount }))
                InfoRow("StudyHub commission", "− " + money(confirmed.sumOf { it.commission }))
                HubDivider()
                InfoRow("Your share", money(confirmed.sumOf { it.shopNet }))
                InfoRow("Already paid out", "− " + money(myPayouts.sumOf { it.amount }))
                HubDivider()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("StudyHub owes you", color = MutedInk, modifier = Modifier.weight(1f))
                    Text(money(owed), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = BlueMid)
                }
            }
            SegmentedToggle(tabs, tab) { tab = it }
            if (tab == tabs[0]) {
                if (mine.isEmpty()) EmptyState(Icons.Outlined.Payments, "No payments yet", "Payments for your bookings appear here.")
                mine.forEach { TransactionCard(it, byReservation[it.reservationId]) }
            } else {
                if (myPayouts.isEmpty()) EmptyState(Icons.Outlined.AccountBalanceWallet, "No payouts yet", "When StudyHub sends you money by GCash it is listed here.")
                myPayouts.asReversed().forEach { payout ->
                    SectionCard("Payout") {
                        InfoRow("Amount", money(payout.amount))
                        InfoRow("Sent", payout.paidAt)
                        if (payout.note.isNotBlank()) InfoRow("Note", payout.note)
                    }
                }
            }
        }
    }
}

@Composable
private fun TransactionCard(payment: Payment, reservation: Reservation?) {
    SectionCard(
        reservation?.studentName ?: "Customer",
        trailing = { PaymentStatusPill(payment) }
    ) {
        InfoRow("Amount", money(payment.amount))
        InfoRow("Type", PaymentKind.label(payment.kind))
        if (reservation != null) InfoRow("Booking", "${reservation.date} · ${reservation.timeSlot}")
        InfoRow("Paid via", if (payment.viaPlatform) "GCash to StudyHub" else payment.paymentMethod)
        InfoRow("Reference", payment.transactionRef)
        InfoRow("Date", payment.paidAt)
        when {
            payment.counted && payment.viaPlatform -> {
                InfoRow("StudyHub commission", "− " + money(payment.commission))
                InfoRow("Your share", money(payment.shopNet))
            }
            payment.counted -> Text("Collected by you at the counter. Nothing owed to StudyHub.", fontSize = 12.sp, color = MutedInk)
            payment.status == PaymentStatus.PENDING -> Text("Waiting for StudyHub to confirm this payment.", fontSize = 12.sp, color = MutedInk)
            payment.status == PaymentStatus.REJECTED -> Text("Rejected: ${payment.reviewNote}", fontSize = 12.sp, color = MutedInk)
        }
        if (payment.refundAmount > 0) Text("Refunded ${money(payment.refundAmount)} to the student.", fontSize = 12.sp, color = Ink)
    }
}

@Composable
internal fun PaymentStatusPill(payment: Payment) {
    when (payment.status) {
        PaymentStatus.PENDING -> Pill("Pending", Tone.Warning)
        PaymentStatus.REJECTED -> Pill("Rejected", Tone.Danger)
        PaymentStatus.REFUNDED -> Pill("Refunded", Tone.Neutral)
        PaymentStatus.PARTIALLY_REFUNDED -> Pill("Partly refunded", Tone.Warning)
        else -> Pill("Confirmed", Tone.Success)
    }
}
