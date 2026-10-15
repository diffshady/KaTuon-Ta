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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.katuonta.app.data.BookingDates
import com.katuonta.app.data.CancellationPolicy
import com.katuonta.app.data.Payment
import com.katuonta.app.data.PaymentKind
import com.katuonta.app.data.PaymentMethod
import com.katuonta.app.data.PaymentPolicy
import com.katuonta.app.data.Reservation
import com.katuonta.app.data.balanceFor
import com.katuonta.app.data.paidFor
import com.katuonta.app.data.peso
import com.katuonta.app.ui.components.HubDivider
import com.katuonta.app.ui.components.HubField
import com.katuonta.app.ui.components.HubScaffold
import com.katuonta.app.ui.components.InfoRow
import com.katuonta.app.ui.components.PaymentReceipt
import com.katuonta.app.ui.components.PrimaryAction
import com.katuonta.app.ui.components.ScreenPadding
import com.katuonta.app.ui.components.SectionCard
import com.katuonta.app.ui.theme.BlueMid
import com.katuonta.app.ui.theme.BrandTint
import com.katuonta.app.ui.theme.Hairline
import com.katuonta.app.ui.theme.Ink
import com.katuonta.app.ui.theme.MutedInk
import com.katuonta.app.ui.theme.SuccessInk
import com.katuonta.app.ui.theme.SuccessTint
import kotlinx.coroutines.delay

private enum class PayStep { AMOUNT, METHOD, REVIEW, PROCESSING, DONE }

/**
 * Checkout for an approved booking, in steps: choose full payment or a downpayment (or the remaining
 * balance), pick GCash or Maya, review, then a short "processing" stage and the e-receipt.
 */
@Composable
fun PaymentScreen(
    reservation: Reservation,
    placeName: String,
    payments: List<Payment>,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onPay: (amount: Double, method: String) -> Unit,
    onViewBooking: () -> Unit
) {
    val paid = payments.paidFor(reservation.id)
    val balance = payments.balanceFor(reservation)
    val firstPayment = paid <= 0.0
    val downpayment = PaymentPolicy.downpayment(reservation.totalPrice)

    var step by rememberSaveable { mutableStateOf(if (balance <= 0.0) PayStep.DONE else PayStep.AMOUNT) }
    var payInFull by rememberSaveable { mutableStateOf(true) }
    var method by rememberSaveable { mutableStateOf(PaymentMethod.GCASH) }
    var mobile by rememberSaveable { mutableStateOf("") }
    val amount = if (!firstPayment) balance else if (payInFull) reservation.totalPrice else downpayment
    val methodLabel = "${method.label} · ${mobile.take(4)}•••${mobile.takeLast(4)}"
    val paymentCount by rememberUpdatedState(payments.size)

    // Simulated wallet hand-off, then submit. If no new payment appears (it was refused), go back to review.
    LaunchedEffect(step) {
        if (step == PayStep.PROCESSING) {
            val before = paymentCount
            delay(1600)
            onPay(amount, methodLabel)
            delay(300)
            step = if (paymentCount > before) PayStep.DONE else PayStep.REVIEW
        }
    }

    val back: () -> Unit = {
        when (step) {
            PayStep.METHOD -> step = PayStep.AMOUNT
            PayStep.REVIEW -> step = PayStep.METHOD
            PayStep.PROCESSING -> Unit
            else -> onBack()
        }
    }
    HubScaffold(
        title = if (step == PayStep.DONE) "Receipt" else "Payment",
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
            if (step != PayStep.DONE && step != PayStep.PROCESSING) StepIndicator(step)
            when (step) {
                PayStep.AMOUNT -> {
                    BookingSummary(reservation, placeName)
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
                    PrimaryAction("Continue · ${peso(amount)}") { step = PayStep.METHOD }
                }

                PayStep.METHOD -> {
                    SectionCard("Payment method") {
                        PaymentMethod.entries.forEach { m -> MethodRow(m, selected = method == m) { method = m } }
                        HubDivider()
                        HubField(
                            mobile,
                            { mobile = it.filter(Char::isDigit).take(11) },
                            "${method.label} mobile number (09XXXXXXXXX)",
                            keyboardType = KeyboardType.Phone,
                            error = if (mobile.length == 11 && !mobile.startsWith("09")) "Use an 11-digit number starting with 09." else null
                        )
                    }
                    PrimaryAction("Review payment", enabled = Regex("09\\d{9}").matches(mobile)) { step = PayStep.REVIEW }
                }

                PayStep.REVIEW -> {
                    SectionCard("Review and confirm") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    PaymentKind.label(
                                        when {
                                            !firstPayment -> PaymentKind.BALANCE
                                            payInFull -> PaymentKind.FULL
                                            else -> PaymentKind.DOWNPAYMENT
                                        }
                                    ),
                                    color = MutedInk,
                                    fontSize = 14.sp
                                )
                                Text(peso(amount), fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Ink)
                            }
                        }
                        InfoRow("Pay with", methodLabel)
                        InfoRow("Place", placeName)
                        InfoRow("When", "${BookingDates.display(reservation.date)}\n${reservation.timeSlot}")
                        val after = (balance - amount).coerceAtLeast(0.0)
                        InfoRow("Balance after", if (after > 0) "${peso(after)} (pay later)" else "₱0 · fully paid")
                    }
                    Text(
                        "Free cancellation up to ${CancellationPolicy.FULL_REFUND_HOURS} hours before your start time. " +
                            "Cancel later and you get ${(CancellationPolicy.LATE_REFUND_SHARE * 100).toInt()}% of what you paid back.",
                        fontSize = 13.sp,
                        color = MutedInk
                    )
                    Text("Demo app: no real money is charged.", fontSize = 12.sp, color = MutedInk)
                    PrimaryAction("Confirm & pay ${peso(amount)}") { step = PayStep.PROCESSING }
                }

                PayStep.PROCESSING -> Processing(method)

                PayStep.DONE -> Done(reservation, placeName, payments, balance, onViewBooking)
            }
        }
    }
}

