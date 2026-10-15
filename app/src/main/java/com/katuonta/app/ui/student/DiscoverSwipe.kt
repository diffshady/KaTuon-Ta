package com.katuonta.app.ui.student

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.vector.ImageVector
import com.katuonta.app.ui.components.IconBadge
import com.katuonta.app.ui.components.IconText
import com.katuonta.app.ui.components.icon
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.katuonta.app.data.NoiseLevel
import com.katuonta.app.data.StudyPlace
import com.katuonta.app.ui.components.BrandGradient
import com.katuonta.app.ui.components.LocalPhoto
import com.katuonta.app.ui.components.distanceLabel
import com.katuonta.app.ui.theme.BlueMid
import com.katuonta.app.ui.theme.BrandTint
import com.katuonta.app.ui.theme.DangerInk
import com.katuonta.app.ui.theme.Ink
import com.katuonta.app.ui.theme.MutedInk
import kotlinx.coroutines.launch
import kotlin.math.abs

private val SaveGreen = Color(0xFF1F9D63)

/**
 * One place at a time, dating-app style: drag right (or tap the heart) to save it to favourites, left (or the X) to
 * skip, tap the card for details. The deck restarts whenever the filters change.
 */
@Composable
fun SwipeDeck(
    places: List<StudyPlace>,
    ratings: Map<String, Double?>,
    distances: Map<String, Double?>,
    favoriteIds: Set<String>,
    onSave: (String) -> Unit,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var index by rememberSaveable(places.map { it.id }) { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    var cardWidth by remember { mutableIntStateOf(1) }
    val offsetX = remember(index) { Animatable(0f) }
    val offsetY = remember(index) { Animatable(0f) }
    val current = places.getOrNull(index)
    val threshold = cardWidth * 0.3f

    fun fling(right: Boolean) {
        val place = current ?: return
        scope.launch {
            offsetX.animateTo(if (right) cardWidth * 1.6f else -cardWidth * 1.6f, tween(260))
            if (right && place.id !in favoriteIds) onSave(place.id)
            index++
        }
    }

    Column(modifier.padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (current == null) {
            DeckFinished(places.isEmpty()) { index = 0 }
            return@Column
        }
        Text(
            "${index + 1} of ${places.size} · swipe right to save",
            color = MutedInk, fontSize = 13.sp, fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(bottom = 10.dp)
        )
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .onSizeChanged { cardWidth = it.width.coerceAtLeast(1) },
            contentAlignment = Alignment.Center
        ) {
            places.getOrNull(index + 1)?.let { next ->
                SwipeCard(
                    next, ratings[next.id], distances[next.id], next.id in favoriteIds,
                    Modifier.graphicsLayer { scaleX = 0.93f; scaleY = 0.93f; translationY = 28.dp.toPx(); alpha = 0.7f }
                )
            }
            key(current.id) {
                SwipeCard(
                    current, ratings[current.id], distances[current.id], current.id in favoriteIds,
                    Modifier
                        .graphicsLayer {
                            translationX = offsetX.value
                            translationY = offsetY.value
                            rotationZ = offsetX.value / 45f
                        }
                        .pointerInput(current.id) {
                            detectDragGestures(
                                onDragEnd = {
                                    if (abs(offsetX.value) > threshold) fling(offsetX.value > 0)
                                    else scope.launch {
                                        launch { offsetX.animateTo(0f, spring()) }
                                        offsetY.animateTo(0f, spring())
                                    }
                                },
                                onDragCancel = { scope.launch { offsetX.animateTo(0f); offsetY.animateTo(0f) } },
                                onDrag = { change, drag ->
                                    change.consume()
                                    scope.launch {
                                        offsetX.snapTo(offsetX.value + drag.x)
                                        offsetY.snapTo(offsetY.value + drag.y * 0.4f)
                                    }
                                }
                            )
                        },
                    stampProgress = offsetX.value / threshold,
                    onClick = { onOpen(current.id) }
                )
            }
        }
        Row(
            Modifier.padding(vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(22.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RoundAction(Icons.Rounded.Close, "Skip", DangerInk, 60) { fling(false) }
            RoundAction(Icons.Rounded.Info, "Details", BlueMid, 48) { onOpen(current.id) }
            RoundAction(Icons.Rounded.Favorite, "Save", SaveGreen, 60) { fling(true) }
        }
    }
}

@Composable
private fun SwipeCard(
    place: StudyPlace,
    rating: Double?,
    distanceKm: Double?,
    saved: Boolean,
    modifier: Modifier = Modifier,
    stampProgress: Float = 0f,
    onClick: (() -> Unit)? = null
) {
    Box(
        modifier
            .fillMaxSize()
            .shadow(18.dp, RoundedCornerShape(30.dp), ambientColor = Color(0x22000000), spotColor = Color(0x33000000))
            .clip(RoundedCornerShape(30.dp))
            .background(Color.White)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Column(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(BrandGradient),
                contentAlignment = Alignment.Center
            ) {
                val photo = place.coverPhoto ?: place.logoPhoto
                if (photo != null) LocalPhoto(photo, "${place.name} photo", Modifier.fillMaxSize())
                else Icon(place.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(96.dp))
                if (saved) {
                    Text(
                        "Saved", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(14.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.35f))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(place.name, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Ink, letterSpacing = (-0.3).sp)
                Text("${place.type} · ${place.neighborhood}", fontSize = 14.sp, color = MutedInk, fontWeight = FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Tag(rating?.let { String.format("%.1f", it) } ?: "New", Color(0xFFFFF4D6), Color(0xFFB36B00), if (rating != null) Icons.Rounded.Star else null)
                    distanceKm?.let { Tag(distanceLabel(it), BrandTint, BlueMid, Icons.Rounded.Place) }
                    if (place.wifi) Tag("Wi-Fi", BrandTint, BlueMid)
                }
                Text(vibe(place), fontSize = 15.sp, color = Ink, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 4.dp))
            }
        }
        if (stampProgress > 0.05f) Stamp("SAVE", SaveGreen, -14f, stampProgress, Modifier.align(Alignment.TopStart))
        if (stampProgress < -0.05f) Stamp("SKIP", DangerInk, 14f, -stampProgress, Modifier.align(Alignment.TopEnd))
    }
}

/** A playful one-liner from the place's noise level and perks. */
private fun vibe(place: StudyPlace): String = when (place.noiseLevel) {
    NoiseLevel.QUIET -> "Shh… pure deep-focus energy."
    NoiseLevel.MODERATE -> "A gentle buzz to keep you going."
    NoiseLevel.LIVELY -> "Chatty vibes, great for group study."
} + if (place.airConditioning == true) " Cool and comfy, too." else ""

@Composable
private fun Tag(text: String, background: Color, color: Color, icon: ImageVector? = null) {
    val pill = Modifier
        .clip(CircleShape)
        .background(background)
        .padding(horizontal = 10.dp, vertical = 4.dp)
    if (icon != null) IconText(icon, text, color, fontSize = 12.sp, iconTint = if (icon == Icons.Rounded.Star) Color(0xFFF2A516) else color, modifier = pill)
    else Text(text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = color, modifier = pill)
}

@Composable
private fun Stamp(text: String, color: Color, angle: Float, progress: Float, modifier: Modifier) {
    Text(
        text, color = color, fontSize = 28.sp, fontWeight = FontWeight.Black,
        modifier = modifier
            .padding(24.dp)
            .graphicsLayer { alpha = progress.coerceIn(0f, 1f) }
            .rotate(angle)
            .border(3.dp, color, RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 4.dp)
    )
}

@Composable
private fun RoundAction(icon: ImageVector, description: String, tint: Color, size: Int, onClick: () -> Unit) {
    Box(
        Modifier
            .size(size.dp)
            .shadow(10.dp, CircleShape, ambientColor = Color(0x22000000), spotColor = Color(0x33000000))
            .clip(CircleShape)
            .background(Color.White)
            .clickable(onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size((size * 0.45f).dp))
    }
}

@Composable
private fun DeckFinished(empty: Boolean, onRestart: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 60.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        IconBadge(if (empty) Icons.Rounded.SearchOff else Icons.Rounded.CheckCircle, 88)
        Text(
            if (empty) "No spots match these filters" else "You've seen every spot!",
            fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Ink, textAlign = TextAlign.Center
        )
        Text(
            if (empty) "Try another category or a wider distance." else "Places you saved are waiting under Saved.",
            fontSize = 14.sp, color = MutedInk, textAlign = TextAlign.Center
        )
        if (!empty) {
            Spacer(Modifier.height(6.dp))
            Text(
                "Shuffle again", color = Color.White, fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(BrandGradient)
                    .clickable(onClick = onRestart)
                    .padding(horizontal = 24.dp, vertical = 12.dp)
            )
        }
    }
}
