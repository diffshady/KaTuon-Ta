package com.katuonta.app.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.katuonta.app.data.EmailRules
import com.katuonta.app.ui.components.HubField
import com.katuonta.app.ui.components.PrimaryAction
import com.katuonta.app.ui.components.SectionCard
import com.katuonta.app.ui.components.SegmentedToggle
import com.katuonta.app.ui.components.SoftStudioBackdrop
import com.katuonta.app.ui.components.StudyHubMark
import com.katuonta.app.ui.components.hubFieldColors
import com.katuonta.app.ui.theme.BlueMid
import com.katuonta.app.ui.theme.Ink
import com.katuonta.app.ui.theme.MutedInk
import kotlinx.coroutines.launch

/** Shared frame for the sign-in and register screens: backdrop, back link, logo and heading. */
@Composable
private fun AuthFrame(
    title: String,
    subtitle: String,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(Modifier.fillMaxSize()) {
        SoftStudioBackdrop()
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.fillMaxWidth()) {
                TextButton(onClick = onBack) { Text("‹ Back", color = BlueMid, fontWeight = FontWeight.SemiBold) }
            }
            Spacer(Modifier.height(8.dp))
            StudyHubMark(60.dp)
            Spacer(Modifier.height(18.dp))
            Text(title, color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp)
            Spacer(Modifier.height(6.dp))
            Text(subtitle, color = MutedInk, fontSize = 15.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(24.dp))
            content()
            Spacer(Modifier.height(16.dp))
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp))
    }
}

@Composable
private fun AuthSwitch(prompt: String, action: String, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
        Text(prompt, color = MutedInk, fontSize = 14.sp)
        TextButton(onClick = onClick) {
            Text(action, color = BlueMid, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        }
    }
}

@Composable
fun LoginScreen(
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onSubmit: (String, String) -> Unit,
    onRegister: () -> Unit,
    admin: Boolean = false
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var showPassword by rememberSaveable { mutableStateOf(false) }
    val submit = { onSubmit(email, password) }

    AuthFrame(
        title = if (admin) "Admin sign in" else "Welcome back",
        subtitle = if (admin) "Manage your study place or the platform." else "Sign in to find and book your next study spot.",
        snackbar = snackbar,
        onBack = onBack
    ) {
        SectionCard(title = "") {
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = hubFieldColors(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Password") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = hubFieldColors(),
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    TextButton(onClick = { showPassword = !showPassword }) {
                        Text(if (showPassword) "Hide" else "Show", color = BlueMid, fontSize = 13.sp)
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(2.dp))
            PrimaryAction("Sign in", onClick = submit)
        }
        AuthSwitch(
            prompt = if (admin) "Own a study place?" else "New to KaTuon Ta?",
            action = if (admin) "Register it" else "Create an account",
            onClick = onRegister
        )
    }
}

/** Only flag the email once a domain has been typed, so the field doesn't nag on every keystroke. */
private fun emailHint(email: String): String? =
    if (email.contains('@') && email.substringAfter('@').contains('.')) EmailRules.problem(email) else null

@Composable
fun RegisterScreen(
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onStudent: (String, String, String) -> Unit,
    onShop: (String, String, String, String, String, String) -> Unit,
    initialAsShop: Boolean = false
) {
    var asShop by rememberSaveable { mutableStateOf(initialAsShop) }
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var placeName by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf("Coffee Shop") }
    var address by rememberSaveable { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val passwordsMatch = {
        (password == confirmPassword).also { ok ->
            if (!ok) scope.launch { snackbar.showSnackbar("Passwords do not match.") }
        }
    }

    AuthFrame(
        title = "Create account",
        subtitle = if (asShop) "List your study place on KaTuon Ta." else "Join to book quiet spots and leave reviews.",
        snackbar = snackbar,
        onBack = onBack
    ) {
        SegmentedToggle(
            options = listOf("Student", "Store Owner"),
            selected = if (asShop) "Store Owner" else "Student",
            onSelect = { asShop = it == "Store Owner" }
        )
        Spacer(Modifier.height(16.dp))
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SectionCard("Your account") {
                HubField(name, { name = it }, if (asShop) "Owner name" else "Full name")
                HubField(email, { email = it }, "Email", keyboardType = KeyboardType.Email, error = emailHint(email))
                HubField(password, { password = it }, "Password (min 6 characters)", password = true)
                HubField(confirmPassword, { confirmPassword = it }, "Confirm password", password = true)
            }
            if (asShop) {
                SectionCard("Your establishment") {
                    Text(
                        "Your Shop Admin account is linked to this study place only. A Super Admin must approve the listing before students can see it.",
                        fontSize = 13.sp,
                        color = MutedInk,
                        lineHeight = 18.sp
                    )
                    HubField(placeName, { placeName = it }, "Study place name")
                    HubField(type, { type = it }, "Type (cafe, library, coworking)")
                    HubField(address, { address = it }, "Address")
                }
                PrimaryAction("Submit listing") {
                    if (passwordsMatch()) onShop(name, email, password, placeName, type, address)
                }
            } else {
                PrimaryAction("Create student account") {
                    if (passwordsMatch()) onStudent(name, email, password)
                }
            }
        }
        AuthSwitch(prompt = "Already have an account?", action = "Sign in", onClick = onBack)
    }
}