@Composable
private fun StepIndicator(step: PayStep) {
    val labels = listOf("Amount", "Method", "Review")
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

/** Radio-button row like the mockup: name, short hint, tinted when selected. */
@Composable
private fun MethodRow(method: PaymentMethod, selected: Boolean, onSelect: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .then(if (selected) Modifier.background(BrandTint).border(1.dp, BlueMid, shape) else Modifier.border(1.dp, Hairline, shape))
            .clickable(onClick = onSelect)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onSelect, colors = RadioButtonDefaults.colors(selectedColor = BlueMid))
        Column {
            Text(method.label, fontWeight = FontWeight.SemiBold, color = Ink)
            Text(method.hint, fontSize = 12.sp, color = MutedInk)
        }
    }
}

@Composable
private fun Processing(method: PaymentMethod) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 80.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        CircularProgressIndicator(color = BlueMid, strokeWidth = 4.dp, modifier = Modifier.size(56.dp))
        Text("Processing your ${method.label} payment…", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ink, textAlign = TextAlign.Center)
        Text("Please don't close the app.", fontSize = 14.sp, color = MutedInk)
    }
}

@Composable
private fun Done(reservation: Reservation, placeName: String, payments: List<Payment>, balance: Double, onViewBooking: () -> Unit) {
    val latest = payments.lastOrNull()
    Column(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(84.dp).clip(CircleShape).background(SuccessTint), contentAlignment = Alignment.Center) {
            Box(Modifier.size(60.dp).clip(CircleShape).background(SuccessInk), contentAlignment = Alignment.Center) {
                androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(36.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            if (balance > 0) "Downpayment received!" else "Booking fully paid!",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = Ink
        )
        Text(
            if (balance > 0) "Your table is secured. ${peso(balance)} is left to pay in the app or at the counter."
            else "You're all set. See you at $placeName!",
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
        InfoRow("Paid so far", peso(payments.paidFor(reservation.id)))
        InfoRow("Balance", if (balance > 0) peso(balance) else "₱0")
    }
    PrimaryAction("View my booking", onClick = onViewBooking)
    if (payments.size > 1) {
        Text("All receipts are in My reservations.", fontSize = 12.sp, color = MutedInk)
    }
}
