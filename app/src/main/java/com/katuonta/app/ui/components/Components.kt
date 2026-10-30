package com.katuonta.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.katuonta.app.data.PlaceStatus
import com.katuonta.app.data.ReservationStatus
import com.katuonta.app.data.StudyPlace
import com.katuonta.app.data.UserRole
import com.katuonta.app.ui.theme.BlueMid
import com.katuonta.app.ui.theme.BlueStart
import com.katuonta.app.ui.theme.BrandTint
import com.katuonta.app.ui.theme.CardWhite
import com.katuonta.app.ui.theme.DangerInk
import com.katuonta.app.ui.theme.DangerTint
import com.katuonta.app.ui.theme.Hairline
import com.katuonta.app.ui.theme.Ink
import com.katuonta.app.ui.theme.MutedInk
import com.katuonta.app.ui.theme.NeutralTint
import com.katuonta.app.ui.theme.PurpleEnd
import com.katuonta.app.ui.theme.SuccessInk
import com.katuonta.app.ui.theme.SuccessTint
import com.katuonta.app.ui.theme.WarningInk
import com.katuonta.app.ui.theme.WarningTint

/** Colour pairing used by pills, tiles and secondary buttons. */
enum class Tone(val ink: Color, val tint: Color) {
    Brand(BlueMid, BrandTint),
    Success(SuccessInk, SuccessTint),
    Warning(WarningInk, WarningTint),
    Danger(DangerInk, DangerTint),
    Neutral(MutedInk, NeutralTint)
}

val BrandGradient = Brush.horizontalGradient(listOf(BlueStart, BlueMid, PurpleEnd))

/** Default content padding for scrolling screens inside [HubScaffold]. */
val ScreenPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HubScaffold(
    title: String,
    snackbarHostState: SnackbarHostState,
    onBack: (() -> Unit)? = null,
    onLogout: (() -> Unit)? = null,
    floating: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit
) {
    Box(Modifier.fillMaxSize()) {
        SoftStudioBackdrop()
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            title,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = Ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        if (onBack != null) {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Ink)
                            }
                        }
                    },
                    actions = {
                        if (onLogout != null) {
                            TextButton(onClick = onLogout) {
                                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = MutedInk, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Log out", color = MutedInk)
                            }
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color.Transparent
                    )
                )
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = floating,
            content = content
        )
    }
}

/** Large title block for the top of dashboards and hub screens. */
@Composable
fun PageHeader(title: String, subtitle: String? = null) {
    Column(Modifier.padding(bottom = 4.dp)) {
        Text(title, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Ink, letterSpacing = (-0.5).sp, lineHeight = 34.sp)
        if (subtitle != null) {
            Text(subtitle, fontSize = 15.sp, color = MutedInk, lineHeight = 21.sp, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
fun SectionCard(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier
            .fillMaxWidth()
            .shadow(10.dp, RoundedCornerShape(24.dp), ambientColor = Color(0x0F1B1D3A), spotColor = Color(0x1A1B1D3A))
            .clip(RoundedCornerShape(24.dp))
            .background(CardWhite)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (title.isNotBlank() || trailing != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = Ink,
                    modifier = Modifier.weight(1f)
                )
                trailing?.invoke(this)
            }
        }
        content()
    }
}

@Composable
fun HubField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1,
    password: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    error: String? = null
) {
    var reveal by rememberSaveable { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        modifier = modifier.fillMaxWidth(),
        singleLine = singleLine || password,
        minLines = minLines,
        shape = RoundedCornerShape(16.dp),
        visualTransformation = if (password && !reveal) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (password) KeyboardType.Password else keyboardType,
            autoCorrectEnabled = !password
        ),
        trailingIcon = if (password) {
            {
                TextButton(onClick = { reveal = !reveal }) {
                    Text(if (reveal) "Hide" else "Show", color = BlueMid, fontSize = 13.sp)
                }
            }
        } else null,
        colors = hubFieldColors()
    )
}

@Composable
fun hubFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = BlueMid,
    focusedLabelColor = BlueMid,
    cursorColor = BlueMid,
    unfocusedBorderColor = Hairline,
    focusedContainerColor = CardWhite,
    unfocusedContainerColor = CardWhite
)

/** Gradient call-to-action button. */
@Composable
fun PrimaryAction(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f)
            .clip(RoundedCornerShape(18.dp))
            .background(BrandGradient)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 15.dp, horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

