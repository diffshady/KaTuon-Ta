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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.katuonta.app.data.BookingDates
import com.katuonta.app.data.CancellationPolicy
import com.katuonta.app.data.Payment
import com.katuonta.app.data.PaymentMethod
import com.katuonta.app.data.Reservation
import com.katuonta.app.data.peso
import com.katuonta.app.ui.components.HubDivider
import com.katuonta.app.ui.components.HubField
import com.katuonta.app.ui.components.HubScaffold
import com.katuonta.app.ui.components.InfoRow
import com.katuonta.app.ui.components.Pill
import com.katuonta.app.ui.components.PrimaryAction
import com.katuonta.app.ui.components.ScreenPadding
import com.katuonta.app.ui.components.SectionCard
import com.katuonta.app.ui.components.Tone
import com.katuonta.app.ui.theme.BlueMid
import com.katuonta.app.ui.theme.BrandTint
import com.katuonta.app.ui.theme.Hairline
import com.katuonta.app.ui.theme.Ink
import com.katuonta.app.ui.theme.MutedInk
import com.katuonta.app.ui.theme.SuccessInk
import com.katuonta.app.ui.theme.SuccessTint

/** Checkout for an accepted booking; once paid it turns into the "Booking confirmed" receipt. */
@Composable
fun PaymentScreen(
    reservation: Reservation,
    placeName: String,
    payment: Payment?,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onPay: (method: String) -> Unit,
    onViewBooking: () -> Unit
) {
    HubScaffold(title = if (payment == null) "Payment" else "Confirmation", snackbarHostState = snackbar, onBack = onBack) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (payment == null) {
                Checkout(reservation, placeName, onPay)
            } else {
                Confirmed(reservation, placeName, payment, onViewBooking)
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
private fun Checkout(reservation: Reservation, placeName: String, onPay: (String) -> Unit) {
    var method by rememberSaveable { mutableStateOf(PaymentMethod.GCASH) }
    var mobile by rememberSaveable { mutableStateOf("") }

    BookingSummary(reservation, placeName)

    SectionCard("") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Total amount", fontSize = 14.sp, color = MutedInk)
                if (reservation.durationHours > 0) {
                    Text(
                        "${peso(reservation.totalPrice / reservation.durationHours)} × ${reservation.durationHours} hr${if (reservation.durationHours == 1) "" else "s"}",
                        fontSize = 13.sp,
                        color = MutedInk
                    )
                }
            }
            Text(peso(reservation.totalPrice), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = BlueMid)
        }
    }

    SectionCard("Payment method") {
        PaymentMethod.entries.forEach { m ->
            MethodRow(m, selected = method == m) { method = m }
        }
        HubDivider()
        HubField(
            mobile,
            { mobile = it.filter(Char::isDigit).take(11) },
            "${method.label} mobile number (09XXXXXXXXX)",
            keyboardType = KeyboardType.Phone
        )
    }

    val ready = Regex("09\\d{9}").matches(mobile)

    Text(
        "Free cancellation up to ${CancellationPolicy.FULL_REFUND_HOURS} hours before your start time. " +
            "Cancel later and you get ${(CancellationPolicy.LATE_REFUND_SHARE * 100).toInt()}% back.",
        fontSize = 13.sp,
        color = MutedInk
    )
    Text("Demo app: no real money is charged.", fontSize = 12.sp, color = MutedInk)

    PrimaryAction("Pay Now · ${peso(reservation.totalPrice)}", enabled = ready) {
        onPay("${method.label} · ${mobile.take(4)}•••${mobile.takeLast(4)}")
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
private fun Confirmed(reservation: Reservation, placeName: String, payment: Payment, onViewBooking: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(SuccessTint),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier
                    .size(60.dp)
                    .clip(CircleShape)
                    .background(SuccessInk),
                contentAlignment = Alignment.Center
            ) {
                Text("✓", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("Booking Confirmed!", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Ink)
        Text(
            "Your booking is paid. Your e-receipt is below and in My reservations.",
            fontSize = 14.sp,
            color = MutedInk,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp, start = 12.dp, end = 12.dp)
        )
    }
    SectionCard("E-receipt", trailing = { Pill("Paid", Tone.Success) }) {
        Text(peso(payment.amount), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Ink)
        InfoRow("Method", payment.paymentMethod)
        InfoRow("Reference", payment.transactionRef)
        InfoRow("Paid", payment.paidAt)
        HubDivider()
        InfoRow("Place", placeName)
        InfoRow("When", "${BookingDates.display(reservation.date)}\n${reservation.timeSlot}")
    }
    PrimaryAction("View Booking", onClick = onViewBooking)
    Spacer(Modifier.width(1.dp))
}
