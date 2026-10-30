package com.katuonta.app.ui.student

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.katuonta.app.data.BookingDates
import com.katuonta.app.data.Payment
import com.katuonta.app.data.PaymentKind
import com.katuonta.app.data.PaymentMethod
import com.katuonta.app.data.PaymentPolicy
import com.katuonta.app.data.PaymentStatus
import com.katuonta.app.data.PaymentTerms
import com.katuonta.app.data.PlatformSettings
import com.katuonta.app.data.Reservation
import com.katuonta.app.data.balanceFor
import com.katuonta.app.data.paidFor
import com.katuonta.app.data.money
import com.katuonta.app.data.peso
import com.katuonta.app.ui.components.HubDivider
import com.katuonta.app.ui.components.HubField
import com.katuonta.app.ui.components.HubScaffold
import com.katuonta.app.ui.components.InfoRow
import com.katuonta.app.ui.components.LocalPhoto
import com.katuonta.app.ui.components.PaymentReceipt
import com.katuonta.app.ui.components.PrimaryAction
import com.katuonta.app.ui.components.ScreenPadding
import com.katuonta.app.ui.components.SecondaryAction
import com.katuonta.app.ui.components.SectionCard
import com.katuonta.app.ui.components.Tone
import com.katuonta.app.ui.theme.BlueMid
import com.katuonta.app.ui.theme.BrandTint
import com.katuonta.app.ui.theme.DangerInk
import com.katuonta.app.ui.theme.Hairline
import com.katuonta.app.ui.theme.Ink
import com.katuonta.app.ui.theme.MutedInk
import com.katuonta.app.ui.theme.SuccessInk
import com.katuonta.app.ui.theme.SuccessTint
import com.katuonta.app.ui.theme.WarningInk
import com.katuonta.app.ui.theme.WarningTint

private enum class PayStep { AMOUNT, TERMS, SEND, DONE }

/**
 * Checkout for an approved booking, in steps: choose full payment or a downpayment (or the remaining
 * balance), accept the payment terms, send the money to StudyHub's GCash and submit the reference number.
 * The payment then waits for the Super Admin to confirm it; the last step shows where it stands.
 */
