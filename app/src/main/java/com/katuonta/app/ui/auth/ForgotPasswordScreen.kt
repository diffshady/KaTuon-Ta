package com.katuonta.app.ui.auth

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import com.katuonta.app.ui.components.HubField
import com.katuonta.app.ui.components.PrimaryAction
import com.katuonta.app.ui.components.SectionCard

/** Asks for the account email and sends Firebase's reset link. Same for students and shop admins. */
@Composable
fun ForgotPasswordScreen(snackbar: SnackbarHostState, onBack: () -> Unit, onSubmit: (String) -> Unit) {
    var email by rememberSaveable { mutableStateOf("") }
    AuthFrame(
        title = "Forgot password?",
        subtitle = "Enter your email and we'll send you a link to choose a new password.",
        snackbar = snackbar,
        onBack = onBack
    ) {
        SectionCard(title = "") {
            HubField(email, { email = it }, "Email", keyboardType = KeyboardType.Email)
            PrimaryAction("Send reset link", enabled = email.isNotBlank()) { onSubmit(email) }
        }
    }
}
