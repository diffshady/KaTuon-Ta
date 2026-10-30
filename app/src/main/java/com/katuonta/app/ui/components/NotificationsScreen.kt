package com.katuonta.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Box
import com.katuonta.app.data.AppNotification
import com.katuonta.app.data.UserAccount
import com.katuonta.app.ui.theme.BlueMid
import com.katuonta.app.ui.theme.BrandTint
import com.katuonta.app.ui.theme.Ink
import com.katuonta.app.ui.theme.MutedInk

/** Alerts addressed to [user], newest first; unread ones (as they were when the screen opened) are highlighted. */
@Composable
fun NotificationsScreen(
    user: UserAccount,
    notifications: List<AppNotification>,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onOpened: () -> Unit
) {
    val mine = notifications.filter { it.isFor(user) }.asReversed()
    val unreadAtOpen = remember { mine.filter { user.id !in it.readBy }.map { it.id }.toSet() }
    LaunchedEffect(Unit) { onOpened() }
    HubScaffold(title = "Notifications", snackbarHostState = snackbar, onBack = onBack) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (mine.isEmpty()) {
                EmptyState(Icons.Outlined.NotificationsNone, "Nothing yet", "Payment updates and other alerts show up here.")
            }
            mine.forEach { n ->
                val unread = n.id in unreadAtOpen
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (unread) BrandTint else androidx.compose.ui.graphics.Color.White)
                        .padding(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        Modifier
                            .padding(top = 6.dp, end = 10.dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (unread) BlueMid else androidx.compose.ui.graphics.Color.Transparent)
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(n.title, fontWeight = FontWeight.Bold, color = Ink, fontSize = 15.sp)
                        Text(n.body, color = Ink, fontSize = 14.sp, lineHeight = 20.sp)
                        Text(n.at, color = MutedInk, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
