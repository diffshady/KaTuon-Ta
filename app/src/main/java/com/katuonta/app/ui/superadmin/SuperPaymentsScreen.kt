package com.katuonta.app.ui.superadmin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PendingActions
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.rounded.TaskAlt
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.katuonta.app.data.Payment
import com.katuonta.app.data.PaymentKind
import com.katuonta.app.data.PaymentStatus
import com.katuonta.app.data.PlaceStatus
import com.katuonta.app.data.PlatformSettings
import com.katuonta.app.data.StudyHubState
import com.katuonta.app.data.owedTo
import com.katuonta.app.data.money
import com.katuonta.app.ui.components.EmptyState
import com.katuonta.app.ui.components.HubDivider
import com.katuonta.app.ui.components.HubField
import com.katuonta.app.ui.components.HubScaffold
import com.katuonta.app.ui.components.InfoRow
import com.katuonta.app.ui.components.LocalPhoto
import com.katuonta.app.ui.components.PageHeader
import com.katuonta.app.ui.components.PrimaryAction
import com.katuonta.app.ui.components.ScreenPadding
import com.katuonta.app.ui.components.SecondaryAction
import com.katuonta.app.ui.components.SectionCard
import com.katuonta.app.ui.components.SegmentedToggle
import com.katuonta.app.ui.components.Stat
import com.katuonta.app.ui.components.StatGrid
import com.katuonta.app.ui.components.Tone
import com.katuonta.app.ui.components.rememberPhotoPicker
import com.katuonta.app.ui.shop.PaymentStatusPill
import com.katuonta.app.ui.theme.BlueMid
import com.katuonta.app.ui.theme.MutedInk

/**
 * The Super Admin's money desk: verify GCash payments students report, see what StudyHub earned and owes each
 * shop (and record payouts), browse every online payment, and set the GCash account and commission.
 */
@Composable
fun SuperPaymentsScreen(
    hub: StudyHubState,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onConfirm: (paymentId: String) -> Unit,
    onReject: (paymentId: String, reason: String) -> Unit,
    onPayout: (placeId: String, amount: Double, note: String) -> Unit,
    onSaveSettings: (number: String, name: String, qr: String?, commissionPercent: Double) -> Unit
) {
    val online = hub.payments.filter { it.viaPlatform }
    val pending = online.filter { it.status == PaymentStatus.PENDING }
    val counted = online.filter { it.counted }
    val owedByPlace = hub.places.map { it to hub.owedTo(it.id) }
    val tabs = listOf(
        if (pending.isNotEmpty()) "To verify (${pending.size})" else "To verify",
        "Payouts", "History", "Settings"
    )
    var tab by rememberSaveable { mutableStateOf(if (!hub.platform.configured) 3 else if (pending.isNotEmpty()) 0 else 1) }
    val selected = tabs[tab.coerceIn(tabs.indices)]
    val reservations = hub.reservations.associateBy { it.id }
    val placeName = { p: Payment -> hub.places.find { it.id == reservations[p.reservationId]?.studyPlaceId }?.name ?: "Unknown place" }

    HubScaffold(title = "Payments", snackbarHostState = snackbar, onBack = onBack) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SegmentedToggle(tabs, selected) { tab = tabs.indexOf(it) }
            when (tabs.indexOf(selected)) {
                0 -> {
                    if (!hub.platform.configured) {
                        SectionCard("Set up your GCash first") {
                            Text("Students can't pay online until you add your GCash number in Settings.", fontSize = 14.sp, color = MutedInk)
                        }
                    }
                    if (pending.isEmpty()) EmptyState(Icons.Rounded.TaskAlt, "Nothing to verify", "Payments students report appear here. Check your GCash, then confirm.")
                    pending.forEach { p ->
                        PendingCard(p, reservations[p.reservationId]?.studentName ?: "Student", placeName(p), onConfirm, onReject)
                    }
                }

                1 -> {
                    StatGrid(
                        listOf(
                            Stat(money(counted.sumOf { it.commission }), "Your commission earned", Icons.Outlined.Savings),
                            Stat(money(owedByPlace.sumOf { it.second }), "You owe shops", Icons.Outlined.AccountBalanceWallet),
                            Stat(money(counted.sumOf { it.amount - it.refundAmount }), "Collected (confirmed)", Icons.Outlined.Payments),
                            Stat(money(hub.payouts.sumOf { it.amount }), "Paid out so far", Icons.Outlined.PendingActions)
                        )
                    )
                    val shops = hub.places.filter { it.status != PlaceStatus.PENDING }
                    if (shops.isEmpty()) EmptyState(Icons.Outlined.AccountBalanceWallet, "No shops yet", "Approved shops are listed here with what they're owed.")
                    shops.forEach { place ->
                        val owed = hub.owedTo(place.id)
                        val sent = hub.payouts.filter { it.studyPlaceId == place.id }.sumOf { it.amount }
                        PayoutCard(place.name, owed, sent, hub.payouts.count { it.studyPlaceId == place.id }) { amount, note -> onPayout(place.id, amount, note) }
                    }
                }

                2 -> {
                    if (online.isEmpty()) EmptyState(Icons.Outlined.Payments, "No online payments yet", "Every GCash payment reported by students is listed here.")
                    online.asReversed().forEach { p ->
                        SectionCard(reservations[p.reservationId]?.studentName ?: "Student", trailing = { PaymentStatusPill(p) }) {
                            InfoRow("Shop", placeName(p))
                            InfoRow("Amount", money(p.amount))
                            InfoRow("Type", PaymentKind.label(p.kind))
                            InfoRow("Reference", p.transactionRef)
                            InfoRow("Submitted", p.paidAt)
                            if (p.counted) {
                                InfoRow("Your commission", money(p.commission))
                                InfoRow("Shop's share", money(p.shopNet))
                            }
                            if (p.status == PaymentStatus.REJECTED && p.reviewNote.isNotBlank()) InfoRow("Reason", p.reviewNote)
                        }
                    }
                }

                else -> SettingsCard(hub.platform, onSaveSettings)
            }
        }
    }
}

