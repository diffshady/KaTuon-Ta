package com.katuonta.app.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.katuonta.app.ui.theme.BlueMid
import com.katuonta.app.ui.theme.BrandTint
import com.katuonta.app.ui.theme.Ink

/** Strip shown to students whose email isn't verified yet. */
@Composable
fun VerifyEmailBanner(onResend: () -> Unit, onVerified: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(BrandTint)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text("Verify your email to book and pay", fontWeight = FontWeight.Bold, color = Ink, fontSize = 14.sp)
        Text("We sent a link to your email. Open it, then tap \"I've verified\".", color = Ink, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onResend) { Text("Resend email", color = BlueMid) }
            TextButton(onClick = onVerified) { Text("I've verified", color = BlueMid) }
        }
    }
}
