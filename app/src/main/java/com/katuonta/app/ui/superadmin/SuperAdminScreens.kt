package com.katuonta.app.ui.superadmin

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import com.katuonta.app.ui.components.IconText
import com.katuonta.app.ui.components.Stat
import com.katuonta.app.ui.components.StatGrid
import androidx.compose.material.icons.rounded.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.katuonta.app.data.ContentReport
import com.katuonta.app.data.EmailRules
import com.katuonta.app.data.PlaceStatus
import com.katuonta.app.data.StudyHubState
import com.katuonta.app.data.StudyPlace
import com.katuonta.app.data.UserAccount
import com.katuonta.app.data.UserRole
import com.katuonta.app.data.Registration
import com.katuonta.app.ui.components.LocalPhoto
import com.katuonta.app.ui.components.MapPreview
import com.katuonta.app.ui.components.coordinateLabel
import com.katuonta.app.ui.theme.DangerInk
import com.katuonta.app.ui.theme.DangerTint
import com.katuonta.app.ui.theme.NeutralTint
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import com.katuonta.app.ui.components.ActionRow
import com.katuonta.app.ui.components.EmptyState
import com.katuonta.app.ui.components.HubField
import com.katuonta.app.ui.components.HubScaffold
import com.katuonta.app.ui.components.InfoRow
import com.katuonta.app.ui.components.NavTile
import com.katuonta.app.ui.components.PageHeader
import com.katuonta.app.ui.components.Pill
import com.katuonta.app.ui.components.PlaceHeader
import com.katuonta.app.ui.components.PrimaryAction
import com.katuonta.app.ui.components.RoleCaption
import com.katuonta.app.ui.components.ScreenPadding
import com.katuonta.app.ui.components.SecondaryAction
import com.katuonta.app.ui.components.SectionCard
import com.katuonta.app.ui.components.SegmentedToggle
import com.katuonta.app.ui.components.StatusPill
import com.katuonta.app.ui.components.Tone
import com.katuonta.app.ui.theme.BlueMid
import com.katuonta.app.ui.theme.BrandTint
import com.katuonta.app.ui.theme.Ink
import com.katuonta.app.ui.theme.MutedInk

@Composable
private fun AdminColumn(padding: PaddingValues, content: @Composable () -> Unit) {
    Column(
        Modifier
            .padding(padding)
            .verticalScroll(rememberScrollState())
            .padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) { content() }
}

@Composable
fun SuperDashboardScreen(
    user: UserAccount,
    hub: StudyHubState,
    snackbar: SnackbarHostState,
    onLogout: () -> Unit,
    onPlaces: () -> Unit,
    onStudents: () -> Unit,
    onShops: () -> Unit,
    onBusinessReports: () -> Unit,
    onPayments: () -> Unit,
    onNotifications: () -> Unit,
    unreadCount: Int,
    onReports: () -> Unit
) {
    val pending = hub.places.count { it.status == PlaceStatus.PENDING }
    val live = hub.places.count { it.status == PlaceStatus.APPROVED }
    val openReports = hub.reports.count { !it.resolved }
    val students = hub.users.count { it.role == UserRole.STUDENT }
    val shopAdmins = hub.users.count { it.role == UserRole.SHOP_ADMIN }

    HubScaffold(title = "Super Admin", snackbarHostState = snackbar, onLogout = onLogout) { padding ->
        AdminColumn(padding) {
            PageHeader("Platform overview", "Hi, ${user.name}")
            // Open reports isn't a tile: the Reported content button below already shows that count.
            StatGrid(listOf(
                Stat("$live", "Live places", Icons.Outlined.Storefront),
                Stat("$pending", "Awaiting approval", Icons.Outlined.HourglassEmpty),
                Stat("$students", "Students", Icons.Outlined.Person),
                Stat("$shopAdmins", "Shop admins", Icons.Outlined.Badge)
            ))
            Text("Manage", fontWeight = FontWeight.Bold, color = Ink, fontSize = 17.sp, modifier = Modifier.padding(top = 4.dp))
            NavTile(Icons.Outlined.Business, "Study places", "Approve, reject, disable listings", badge = pending.takeIf { it > 0 }?.toString(), onClick = onPlaces)
            NavTile(Icons.Outlined.School, "Student accounts", "Enable or disable students", onClick = onStudents)
            NavTile(Icons.Outlined.Storefront, "Shop accounts", "Create and manage Shop Admins", onClick = onShops)
            NavTile(Icons.Outlined.BarChart, "Business reports", "Income receipts, reservations, cancellations", onClick = onBusinessReports)
            NavTile(Icons.Outlined.AccountBalanceWallet, "Payments", "Verify GCash payments, payouts, settings", badge = hub.payments.count { it.status == "PENDING" }.takeIf { it > 0 }?.toString(), onClick = onPayments)
            NavTile(Icons.Outlined.Notifications, "Notifications", "Payments waiting for you", badge = unreadCount.takeIf { it > 0 }?.toString(), onClick = onNotifications)
            NavTile(Icons.Outlined.Flag, "Reported content", "Review reports from students", badge = openReports.takeIf { it > 0 }?.toString(), onClick = onReports)
        }
    }
}

