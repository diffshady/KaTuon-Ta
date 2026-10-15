package com.katuonta.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BakeryDining
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Icecream
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.RamenDining
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.RoomService
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.katuonta.app.data.MenuItem
import com.katuonta.app.data.PlaceService
import com.katuonta.app.data.StudyPlace
import com.katuonta.app.ui.theme.BlueMid
import com.katuonta.app.ui.theme.BlueStart
import com.katuonta.app.ui.theme.PurpleEnd

/** Icon for a kind of place: café, library, coworking, study hub. */
fun placeIcon(type: String): ImageVector = with(type.lowercase()) {
    when {
        contains("coffee") || contains("cafe") || contains("café") -> Icons.Rounded.LocalCafe
        contains("library") -> Icons.Rounded.LocalLibrary
        contains("cowork") || contains("work space") || contains("workspace") -> Icons.Rounded.Work
        contains("study") || contains("academy") || contains("school") -> Icons.Rounded.School
        else -> Icons.Rounded.Storefront
    }
}

val StudyPlace.icon: ImageVector get() = placeIcon(type)

/** Icon guessed from a service's name; a bell for anything unrecognised. */
fun serviceIcon(name: String): ImageVector = with(name.lowercase()) {
    when {
        contains("print") || contains("scan") -> Icons.Rounded.Print
        contains("charg") || contains("outlet") || contains("power") -> Icons.Rounded.BatteryChargingFull
        contains("locker") -> Icons.Rounded.Lock
        contains("meeting") || contains("room") || contains("projector") || contains("pod") -> Icons.Rounded.MeetingRoom
        contains("headphone") -> Icons.Rounded.Headphones
        contains("coffee") || contains("snack") || contains("refill") -> Icons.Rounded.LocalCafe
        contains("computer") -> Icons.Rounded.Computer
        contains("kid") || contains("child") -> Icons.Rounded.ChildCare
        contains("wi-fi") || contains("wifi") || contains("internet") -> Icons.Rounded.Wifi
        contains("help") || contains("desk") || contains("librarian") -> Icons.Rounded.SupportAgent
        else -> Icons.Rounded.RoomService
    }
}

val PlaceService.icon: ImageVector get() = serviceIcon(name)

/** Icon for a menu item from its category and name. */
fun menuIcon(item: MenuItem): ImageVector = with("${item.category} ${item.name}".lowercase()) {
    when {
        contains("coffee") || contains("latte") || contains("americano") || contains("espresso") || contains("matcha") -> Icons.Rounded.LocalCafe
        contains("drink") || contains("tea") || contains("juice") || contains("shake") -> Icons.Rounded.LocalDrink
        contains("bread") || contains("pastr") || contains("cake") || contains("croissant") || contains("bake") -> Icons.Rounded.BakeryDining
        contains("dessert") || contains("ice cream") -> Icons.Rounded.Icecream
        contains("rice") || contains("meal") || contains("noodle") || contains("pasta") -> Icons.Rounded.RamenDining
        else -> Icons.Rounded.Restaurant
    }
}

/**
 * Square tile with a tinted gradient and an icon, or the uploaded [photo] when there is one.
 * Used for place logos, menu items, services, and dashboard tiles.
 */
@Composable
fun IconBadge(icon: ImageVector, size: Int = 52, photo: String? = null, tint: Color = BlueMid) {
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(RoundedCornerShape((size * 0.3f).dp))
            .background(Brush.linearGradient(listOf(BlueStart.copy(alpha = 0.18f), PurpleEnd.copy(alpha = 0.18f)))),
        contentAlignment = Alignment.Center
    ) {
        if (photo != null) LocalPhoto(photo, null, Modifier.fillMaxSize())
        else Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size((size * 0.5f).dp))
    }
}

/** [rating] filled stars out of five, for reviews. */
@Composable
fun StarRow(rating: Int, size: Int = 16, tint: Color = Color(0xFFF2A516)) {
    Row {
        (1..5).forEach { star ->
            Icon(
                if (star <= rating) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                contentDescription = null,
                tint = if (star <= rating) tint else tint.copy(alpha = 0.4f),
                modifier = Modifier.size(size.dp)
            )
        }
    }
}

/** A small icon followed by text, for inline facts like distance or rating. */
@Composable
fun IconText(
    icon: ImageVector,
    text: String,
    color: Color,
    fontSize: TextUnit = 13.sp,
    fontWeight: FontWeight = FontWeight.SemiBold,
    iconTint: Color = color,
    modifier: Modifier = Modifier
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size((fontSize.value + 3).dp))
        Spacer(Modifier.width(4.dp))
        Text(text, color = color, fontSize = fontSize, fontWeight = fontWeight, modifier = Modifier.weight(1f, fill = false))
    }
}
