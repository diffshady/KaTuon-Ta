package com.katuonta.app.ui.auth

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import com.katuonta.app.ui.components.SectionCard

/** Shown right after signing in with a temporary password; the account can't be used until this is done. */
@Composable
fun ForceChangePasswordScreen(
    snackbar: SnackbarHostState,
    onSendCode: () -> Unit,
    onSubmit: (current: String, new: String, confirm: String, code: String) -> Unit,
    onLogout: () -> Unit
) {
    AuthFrame(
        title = "Choose a new password",
        subtitle = "You signed in with a temporary password. Set your own to continue.",
        snackbar = snackbar,
        onBack = onLogout
    ) {
        SectionCard(title = "") {
            PasswordChangeForm("Temporary password", onSendCode, onSubmit)
        }
    }
}