@Composable
fun SuperPlacesScreen(
    places: List<StudyPlace>,
    users: List<UserAccount>,
    reviews: List<com.katuonta.app.data.Review>,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onStatus: (id: String, status: PlaceStatus, note: String) -> Unit,
    onRemove: (String) -> Unit,
    onDeleteReview: (String) -> Unit
) {
    val pendingCount = places.count { it.status == PlaceStatus.PENDING }
    val tabs = listOf(if (pendingCount > 0) "New ($pendingCount)" else "New", "Live", "Off", "All")
    var filter by rememberSaveable { mutableStateOf(if (pendingCount > 0) 0 else 1) }
    val shown = when (filter) {
        0 -> places.filter { it.status == PlaceStatus.PENDING }
        1 -> places.filter { it.status == PlaceStatus.APPROVED }
        2 -> places.filter { it.status == PlaceStatus.REJECTED || it.status == PlaceStatus.DISABLED }
        else -> places
    }.sortedBy { it.status != PlaceStatus.PENDING }

    HubScaffold(title = "Study places", snackbarHostState = snackbar, onBack = onBack) { padding ->
        AdminColumn(padding) {
            SegmentedToggle(tabs, tabs[filter]) { filter = tabs.indexOf(it) }
            if (shown.isEmpty()) {
                if (filter == 0) EmptyState(Icons.Rounded.TaskAlt, "No applications waiting", "New owner registrations appear here for review.")
                else EmptyState(Icons.Rounded.Business, "Nothing here", "No places match this filter.")
            }
            shown.forEach { place ->
                SectionCard("") {
                    PlaceHeader(place)
                    StatusPill(place.status)
                    if (place.contactEmail.isNotBlank()) InfoRow("Contact email", place.contactEmail)
                    if (place.contactPhone.isNotBlank()) InfoRow("Phone", place.contactPhone)
                    val admins = users.filter { it.role == UserRole.SHOP_ADMIN && it.studyPlaceId == place.id }
                    InfoRow("Admin login", admins.joinToString("\n") { it.email }.ifBlank { "None linked" })
                    place.registration?.let { ApplicationDetails(it, place.status) }
                    PlaceReviews(reviews.filter { it.studyPlaceId == place.id }, onDeleteReview)
                    if (place.latitude != null && place.longitude != null) {
                        Text("Map location", fontSize = 13.sp, color = MutedInk, fontWeight = FontWeight.SemiBold)
                        MapPreview(place.latitude, place.longitude, Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(14.dp)))
                        Text(coordinateLabel(place.latitude, place.longitude), fontSize = 12.sp, color = MutedInk)
                    } else if (place.status == PlaceStatus.PENDING) {
                        Text("No map pin: this place won't appear on the map.", fontSize = 13.sp, color = DangerInk)
                    }
                    when (place.status) {
                        PlaceStatus.PENDING -> ReviewActions(
                            hasPermitPhoto = place.registration?.permitPhoto != null,
                            hasPin = place.latitude != null,
                            onApprove = { onStatus(place.id, PlaceStatus.APPROVED, "") },
                            onReject = { reason -> onStatus(place.id, PlaceStatus.REJECTED, reason) }
                        )
                        PlaceStatus.APPROVED -> ActionRow {
                            SecondaryAction("Disable", tone = Tone.Warning) { onStatus(place.id, PlaceStatus.DISABLED, "") }
                            SecondaryAction("Remove listing", tone = Tone.Danger) { onRemove(place.id) }
                        }
                        PlaceStatus.REJECTED -> {
                            Text("Waiting for the owner to fix and resubmit.", fontSize = 13.sp, color = MutedInk)
                            ActionRow { SecondaryAction("Approve anyway", tone = Tone.Success) { onStatus(place.id, PlaceStatus.APPROVED, "") } }
                        }
                        PlaceStatus.DISABLED -> ActionRow {
                            SecondaryAction("Restore", tone = Tone.Success) { onStatus(place.id, PlaceStatus.APPROVED, "") }
                        }
                    }
                }
            }
        }
    }
}

