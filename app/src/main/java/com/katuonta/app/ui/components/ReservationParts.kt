package com.katuonta.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.katuonta.app.data.Payment
import com.katuonta.app.data.PaymentKind
import com.katuonta.app.data.PaymentState
import com.katuonta.app.data.Reservation
import com.katuonta.app.data.ReservationEvent
import com.katuonta.app.data.ReservationStatus
import com.katuonta.app.data.peso
import com.katuonta.app.ui.theme.BlueMid
import com.katuonta.app.ui.theme.BrandTint
import com.katuonta.app.ui.theme.DangerInk
import com.katuonta.app.ui.theme.DangerTint
import com.katuonta.app.ui.theme.Hairline
import com.katuonta.app.ui.theme.Ink
import com.katuonta.app.ui.theme.MutedInk
import com.katuonta.app.ui.theme.SuccessInk

@Composable
fun PaymentPill(state: PaymentState) {
    when (state) {
        PaymentState.FREE -> Pill("Free", Tone.Neutral)
        PaymentState.UNPAID -> Pill("Unpaid", Tone.Warning)
        PaymentState.VERIFYING -> Pill("Pending verification", Tone.Warning)
        PaymentState.PARTIAL -> Pill("Downpayment paid", Tone.Brand)
        PaymentState.PAID -> Pill("Fully paid", Tone.Success)
        PaymentState.REFUNDED -> Pill("Refunded", Tone.Neutral)
    }
}

/**
 * Requested → Approved → Paid → Done. Rejected and cancelled bookings show a red notice with the
 * shop's reason instead of the steps.
 */
@Composable
fun BookingProgress(reservation: Reservation, payment: PaymentState) {
    if (reservation.status == ReservationStatus.REJECTED || reservation.status == ReservationStatus.CANCELLED) {
        val rejected = reservation.status == ReservationStatus.REJECTED
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(DangerTint)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(if (rejected) "The shop couldn't take this booking" else "This booking was cancelled", fontWeight = FontWeight.Bold, color = DangerInk, fontSize = 14.sp)
            if (reservation.statusNote.isNotBlank()) Text("Reason: ${reservation.statusNote}", color = Ink, fontSize = 13.sp)
        }
        return
    }
    val approved = reservation.status != ReservationStatus.PENDING
    val anyPaid = payment == PaymentState.PAID || payment == PaymentState.FREE || payment == PaymentState.PARTIAL
    val steps = listOf(
        "Requested" to true,
        "Approved" to approved,
        (if (payment == PaymentState.PARTIAL) "Part paid" else "Paid") to (approved && anyPaid),
        "Done" to (reservation.status == ReservationStatus.COMPLETED)
    )
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        steps.forEachIndexed { i, (label, done) ->
            val partial = label == "Part paid"
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f).height(3.dp).background(if (i == 0) Color.Transparent else if (done) BlueMid else Hairline))
                    Box(
                        Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(if (done) (if (partial) BrandTint else BlueMid) else Hairline),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            done && partial -> Icon(Icons.Rounded.Contrast, contentDescription = "Partly paid", tint = BlueMid, modifier = Modifier.size(16.dp))
                            done -> Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            else -> Text("${i + 1}", color = MutedInk, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Box(Modifier.weight(1f).height(3.dp).background(if (i == steps.lastIndex) Color.Transparent else if (steps[i + 1].second) BlueMid else Hairline))
                }
                Text(label, fontSize = 11.sp, color = if (done) Ink else MutedInk, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

/** Total, paid so far and what's left, with the payment pill. */
@Composable
fun PaymentSummary(total: Double, paid: Double, balance: Double, state: PaymentState) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(BrandTint.copy(alpha = 0.6f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // The pill already says unpaid / fully paid, so the breakdown only appears when money is part-paid or refunded.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Total", color = MutedInk, fontSize = 14.sp)
            Spacer(Modifier.width(8.dp))
            Text(if (total > 0) peso(total) else "Free", fontWeight = FontWeight.Bold, color = Ink, fontSize = 16.sp, modifier = Modifier.weight(1f))
            PaymentPill(state)
        }
        if (state == PaymentState.PARTIAL) {
            MoneyRow("Paid", peso(paid))
            MoneyRow("Balance due", peso(balance), strong = true)
        }
        if (state == PaymentState.REFUNDED) MoneyRow("Paid", peso(paid))
    }
}

@Composable
private fun MoneyRow(label: String, value: String, strong: Boolean = false) {
    Row {
        Text(label, fontSize = 14.sp, color = MutedInk, modifier = Modifier.weight(1f))
        Text(value, fontSize = 14.sp, color = if (strong) BlueMid else Ink, fontWeight = if (strong) FontWeight.Bold else FontWeight.SemiBold)
    }
}

/** One e-receipt per payment: what it was for, how it was paid, and any refund. */
@Composable
fun PaymentReceipt(payment: Payment) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White)
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconText(Icons.AutoMirrored.Rounded.ReceiptLong, PaymentKind.label(payment.kind), BlueMid, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            when (payment.status) {
                "REFUNDED" -> Pill("Refunded", Tone.Neutral)
                "PARTIALLY_REFUNDED" -> Pill("Partly refunded", Tone.Warning)
                "PENDING" -> Pill("Pending verification", Tone.Warning)
                "REJECTED" -> Pill("Rejected", Tone.Danger)
                else -> Pill("Paid", Tone.Success)
            }
        }
        Text(peso(payment.amount), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Ink)
        Text("via ${payment.paymentMethod}", fontSize = 13.sp, color = MutedInk)
        Text("Ref ${payment.transactionRef} · ${payment.paidAt}", fontSize = 12.sp, color = MutedInk)
        if (payment.status == "REJECTED" && payment.reviewNote.isNotBlank()) {
            Text(payment.reviewNote.replaceFirstChar { it.uppercase() }, fontSize = 13.sp, color = com.katuonta.app.ui.theme.DangerInk, modifier = Modifier.padding(top = 4.dp))
        }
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

/** Collapsible "Activity" list of what happened to a booking, newest first. */
@Composable
fun ActivityLog(history: List<ReservationEvent>) {
    if (history.isEmpty()) return
    var open by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        IconText(
            if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            if (open) "Hide activity" else "Activity (${history.size})",
            BlueMid,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { open = !open }
                .padding(vertical = 4.dp)
        )
        if (open) {
            history.asReversed().forEach { event ->
                Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.Top) {
                    Box(Modifier.padding(top = 6.dp).size(7.dp).clip(CircleShape).background(BlueMid))
                    Column(Modifier.padding(start = 10.dp)) {
                        Text(event.text, fontSize = 13.sp, color = Ink)
                        Text(event.at, fontSize = 11.sp, color = MutedInk)
                    }
                }
            }
        }
    }
}