@Composable
fun PaymentScreen(
    reservation: Reservation,
    placeName: String,
    payments: List<Payment>,
    platform: PlatformSettings,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onPay: (amount: Double, method: String, reference: String) -> Unit,
    onViewBooking: () -> Unit
) {
    val paid = payments.paidFor(reservation.id)
    val balance = payments.balanceFor(reservation)
    val firstPayment = paid <= 0.0
    val downpayment = PaymentPolicy.downpayment(reservation.totalPrice)
    val pending = payments.lastOrNull { it.status == PaymentStatus.PENDING }
    val lastRejected = payments.lastOrNull()?.takeIf { it.status == PaymentStatus.REJECTED }

    var step by rememberSaveable { mutableStateOf(if (balance <= 0.0 || pending != null) PayStep.DONE else PayStep.AMOUNT) }
    var payInFull by rememberSaveable { mutableStateOf(true) }
    var accepted by rememberSaveable { mutableStateOf(false) }
    var reference by rememberSaveable { mutableStateOf("") }
    val amount = if (!firstPayment) balance else if (payInFull) reservation.totalPrice else downpayment
    val cleanRef = reference.filter { !it.isWhitespace() }

    // A submitted payment shows up in the list: move on to the status screen. A refusal leaves us here with a snackbar.
    val submittedCount = payments.count { it.status == PaymentStatus.PENDING }
    var seenPending by rememberSaveable { mutableStateOf(submittedCount) }
    if (submittedCount > seenPending) step = PayStep.DONE
    seenPending = submittedCount
    // Rejected while we were showing "submitted": back to the start so the student can try again.
    if (step == PayStep.DONE && pending == null && balance > 0.0 && paid <= 0.0) step = PayStep.AMOUNT

    val back: () -> Unit = {
        when (step) {
            PayStep.TERMS -> step = PayStep.AMOUNT
            PayStep.SEND -> step = PayStep.TERMS
            else -> onBack()
        }
    }
    // The phone's Back button steps back through Amount / Terms / Pay like the on-screen arrow.
    androidx.activity.compose.BackHandler(onBack = back)
    HubScaffold(
        title = if (step == PayStep.DONE) "Payment status" else "Payment",
        snackbarHostState = snackbar,
        onBack = back
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (step != PayStep.DONE) StepIndicator(step)
            when (step) {
                PayStep.AMOUNT -> {
                    BookingSummary(reservation, placeName)
                    lastRejected?.let { rejected ->
                        Notice(
                            "Your last payment was rejected",
                            "${peso(rejected.amount)} · ref ${rejected.transactionRef}. ${rejected.reviewNote.replaceFirstChar { it.uppercase() }}. You can try again.",
                            Tone.Danger
                        )
                    }
                    if (!platform.configured) {
                        Notice("Online payment isn't available yet", "StudyHub hasn't set up its GCash account. You can pay at the shop counter instead.", Tone.Warning)
                    }
                    if (firstPayment) {
                        SectionCard("How much do you want to pay now?") {
                            AmountOption(
                                title = "Pay in full",
                                amount = reservation.totalPrice,
                                detail = "All settled. Nothing to pay at the shop.",
                                selected = payInFull
                            ) { payInFull = true }
                            AmountOption(
                                title = "Downpayment (${(PaymentPolicy.DOWNPAYMENT_SHARE * 100).toInt()}%)",
                                amount = downpayment,
                                detail = "Secure your table now. Pay the ${peso(reservation.totalPrice - downpayment)} balance later in the app or in cash at the counter.",
                                selected = !payInFull
                            ) { payInFull = false }
                        }
                    } else {
                        SectionCard("Remaining balance") {
                            InfoRow("Total", peso(reservation.totalPrice))
                            InfoRow("Already paid", peso(paid))
                            HubDivider()
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Balance due", color = MutedInk, modifier = Modifier.weight(1f))
                                Text(peso(balance), fontSize = 26.sp, fontWeight = FontWeight.Bold, color = BlueMid)
                            }
                        }
                    }
                    PrimaryAction("Continue · ${peso(amount)}", enabled = platform.configured) { step = PayStep.TERMS }
                }

                PayStep.TERMS -> {
                    SectionCard("Payment terms") {
                        PaymentTerms.points.forEachIndexed { i, point ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("${i + 1}.", fontSize = 14.sp, color = BlueMid, fontWeight = FontWeight.Bold)
                                Text(point, fontSize = 14.sp, color = Ink, lineHeight = 20.sp)
                            }
                        }
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { accepted = !accepted }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = accepted, onCheckedChange = { accepted = it }, colors = CheckboxDefaults.colors(checkedColor = BlueMid))
                        Text("I have read and agree to these payment terms.", fontSize = 14.sp, color = Ink, modifier = Modifier.weight(1f))
                    }
                    PrimaryAction("Agree & continue", enabled = accepted) { step = PayStep.SEND }
                }

                PayStep.SEND -> {
                    val clipboard = LocalClipboardManager.current
                    SectionCard("1. Send ${peso(amount)} to StudyHub on GCash") {
                        Text(PaymentKind.label(
                            when {
                                !firstPayment -> PaymentKind.BALANCE
                                payInFull -> PaymentKind.FULL
                                else -> PaymentKind.DOWNPAYMENT
                            }
                        ), color = MutedInk, fontSize = 14.sp)
                        Text(peso(amount), fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Ink)
                        HubDivider()
                        InfoRow("GCash number", platform.gcashNumber)
                        InfoRow("Account name", platform.gcashName)
                        SecondaryAction("Copy number") { clipboard.setText(AnnotatedString(platform.gcashNumber)) }
                        platform.gcashQr?.let { qr ->
                            Text("Or scan the QR in GCash", fontSize = 13.sp, color = MutedInk, modifier = Modifier.padding(top = 4.dp))
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                LocalPhoto(qr, "StudyHub GCash QR code", Modifier.size(240.dp).clip(RoundedCornerShape(16.dp)), ContentScale.Fit)
                            }
                        }
                        Text("Send exactly ${peso(amount)}. Add your name in the GCash message if you can.", fontSize = 12.sp, color = MutedInk)
                    }
                    SectionCard("2. Enter the reference number") {
                        HubField(
                            reference,
                            { reference = it.filter { c -> c.isLetterOrDigit() }.take(20) },
                            "GCash reference no. (from your receipt)"
                        )
                        Text("It's the 13-digit number under \"Ref No.\" on your GCash receipt.", fontSize = 12.sp, color = MutedInk)
                    }
                    Text("StudyHub will check the payment and confirm it. You'll get a notification.", fontSize = 13.sp, color = MutedInk)
                    PrimaryAction("I've paid ${peso(amount)} · Submit", enabled = cleanRef.length >= 8) {
                        onPay(amount, PaymentMethod.GCASH.label, cleanRef)
                    }
                }

                PayStep.DONE -> Done(reservation, placeName, payments, pending, balance, onViewBooking)
            }
        }
    }
}

