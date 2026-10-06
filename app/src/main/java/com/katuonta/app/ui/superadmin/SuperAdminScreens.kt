package com.katuonta.app.ui.superadmin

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
import com.katuonta.app.ui.components.StatTile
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
    onAccounts: () -> Unit,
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
            RoleCaption(user.role, null)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile("$live", "Live places", Modifier.weight(1f), Tone.Success)
                StatTile("$pending", "Awaiting approval", Modifier.weight(1f), if (pending > 0) Tone.Warning else Tone.Brand)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile("$students", "Students", Modifier.weight(1f))
                StatTile("$shopAdmins", "Shop admins", Modifier.weight(1f))
                StatTile("$openReports", "Open reports", Modifier.weight(1f), if (openReports > 0) Tone.Danger else Tone.Brand)
            }
            Text("Manage", fontWeight = FontWeight.Bold, color = Ink, fontSize = 17.sp, modifier = Modifier.padding(top = 4.dp))
            NavTile("🏢", "Study places", "Approve, reject, disable listings", badge = pending.takeIf { it > 0 }?.toString(), onClick = onPlaces)
            NavTile("👥", "Accounts", "Users and Shop Admin access", onClick = onAccounts)
            NavTile("🚩", "Reported content", "Review reports from students", badge = openReports.takeIf { it > 0 }?.toString(), onClick = onReports)
        }
    }
}

@Composable
fun SuperPlacesScreen(
    places: List<StudyPlace>,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onStatus: (String, PlaceStatus) -> Unit,
    onRemove: (String) -> Unit
) {
    var filter by rememberSaveable { mutableStateOf("All") }
    val shown = when (filter) {
        "Pending" -> places.filter { it.status == PlaceStatus.PENDING }
        "Live" -> places.filter { it.status == PlaceStatus.APPROVED }
        "Off" -> places.filter { it.status == PlaceStatus.REJECTED || it.status == PlaceStatus.DISABLED }
        else -> places
    }.sortedBy { it.status != PlaceStatus.PENDING }

    HubScaffold(title = "Study places", snackbarHostState = snackbar, onBack = onBack) { padding ->
        AdminColumn(padding) {
            SegmentedToggle(listOf("All", "Pending", "Live", "Off"), filter) { filter = it }
            if (shown.isEmpty()) EmptyState("🏢", "Nothing here", "No places match this filter.")
            shown.forEach { place ->
                SectionCard("") {
                    PlaceHeader(place)
                    StatusPill(place.status)
                    ActionRow {
                        when (place.status) {
                            PlaceStatus.PENDING -> {
                                SecondaryAction("Approve", tone = Tone.Success) { onStatus(place.id, PlaceStatus.APPROVED) }
                                SecondaryAction("Reject", tone = Tone.Danger) { onStatus(place.id, PlaceStatus.REJECTED) }
                            }
                            PlaceStatus.APPROVED -> {
                                SecondaryAction("Disable", tone = Tone.Warning) { onStatus(place.id, PlaceStatus.DISABLED) }
                                SecondaryAction("Remove listing", tone = Tone.Danger) { onRemove(place.id) }
                            }
                            PlaceStatus.DISABLED, PlaceStatus.REJECTED -> {
                                SecondaryAction("Restore", tone = Tone.Success) { onStatus(place.id, PlaceStatus.APPROVED) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SuperAccountsScreen(
    hub: StudyHubState,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onEnabled: (String, Boolean) -> Unit,
    onCreateAdmin: (String, String, String, String) -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("shop123") }
    var placeId by rememberSaveable { mutableStateOf(hub.places.firstOrNull()?.id.orEmpty()) }

    HubScaffold(title = "Accounts", snackbarHostState = snackbar, onBack = onBack) { padding ->
        AdminColumn(padding) {
            SectionCard("Create a Shop Admin") {
                Text("The account can only manage the study place you pick.", fontSize = 13.sp, color = MutedInk)
                HubField(name, { name = it }, "Name")
                HubField(email, { email = it }, "Email", keyboardType = KeyboardType.Email,
                    error = if (email.contains('@') && email.substringAfter('@').contains('.')) EmailRules.problem(email) else null)
                HubField(password, { password = it }, "Password", password = true)
                Text("Study place", fontSize = 13.sp, color = MutedInk, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    hub.places.forEach { place ->
                        FilterChip(
                            selected = placeId == place.id,
                            onClick = { placeId = place.id },
                            label = { Text("${place.logoEmoji} ${place.name}") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BrandTint,
                                selectedLabelColor = BlueMid
                            )
                        )
                    }
                }
                PrimaryAction("Create Shop Admin", enabled = name.isNotBlank() && email.isNotBlank() && placeId.isNotBlank()) {
                    onCreateAdmin(name, email, password, placeId)
                }
            }
            Text("All accounts", fontWeight = FontWeight.Bold, color = Ink, fontSize = 17.sp, modifier = Modifier.padding(top = 4.dp))
            hub.users.forEach { account ->
                val shop = hub.places.find { it.id == account.studyPlaceId }?.name
                SectionCard(
                    account.name,
                    trailing = { if (account.enabled) Pill("Active", Tone.Success) else Pill("Disabled", Tone.Neutral) }
                ) {
                    Text(account.email, fontSize = 14.sp, color = MutedInk)
                    RoleCaption(account.role, shop)
                    if (account.role != UserRole.SUPER_ADMIN) {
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
            if (reports.isEmpty()) EmptyState("🚩", "No reports", "Everything looks good.")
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
