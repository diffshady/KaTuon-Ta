package com.katuonta.app.ui.auth

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import com.katuonta.app.ui.components.IconText
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.katuonta.app.data.OwnerApplication
import com.katuonta.app.data.OwnerApplication.Field
import com.katuonta.app.ui.components.BrandGradient
import com.katuonta.app.ui.components.HubField
import com.katuonta.app.ui.components.InfoRow
import com.katuonta.app.ui.components.LocalPhoto
import com.katuonta.app.ui.components.LocationField
import com.katuonta.app.ui.components.MapPreview
import com.katuonta.app.ui.components.PrimaryAction
import com.katuonta.app.ui.components.SecondaryAction
import com.katuonta.app.ui.components.SectionCard
import com.katuonta.app.ui.components.Tone
import com.katuonta.app.ui.components.rememberPhotoPicker
import com.katuonta.app.ui.theme.BlueMid
import com.katuonta.app.ui.theme.BrandTint
import com.katuonta.app.ui.theme.DangerInk
import com.katuonta.app.ui.theme.Hairline
import com.katuonta.app.ui.theme.Ink
import com.katuonta.app.ui.theme.MutedInk
import com.katuonta.app.ui.theme.NeutralTint

private val PLACE_TYPES = listOf("Coffee Shop", "Study Hub", "Library", "Coworking Space")
private val STEPS = listOf("Account", "Business", "Verification", "Review")

/**
 * Store-owner sign-up in four steps. Each step checks its own fields (shown under each field) before
 * moving on, and the last step shows everything for one final look before submitting for Super Admin review.
 */