@Composable
private fun StepIndicator(step: PayStep) {
    val labels = listOf("Amount", "Terms", "Pay")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { i, label ->
            val active = step.ordinal >= i
            Column(Modifier.weight(1f)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(if (active) BlueMid else Hairline)
                )
                Text(
                    "${i + 1}. $label",
                    fontSize = 12.sp,
                    color = if (active) Ink else MutedInk,
                    fontWeight = if (step.ordinal == i) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun BookingSummary(reservation: Reservation, placeName: String) {
    SectionCard("Your booking") {
        InfoRow("Place", placeName)
        InfoRow("Area", reservation.areaName)
        InfoRow("Date", BookingDates.display(reservation.date))
        InfoRow("Time", reservation.timeSlot)
        if (reservation.tableSeats > 0) {
            InfoRow("Table", "${reservation.tableSeats}-seat ${if (reservation.tableSeats == 1) "desk" else "table"}")
        }
        InfoRow("Party", "${reservation.partySize}")
    }
}

@Composable
private fun Notice(title: String, text: String, tone: Tone) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(tone.tint)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(title, fontWeight = FontWeight.Bold, color = tone.ink, fontSize = 14.sp)
        Text(text, color = tone.ink, fontSize = 13.sp, lineHeight = 18.sp)
    }
}

@Composable
private fun AmountOption(title: String, amount: Double, detail: String, selected: Boolean, onSelect: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .then(if (selected) Modifier.background(BrandTint).border(1.5.dp, BlueMid, shape) else Modifier.border(1.dp, Hairline, shape))
            .clickable(onClick = onSelect)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onSelect, colors = RadioButtonDefaults.colors(selectedColor = BlueMid))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, color = Ink)
            Text(detail, fontSize = 12.sp, color = MutedInk)
        }
        Text(peso(amount), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = BlueMid, modifier = Modifier.padding(start = 8.dp))
    }
}

/** Where the booking's money stands: waiting for StudyHub to confirm, or confirmed with a receipt. */
@Composable
private fun Done(
    reservation: Reservation,
    placeName: String,
    payments: List<Payment>,
    pending: Payment?,
    balance: Double,
    onViewBooking: () -> Unit
) {
    val waiting = pending != null
    val latest = pending ?: payments.lastOrNull { it.status != PaymentStatus.REJECTED }
    Column(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        val ink = if (waiting) WarningInk else SuccessInk
        Box(Modifier.size(84.dp).clip(CircleShape).background(if (waiting) WarningTint else SuccessTint), contentAlignment = Alignment.Center) {
            Box(Modifier.size(60.dp).clip(CircleShape).background(ink), contentAlignment = Alignment.Center) {
                Icon(if (waiting) Icons.Rounded.HourglassTop else Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(36.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            when {
                waiting -> "Payment submitted"
                balance > 0 -> "Downpayment confirmed!"
                else -> "Payment confirmed!"
            },
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = Ink
        )
        Text(
            when {
                waiting -> "StudyHub is checking your ${peso(pending!!.amount)} GCash payment. Your booking shows as paid once it's confirmed, and you'll get a notification."
                balance > 0 -> "Your table is secured. ${peso(balance)} is left to pay in the app or at the counter."
                else -> "You're all set. See you at $placeName!"
            },
            fontSize = 14.sp,
            color = MutedInk,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp, start = 12.dp, end = 12.dp)
        )
    }
    latest?.let { PaymentReceipt(it) }
    SectionCard("Booking") {
        InfoRow("Place", placeName)
        InfoRow("When", "${BookingDates.display(reservation.date)}\n${reservation.timeSlot}")
        InfoRow("Total", peso(reservation.totalPrice))
        InfoRow("Paid so far", money(payments.paidFor(reservation.id)))
        InfoRow("Balance", money(balance))
    }
    PrimaryAction("View my booking", onClick = onViewBooking)
    if (payments.size > 1) {
        Text("All receipts are in My reservations.", fontSize = 12.sp, color = MutedInk)
    }
}