@Composable
private fun PendingCard(
    payment: Payment,
    student: String,
    place: String,
    onConfirm: (String) -> Unit,
    onReject: (String, String) -> Unit
) {
    var rejecting by rememberSaveable(payment.id) { mutableStateOf(false) }
    var reason by rememberSaveable(payment.id) { mutableStateOf("") }
    SectionCard(student, trailing = { PaymentStatusPill(payment) }) {
        Text(money(payment.amount), fontSize = 26.sp, fontWeight = FontWeight.Bold, color = BlueMid)
        InfoRow("For", "$place · ${PaymentKind.label(payment.kind).lowercase()}")
        InfoRow("GCash reference", payment.transactionRef)
        InfoRow("Submitted", payment.paidAt)
        Text("Open GCash, find a received payment of ${money(payment.amount)} with this reference, then confirm.", fontSize = 12.sp, color = MutedInk)
        if (rejecting) {
            HubField(reason, { reason = it }, "Reason (shown to the student)", singleLine = false)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryAction("Send rejection", tone = Tone.Danger) { onReject(payment.id, reason) }
                SecondaryAction("Cancel", tone = Tone.Neutral) { rejecting = false }
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryAction("Confirm — money received", tone = Tone.Success) { onConfirm(payment.id) }
                SecondaryAction("Reject", tone = Tone.Danger) { rejecting = true }
            }
        }
    }
}

@Composable
private fun PayoutCard(name: String, owed: Double, sent: Double, count: Int, onPayout: (Double, String) -> Unit) {
    var open by rememberSaveable(name) { mutableStateOf(false) }
    var amount by rememberSaveable(name, owed) { mutableStateOf(if (owed > 0) "%.2f".format(owed) else "") }
    var note by rememberSaveable(name) { mutableStateOf("") }
    SectionCard(name) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("You owe this shop", color = MutedInk, modifier = Modifier.weight(1f))
            Text(money(owed), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = BlueMid)
        }
        InfoRow("Paid out so far", "${money(sent)} ($count payout${if (count == 1) "" else "s"})")
        if (owed > 0) {
            HubDivider()
            if (open) {
                HubField(amount, { amount = it.filter { c -> c.isDigit() || c == '.' }.take(10) }, "Amount you sent by GCash", keyboardType = KeyboardType.Decimal)
                HubField(note, { note = it }, "Note / GCash reference (optional)")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SecondaryAction("Record payout", tone = Tone.Success) {
                        onPayout(amount.toDoubleOrNull() ?: 0.0, note)
                        open = false
                    }
                    SecondaryAction("Cancel", tone = Tone.Neutral) { open = false }
                }
            } else {
                SecondaryAction("I sent a payout") { open = true }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    platform: PlatformSettings,
    onSave: (String, String, String?, Double) -> Unit
) {
    var number by rememberSaveable(platform.gcashNumber) { mutableStateOf(platform.gcashNumber) }
    var name by rememberSaveable(platform.gcashName) { mutableStateOf(platform.gcashName) }
    var qr by rememberSaveable(platform.gcashQr) { mutableStateOf(platform.gcashQr) }
    var commission by rememberSaveable(platform.commissionPercent) {
        mutableStateOf(platform.commissionPercent.let { if (it % 1.0 == 0.0) "${it.toInt()}" else "$it" })
    }
    val pickQr = rememberPhotoPicker(maxSide = 1200) { qr = it }
    PageHeader("Payment settings", "Students send their payments to this GCash account.")
    SectionCard("StudyHub GCash") {
        HubField(number, { number = it.filter(Char::isDigit).take(11) }, "GCash number (09XXXXXXXXX)", keyboardType = KeyboardType.Phone)
        HubField(name, { name = it }, "Name on the GCash account")
        qr?.let {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                LocalPhoto(it, "GCash QR code", Modifier.size(220.dp).clip(RoundedCornerShape(16.dp)), ContentScale.Fit)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryAction(if (qr == null) "Upload GCash QR" else "Replace QR") { pickQr() }
            if (qr != null) SecondaryAction("Remove QR", tone = Tone.Neutral) { qr = null }
        }
    }
    SectionCard("Your income") {
        HubField(commission, { commission = it.filter { c -> c.isDigit() || c == '.' }.take(5) }, "Commission % kept from each payment", keyboardType = KeyboardType.Decimal)
        Text("Applies to payments confirmed from now on. Shops get the rest.", fontSize = 12.sp, color = MutedInk)
    }
    PrimaryAction("Save settings") { onSave(number, name, qr, commission.toDoubleOrNull() ?: -1.0) }
}