@Composable
internal fun OwnerRegistration(takenEmails: List<String>, onSubmit: (OwnerApplication) -> Unit) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    var showErrors by rememberSaveable { mutableStateOf(false) }
    var ownerName by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var mobile by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf("") }
    var placeName by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf("") }
    var address by rememberSaveable { mutableStateOf("") }
    var neighborhood by rememberSaveable { mutableStateOf("") }
    var latitude by rememberSaveable { mutableStateOf<Double?>(null) }
    var longitude by rememberSaveable { mutableStateOf<Double?>(null) }
    var permit by rememberSaveable { mutableStateOf("") }
    var permitPhoto by rememberSaveable { mutableStateOf<String?>(null) }
    var agreed by rememberSaveable { mutableStateOf(false) }
    val pickPermit = rememberPhotoPicker { permitPhoto = it }

    val app = OwnerApplication(ownerName, email, mobile, password, confirm, placeName, type, address, neighborhood, latitude, longitude, permit, permitPhoto, agreed)
    val problems = when (step) {
        0 -> app.accountProblems(takenEmails)
        1 -> app.businessProblems()
        2 -> app.verificationProblems()
        else -> emptyList()
    }
    fun err(field: Field) = if (showErrors) problems.firstOrNull { it.first == field }?.second else null
    val next = {
        if (problems.isEmpty()) { step++; showErrors = false } else showErrors = true
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        StepBar(step)
        when (step) {
            0 -> SectionCard("1 · Owner account") {
                HubField(ownerName, { ownerName = it }, "Owner full name", error = err(Field.OWNER))
                HubField(email, { email = it }, "Email", keyboardType = KeyboardType.Email, error = err(Field.EMAIL) ?: emailHint(email))
                HubField(mobile, { mobile = it.filter(Char::isDigit).take(11) }, "Mobile number (09XXXXXXXXX)", keyboardType = KeyboardType.Phone, error = err(Field.MOBILE))
                HubField(password, { password = it }, "Password (8+ characters, with a number)", password = true, error = err(Field.PASSWORD))
                HubField(confirm, { confirm = it }, "Confirm password", password = true, error = err(Field.CONFIRM))
            }
            1 -> SectionCard("2 · Your study hub") {
                HubField(placeName, { placeName = it }, "Study hub name", error = err(Field.PLACE))
                Text("Type of place", fontSize = 13.sp, color = MutedInk, fontWeight = FontWeight.SemiBold)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PLACE_TYPES.forEach { t -> Choice(t, type == t) { type = t } }
                }
                err(Field.TYPE)?.let { ErrorText(it) }
                HubField(address, { address = it }, "Street address", error = err(Field.ADDRESS))
                HubField(neighborhood, { neighborhood = it }, "Barangay / area (optional)")
                LocationField(latitude, longitude, { lat, lng -> latitude = lat; longitude = lng }, error = err(Field.LOCATION))
            }
            2 -> SectionCard("3 · Business verification") {
                Text(
                    "A Super Admin checks your permit before your listing goes live. Use a clear, readable photo.",
                    fontSize = 13.sp,
                    color = MutedInk
                )
                HubField(permit, { permit = it }, "Business permit or DTI/SEC number", error = err(Field.PERMIT))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 10f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(BrandTint)
                        .then(if (err(Field.PERMIT_PHOTO) != null) Modifier.border(1.5.dp, DangerInk, RoundedCornerShape(16.dp)) else Modifier)
                        .clickable(onClick = pickPermit),
                    contentAlignment = Alignment.Center
                ) {
                    permitPhoto?.let { LocalPhoto(it, "Business permit", Modifier.fillMaxSize()) }
                        ?: IconText(Icons.Rounded.AddAPhoto, "Tap to add a photo of your permit", MutedInk, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
                err(Field.PERMIT_PHOTO)?.let { ErrorText(it) }
                if (permitPhoto != null) SecondaryAction("Change photo", onClick = pickPermit)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { agreed = !agreed }) {
                    Checkbox(agreed, { agreed = it }, colors = CheckboxDefaults.colors(checkedColor = BlueMid))
                    Text("I confirm these details are true and agree to KaTuon Ta's listing terms.", fontSize = 13.sp, color = Ink)
                }
                err(Field.AGREE)?.let { ErrorText(it) }
            }
            else -> {
                SectionCard("Owner") {
                    InfoRow("Name", ownerName.trim())
                    InfoRow("Email", email.trim().lowercase())
                    InfoRow("Mobile", mobile)
                    EditLink { step = 0 }
                }
                SectionCard("Study hub") {
                    InfoRow("Name", placeName.trim())
                    InfoRow("Type", type)
                    InfoRow("Address", address.trim())
                    if (neighborhood.isNotBlank()) InfoRow("Area", neighborhood.trim())
                    if (latitude != null && longitude != null) MapPreview(latitude!!, longitude!!, Modifier.fillMaxWidth().height(140.dp).clip(RoundedCornerShape(12.dp)))
                    EditLink { step = 1 }
                }
                SectionCard("Verification") {
                    InfoRow("Permit no.", permit.trim().uppercase())
                    permitPhoto?.let {
                        LocalPhoto(it, "Business permit", Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(12.dp)))
                    }
                    EditLink { step = 2 }
                }
                Text(
                    "After you submit, you can sign in and set up your hours, services and menu while a Super Admin reviews your application.",
                    fontSize = 13.sp,
                    color = MutedInk
                )
            }
        }
        if (showErrors && problems.isNotEmpty()) {
            Text("Fix the highlighted fields to continue.", color = DangerInk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (step > 0) SecondaryAction("Back", tone = Tone.Neutral) { step--; showErrors = false }
            Box(Modifier.weight(1f)) {
                if (step < STEPS.lastIndex) PrimaryAction("Continue", onClick = next)
                else PrimaryAction("Submit application") { onSubmit(app) }
            }
        }
    }
}

@Composable
private fun StepBar(step: Int) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        STEPS.forEachIndexed { i, label ->
            Column(Modifier.weight(1f)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape)
                        .then(if (i <= step) Modifier.background(BrandGradient) else Modifier.background(Hairline))
                )
                Text(
                    label,
                    fontSize = 11.sp,
                    color = if (i <= step) Ink else MutedInk,
                    fontWeight = if (i == step) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        color = if (selected) Color.White else Ink,
        fontSize = 13.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        modifier = Modifier
            .clip(CircleShape)
            .then(if (selected) Modifier.background(BrandGradient) else Modifier.background(NeutralTint))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}

@Composable
private fun ErrorText(text: String) {
    Text(text, color = DangerInk, fontSize = 12.sp)
}

@Composable
private fun EditLink(onClick: () -> Unit) {
    Text(
        "Edit",
        color = BlueMid,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
    )
}
