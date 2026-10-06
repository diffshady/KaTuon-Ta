package com.katuonta.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.katuonta.app.ui.theme.BlueMid
import com.katuonta.app.ui.theme.BlueStart
import com.katuonta.app.ui.theme.GlowBlue
import com.katuonta.app.ui.theme.GlowPurple
import com.katuonta.app.ui.theme.PurpleEnd

@Composable
fun BrandBackdrop(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF4D7AFF),
                        Color(0xFF5B4CFF),
                        Color(0xFF6B4CFF),
                        Color(0xFF7C3AED),
                        Color(0xFF8B4CED)
                    )
                )
            )
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawCircle(GlowBlue, radius = w * 0.45f, center = Offset(w * 0.08f, h * 0.06f))
            drawCircle(GlowPurple, radius = w * 0.40f, center = Offset(w * 0.92f, h * 0.18f))
            drawCircle(Color(0x44FFFFFF), radius = w * 0.25f, center = Offset(w * 0.78f, h * 0.82f))
            drawCircle(Color(0x33FFFFFF), radius = w * 0.15f, center = Offset(w * 0.15f, h * 0.75f))
            drawCircle(Color(0x22FFFFFF), radius = w * 0.10f, center = Offset(w * 0.88f, h * 0.70f))
        }
    }
}

@Composable
fun SoftStudioBackdrop(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFFF8F7FF), Color(0xFFF0F4FF), Color(0xFFF5EBFF))
                )
            )
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(GlowBlue.copy(alpha = 0.4f), radius = size.width * 0.48f, center = Offset(size.width * -0.08f, size.height * 0.02f))
            drawCircle(GlowPurple.copy(alpha = 0.4f), radius = size.width * 0.42f, center = Offset(size.width * 1.08f, size.height * 0.16f))
            drawCircle(Color(0x226EA0FF), radius = size.width * 0.25f, center = Offset(size.width * 0.85f, size.height * 0.88f))
        }
    }
}

/** KaTuon Ta navy, shared by the in-app logo and the launcher icon (res/drawable/ic_launcher_background.xml). */
val BrandNavy = Color(0xFF1E3A8A)

/**
 * The KaTuon Ta logo: a white house outline with an open book inside, on a navy rounded square.
 * Same geometry as res/drawable/ic_launcher_foreground.xml, scaled from its 108-unit canvas.
 */
@Composable
fun StudyHubMark(size: Dp = 76.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .shadow(18.dp, RoundedCornerShape(size * 0.28f), ambientColor = Color(0x551E3A8A), spotColor = Color(0x771E3A8A))
            .clip(RoundedCornerShape(size * 0.28f))
            .background(BrandNavy)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            // The launcher art uses the centre 66 of 108 units; map that region onto the whole box.
            val unit = this.size.width / 62f
            fun p(x: Float, y: Float) = Offset((x - 23f) * unit, (y - 24f) * unit)

            val house = Path().apply {
                moveTo(p(30f, 52f).x, p(30f, 52f).y)
                lineTo(p(54f, 31f).x, p(54f, 31f).y)
                lineTo(p(78f, 52f).x, p(78f, 52f).y)
                moveTo(p(36f, 47f).x, p(36f, 47f).y)
                lineTo(p(36f, 78f).x, p(36f, 78f).y)
                lineTo(p(72f, 78f).x, p(72f, 78f).y)
                lineTo(p(72f, 47f).x, p(72f, 47f).y)
            }
            drawPath(
                house,
                Color.White,
                style = Stroke(width = 4.5f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            fun page(spineX: Float, outerX: Float) = Path().apply {
                val dir = if (outerX < spineX) -1f else 1f
                moveTo(p(spineX, 59.5f).x, p(spineX, 59.5f).y)
                cubicTo(
                    p(spineX + dir * 4.5f, 56.8f).x, p(spineX + dir * 4.5f, 56.8f).y,
                    p(outerX - dir * 3.5f, 56.6f).x, p(outerX - dir * 3.5f, 56.6f).y,
                    p(outerX, 57.6f).x, p(outerX, 57.6f).y
                )
                lineTo(p(outerX, 72.4f).x, p(outerX, 72.4f).y)
                cubicTo(
                    p(outerX - dir * 3.5f, 71.4f).x, p(outerX - dir * 3.5f, 71.4f).y,
                    p(spineX + dir * 4.5f, 71.6f).x, p(spineX + dir * 4.5f, 71.6f).y,
                    p(spineX, 74.4f).x, p(spineX, 74.4f).y
                )
                close()
            }
            drawPath(page(52.5f, 40f), Color.White)
            drawPath(page(55.5f, 68f), Color.White)
        }
    }
}

@Composable
fun AdminShieldIcon(modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.5f, h * 0.08f)
            lineTo(w * 0.88f, h * 0.24f)
            lineTo(w * 0.88f, h * 0.52f)
            quadraticTo(w * 0.88f, h * 0.82f, w * 0.5f, h * 0.94f)
            quadraticTo(w * 0.12f, h * 0.82f, w * 0.12f, h * 0.52f)
            lineTo(w * 0.12f, h * 0.24f)
            close()
        }
        drawPath(path, Color.White.copy(alpha = 0.9f), style = Stroke(width = 2.6f, cap = StrokeCap.Round))
        drawCircle(Color.White.copy(alpha = 0.9f), radius = w * 0.09f, center = Offset(w * 0.5f, h * 0.46f))
    }
}