/** Compact tinted button for row actions (accept, delete, save…). */
@Composable
fun SecondaryAction(
    text: String,
    modifier: Modifier = Modifier,
    tone: Tone = Tone.Brand,
    onClick: () -> Unit
) {
    Box(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(tone.tint)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = tone.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

/** Row of [SecondaryAction]s that wraps on narrow screens. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActionRow(content: @Composable () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) { content() }
}

@Composable
fun Pill(text: String, tone: Tone = Tone.Brand) {
    Text(
        text,
        modifier = Modifier
            .clip(CircleShape)
            .background(tone.tint)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = tone.ink,
        // Pills never wrap; long text ends in "…" instead of breaking letter by letter.
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
fun StatusPill(status: PlaceStatus) {
    when (status) {
        PlaceStatus.PENDING -> Pill("Pending approval", Tone.Warning)
        PlaceStatus.APPROVED -> Pill("Live", Tone.Success)
        PlaceStatus.REJECTED -> Pill("Rejected", Tone.Danger)
        PlaceStatus.DISABLED -> Pill("Disabled", Tone.Neutral)
    }
}

@Composable
fun ReservationPill(status: ReservationStatus) {
    when (status) {
        ReservationStatus.PENDING -> Pill("Awaiting approval", Tone.Warning)
        ReservationStatus.ACCEPTED -> Pill("Approved", Tone.Success)
        ReservationStatus.REJECTED -> Pill("Rejected", Tone.Danger)
        ReservationStatus.COMPLETED -> Pill("Completed", Tone.Brand)
        ReservationStatus.CANCELLED -> Pill("Cancelled", Tone.Neutral)
    }
}

/** Tappable dashboard row: icon, title, supporting text, optional count badge and a chevron. */
@Composable
fun NavTile(icon: ImageVector, title: String, subtitle: String, badge: String? = null, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .shadow(8.dp, RoundedCornerShape(22.dp), ambientColor = Color(0x0F1B1D3A), spotColor = Color(0x161B1D3A))
            .clip(RoundedCornerShape(22.dp))
            .background(CardWhite)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon, 46)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = Ink)
            Text(subtitle, fontSize = 13.sp, color = MutedInk, lineHeight = 18.sp)
        }
        if (badge != null) {
            Text(
                badge,
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(BrandGradient)
                    .padding(horizontal = 9.dp, vertical = 3.dp)
            )
            Spacer(Modifier.width(8.dp))
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MutedInk)
    }
}

/** One number on a dashboard: value, short label and an outlined icon. */
data class Stat(val value: String, val label: String, val icon: ImageVector)

/**
 * Dashboard numbers in an even two-column grid. Tiles in a row share the same height, labels stay on one line,
 * and an odd last tile spans the full width so rows never look lopsided.
 */
@Composable
fun StatGrid(stats: List<Stat>) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        stats.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { StatCard(it, Modifier.weight(1f).fillMaxHeight()) }
            }
        }
    }
}

@Composable
private fun StatCard(stat: Stat, modifier: Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(CardWhite)
            .border(1.dp, Hairline, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(BrandTint),
            contentAlignment = Alignment.Center
        ) {
            // One calm colour for every stat: the label says what it is, colour doesn't need to.
            Icon(stat.icon, contentDescription = null, tint = BlueMid, modifier = Modifier.size(19.dp))
        }
        Column {
            Text(stat.value, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Ink, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            Text(stat.label, fontSize = 13.sp, color = MutedInk, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit, supporting: String? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, color = Ink, fontWeight = FontWeight.Medium)
            if (supporting != null) Text(supporting, fontSize = 13.sp, color = MutedInk)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = BlueMid, checkedThumbColor = Color.White)
        )
    }
}

/** Pill-shaped single-choice selector. */
@Composable
fun SegmentedToggle(
    options: List<String>,
    selected: String,
    icons: Map<String, ImageVector> = emptyMap(),
    onSelect: (String) -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(NeutralTint)
            .padding(4.dp)
    ) {
        options.forEach { option ->
            val active = option == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .then(if (active) Modifier.background(BrandGradient) else Modifier)
                    .clickable { onSelect(option) }
                    .padding(vertical = 10.dp, horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    icons[option]?.let {
                        Icon(it, contentDescription = null, tint = if (active) Color.White else MutedInk, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        option,
                        color = if (active) Color.White else MutedInk,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        fontSize = if (options.size > 2) 13.sp else 14.sp,
                        // Tabs never wrap onto a second line.
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/** Label / value line used for details like hours and facilities. */
@Composable
fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Text(label, color = MutedInk, fontSize = 14.sp, modifier = Modifier.width(110.dp))
        Text(value, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
    }
}

@Composable
fun HubDivider(modifier: Modifier = Modifier, vertical: Dp = 4.dp) {
    Box(
        modifier
            .padding(vertical = vertical)
            .fillMaxWidth()
            .height(1.dp)
            .background(Hairline)
    )
}

@Composable
fun EmptyState(icon: ImageVector, title: String, subtitle: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        IconBadge(icon, 72)
        Spacer(Modifier.size(14.dp))
        Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Ink)
        Text(subtitle, color = MutedInk, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AmenityChips(items: List<String>) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { Pill(it, Tone.Brand) }
    }
}

@Composable
fun PlaceHeader(place: StudyPlace) {
    Row(verticalAlignment = Alignment.Top) {
        IconBadge(place.icon, 52, place.logoPhoto)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(place.name, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Ink, lineHeight = 22.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(place.type, fontSize = 13.sp, color = MutedInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
            // The address already includes the area, so it isn't repeated next to the type.
            Text(place.address, fontSize = 13.sp, color = MutedInk, lineHeight = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun RoleCaption(role: UserRole, shopName: String?) {
    val text = when (role) {
        UserRole.STUDENT -> "Student"
        UserRole.SHOP_ADMIN -> "Shop Admin · ${shopName ?: "unassigned"}"
        UserRole.SUPER_ADMIN -> "Super Admin"
    }
    Pill(text, Tone.Brand)
}