/** What the owner submitted: contact, permit number and permit photo, plus the last review outcome. */
@Composable
private fun ApplicationDetails(reg: Registration, status: PlaceStatus) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(NeutralTint)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconText(Icons.Rounded.Description, "Owner application", Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, iconTint = BlueMid, modifier = Modifier.weight(1f))
            if (reg.resubmissions > 0) Pill("Resubmitted ×${reg.resubmissions}", Tone.Warning)
        }
        InfoRow("Owner", reg.ownerName)
        InfoRow("Mobile", reg.ownerMobile)
        InfoRow("Permit no.", reg.permitNumber)
        InfoRow("Submitted", reg.submittedAt)
        if (reg.permitPhoto != null) {
            LocalPhoto(
                reg.permitPhoto,
                "Business permit",
                Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .clip(RoundedCornerShape(12.dp)),
                contentScale = ContentScale.Fit
            )
        } else {
            Text("No permit photo uploaded.", fontSize = 13.sp, color = DangerInk)
        }
        if (status == PlaceStatus.REJECTED && reg.reviewNote.isNotBlank()) {
            Text("Rejected ${reg.reviewedAt}: ${reg.reviewNote}", fontSize = 13.sp, color = DangerInk)
        }
    }
}

/** Approve only after ticking the checks; rejecting asks for a reason the owner will read. */
@Composable
private fun ReviewActions(hasPermitPhoto: Boolean, hasPin: Boolean, onApprove: () -> Unit, onReject: (String) -> Unit) {
    val checks = listOf(
        "Permit photo is clear and readable",
        "Permit number matches the photo",
        "Business name and address match the permit",
        "Map pin is on the address"
    )
    var ticked by rememberSaveable { mutableStateOf(emptyList<Int>()) }
    var rejecting by rememberSaveable { mutableStateOf(false) }
    var reason by rememberSaveable { mutableStateOf("") }
    Text("Verification checklist", fontSize = 13.sp, color = MutedInk, fontWeight = FontWeight.SemiBold)
    checks.forEachIndexed { i, label ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable { ticked = if (i in ticked) ticked - i else ticked + i }
        ) {
            Checkbox(i in ticked, { ticked = if (i in ticked) ticked - i else ticked + i }, colors = CheckboxDefaults.colors(checkedColor = BlueMid))
            Text(label, fontSize = 14.sp, color = Ink)
        }
    }
    val allChecked = ticked.size == checks.size && hasPermitPhoto && hasPin
    if (!rejecting) {
        ActionRow {
            SecondaryAction(when { allChecked -> "Approve listing"; !hasPin -> "Needs a map pin"; !hasPermitPhoto -> "Needs a permit photo"; else -> "Approve (tick all checks)" }, tone = if (allChecked) Tone.Success else Tone.Neutral) {
                if (allChecked) onApprove()
            }
            SecondaryAction("Reject", tone = Tone.Danger) { rejecting = true }
        }
        return
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(DangerTint)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Why are you rejecting it?", fontWeight = FontWeight.Bold, color = DangerInk)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Permit photo unreadable", "Permit number doesn't match", "Map pin missing or wrong", "Incomplete address", "Duplicate listing").forEach { r ->
                Box(Modifier.clip(RoundedCornerShape(50)).clickable { reason = r }) { Pill(r, if (reason == r) Tone.Danger else Tone.Neutral) }
            }
        }
        HubField(reason, { reason = it }, "Reason (the owner will see this)")
        ActionRow {
            SecondaryAction("Reject application", tone = Tone.Danger) {
                if (reason.isNotBlank()) { onReject(reason); rejecting = false; reason = "" }
            }
            SecondaryAction("Cancel", tone = Tone.Neutral) { rejecting = false }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SuperAccountsScreen(
    hub: StudyHubState,
    shops: Boolean,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onEnabled: (String, Boolean) -> Unit,
    onCreateAdmin: (name: String, email: String, placeId: String) -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var placeId by rememberSaveable { mutableStateOf(hub.places.firstOrNull()?.id.orEmpty()) }
    val accounts = hub.users.filter { it.role == if (shops) UserRole.SHOP_ADMIN else UserRole.STUDENT }

    HubScaffold(title = if (shops) "Shop accounts" else "Student accounts", snackbarHostState = snackbar, onBack = onBack) { padding ->
        AdminColumn(padding) {
            if (shops) SectionCard("Create a Shop Admin") {
                Text("The account can only manage the study place you pick. A temporary password is emailed to them, and they must change it when they first sign in.", fontSize = 13.sp, color = MutedInk)
                HubField(name, { name = it }, "Name")
                HubField(email, { email = it }, "Email", keyboardType = KeyboardType.Email,
                    error = if (email.contains('@') && email.substringAfter('@').contains('.')) EmailRules.problem(email) else null)
                Text("Study place", fontSize = 13.sp, color = MutedInk, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    hub.places.forEach { place ->
                        FilterChip(
                            selected = placeId == place.id,
                            onClick = { placeId = place.id },
                            label = { Text(place.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BrandTint,
                                selectedLabelColor = BlueMid
                            )
                        )
                    }
                }
                PrimaryAction("Create Shop Admin", enabled = name.isNotBlank() && email.isNotBlank() && placeId.isNotBlank()) {
                    onCreateAdmin(name, email, placeId)
                }
            }
            Text(
                "${accounts.size} ${if (shops) "Shop Admins" else "students"}",
                fontWeight = FontWeight.Bold, color = Ink, fontSize = 17.sp, modifier = Modifier.padding(top = 4.dp)
            )
            if (accounts.isEmpty()) {
                EmptyState(if (shops) Icons.Rounded.Storefront else Icons.Rounded.School, "No accounts yet", if (shops) "Create a Shop Admin above." else "Students appear here once they sign up.")
            }
            accounts.forEach { account ->
                val shop = hub.places.find { it.id == account.studyPlaceId }?.name
                SectionCard(
                    account.name,
                    trailing = { if (account.enabled) Pill("Active", Tone.Success) else Pill("Disabled", Tone.Neutral) }
                ) {
                    Text(account.email, fontSize = 14.sp, color = MutedInk)
                    if (shops) InfoRow("Study place", shop ?: "None linked")
                    ActionRow {
                        if (account.enabled) {
                            SecondaryAction("Disable account", tone = Tone.Danger) { onEnabled(account.id, false) }
                        } else {
                            SecondaryAction("Enable account", tone = Tone.Success) { onEnabled(account.id, true) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SuperReportsScreen(
    reports: List<ContentReport>,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onResolve: (ContentReport) -> Unit
) {
    HubScaffold(title = "Reported content", snackbarHostState = snackbar, onBack = onBack) { padding ->
        AdminColumn(padding) {
            if (reports.isEmpty()) EmptyState(Icons.Rounded.Flag, "No reports", "Everything looks good.")
            reports.sortedBy { it.resolved }.forEach { report ->
                SectionCard(
                    "${report.targetType} report",
                    trailing = { if (report.resolved) Pill("Resolved", Tone.Success) else Pill("Open", Tone.Danger) }
                ) {
                    Text(report.reason, color = Ink, fontSize = 15.sp)
                    InfoRow("Reported by", report.reporterName)
                    InfoRow("Target", report.targetId)
                    if (!report.resolved) {
                        ActionRow { SecondaryAction("Mark resolved", tone = Tone.Success) { onResolve(report) } }
                    }
                }
            }
        }
    }
}

/** The place's reviews, collapsed by default; the Super Admin can remove any of them. */
@Composable
private fun PlaceReviews(reviews: List<com.katuonta.app.data.Review>, onDelete: (String) -> Unit) {
    if (reviews.isEmpty()) return
    var open by rememberSaveable(reviews.first().studyPlaceId) { mutableStateOf(false) }
    SecondaryAction(if (open) "Hide reviews" else "Reviews (${reviews.size})", modifier = Modifier.fillMaxWidth(), tone = Tone.Neutral) { open = !open }
    if (open) {
        reviews.forEach { review ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(NeutralTint)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("${review.studentName} · ${"★".repeat(review.rating)}", fontWeight = FontWeight.SemiBold, color = Ink, fontSize = 14.sp)
                if (review.comment.isNotBlank()) Text(review.comment, color = Ink, fontSize = 14.sp)
                review.shopReply?.let { Text("Shop reply: $it", color = MutedInk, fontSize = 13.sp) }
                SecondaryAction("Remove review", tone = Tone.Danger) { onDelete(review.id) }
            }
        }
    }
}
