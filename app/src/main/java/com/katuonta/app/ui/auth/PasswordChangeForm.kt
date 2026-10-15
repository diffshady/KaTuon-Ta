package com.katuonta.app.ui.auth

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.sp
import com.katuonta.app.ui.components.HubField
import com.katuonta.app.ui.components.PrimaryAction
import com.katuonta.app.ui.theme.BlueMid
import com.katuonta.app.ui.theme.MutedInk

/**
 * Current password, new password twice and the 6-digit code that was emailed.
 * Used for the forced change after a temp password and for later changes.
 */
@Composable
fun ColumnScope.PasswordChangeForm(
    currentLabel: String,
    onSendCode: () -> Unit,
    onSubmit: (current: String, new: String, confirm: String, code: String) -> Unit
) {
    var current by rememberSaveable { mutableStateOf("") }
    var new by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }

    HubField(current, { current = it }, currentLabel, password = true)
    HubField(new, { new = it }, "New password (at least 8 characters)", password = true)
    HubField(confirm, { confirm = it }, "Confirm new password", password = true)
    Text("For your security we email you a 6-digit code. It expires in 10 minutes.", fontSize = 13.sp, color = MutedInk)
    TextButton(onClick = onSendCode) { Text("Email me a code", color = BlueMid) }
    HubField(code, { code = it.filter(Char::isDigit).take(6) }, "6-digit code", keyboardType = KeyboardType.Number)
    PrimaryAction("Update password", enabled = code.length == 6) { onSubmit(current, new, confirm, code) }
}
