package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.TrackCategory
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.CyberAmberContainer
import com.example.ui.theme.CyberBg
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberCyanContainer
import com.example.ui.theme.CyberEmerald
import com.example.ui.theme.CyberEmeraldContainer
import com.example.ui.theme.CyberIce
import com.example.ui.theme.CyberIceContainer
import com.example.ui.theme.CyberMagenta
import com.example.ui.theme.CyberRed
import com.example.ui.theme.CyberRedContainer
import com.example.ui.theme.CyberSurfaceVariant
import com.example.ui.theme.CyberTextMuted
import java.io.File
import java.util.Locale
import kotlin.math.sin

@Composable
fun StationLogoEmblem(
    customLogoPath: String?,
    isPlaying: Boolean,
    isSpeaking: Boolean,
    size: Dp = 208.dp,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "logo_glow")
    val pulse by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isSpeaking) 520 else 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )
    val sweepAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "sweep",
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = this.size.minDimension / 2f
            val activeAlpha = if (isPlaying || isSpeaking) 0.25f + (pulse * 0.45f) else 0.22f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        (if (isSpeaking) CyberMagenta else CyberCyan).copy(alpha = activeAlpha),
                        Color.Transparent,
                    ),
                    radius = radius,
                ),
                radius = radius,
            )

            // Outer cyber ring
            val ringRadius = radius - 10.dp.toPx()
            drawCircle(
                color = CyberSurfaceVariant,
                radius = ringRadius,
                style = Stroke(width = 3.dp.toPx()),
            )
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(CyberCyan, CyberMagenta, CyberAmber, CyberCyan),
                ),
                startAngle = if (isPlaying || isSpeaking) sweepAngle else -90f,
                sweepAngle = if (isPlaying || isSpeaking) 240f else 120f,
                useCenter = false,
                topLeft = Offset(center.x - ringRadius, center.y - ringRadius),
                size = androidx.compose.ui.geometry.Size(ringRadius * 2f, ringRadius * 2f),
                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
            )
        }

        val innerSize = size - 26.dp
        Box(
            modifier = Modifier
                .size(innerSize)
                .clip(CircleShape)
                .background(CyberBg)
                .border(
                    width = 1.5.dp,
                    brush = Brush.linearGradient(
                        listOf(CyberCyan.copy(alpha = 0.7f), CyberMagenta.copy(alpha = 0.7f)),
                    ),
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            val customFile = customLogoPath?.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }
            if (customFile != null) {
                AsyncImage(
                    model = customFile,
                    contentDescription = stringResource(R.string.logo_content_description),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Image(
                    painter = painterResource(R.drawable.img_cyberpanther_logo),
                    contentDescription = stringResource(R.string.logo_content_description),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
fun LiveEqualizerBars(
    isActive: Boolean,
    barColor: Color = CyberCyan,
    secondaryColor: Color = CyberMagenta,
    barCount: Int = 18,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "eq")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "eq_phase",
    )

    Canvas(modifier = modifier) {
        val spacing = 4.dp.toPx()
        val totalSpacing = spacing * (barCount - 1)
        val barWidth = ((size.width - totalSpacing) / barCount).coerceAtLeast(2f)
        val centerY = size.height / 2f

        for (i in 0 until barCount) {
            val x = i * (barWidth + spacing) + barWidth / 2f
            val wave = if (isActive) {
                val n = 0.25f + 0.75f * ((sin(phase + i * 0.65f) + 1f) / 2f) *
                    (0.55f + 0.45f * ((sin(phase * 1.6f - i * 0.35f) + 1f) / 2f))
                n.coerceIn(0.16f, 1f)
            } else {
                0.15f + 0.08f * ((sin(i * 0.9f) + 1f) / 2f)
            }
            val halfH = (size.height * wave) / 2f
            val t = i.toFloat() / (barCount - 1).coerceAtLeast(1)
            val color = if (t < 0.5f) barColor else secondaryColor
            drawLine(
                color = color.copy(alpha = if (isActive) 0.95f else 0.35f),
                start = Offset(x, centerY - halfH),
                end = Offset(x, centerY + halfH),
                strokeWidth = barWidth,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
fun OnAirBadge(isPlaying: Boolean, modifier: Modifier = Modifier) {
    val bg = if (isPlaying) CyberRedContainer else CyberSurfaceVariant
    val fg = if (isPlaying) CyberRed else CyberTextMuted
    Surface(
        color = bg,
        shape = RoundedCornerShape(50),
        border = androidx.compose.foundation.BorderStroke(1.dp, fg.copy(alpha = 0.5f)),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(fg),
            )
            Text(
                text = if (isPlaying) "ON AIR" else "BEREIT",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = fg,
            )
        }
    }
}

@Composable
fun AdFreeBadge(modifier: Modifier = Modifier) {
    Surface(
        color = CyberEmeraldContainer,
        shape = RoundedCornerShape(50),
        border = androidx.compose.foundation.BorderStroke(1.dp, CyberEmerald.copy(alpha = 0.45f)),
        modifier = modifier,
    ) {
        Text(
            text = "0% WERBUNG",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = CyberEmerald,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun CategoryPill(
    category: TrackCategory,
    customLabel: String? = null,
    isActive: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val (bg, fg) = when {
        !isActive -> CyberSurfaceVariant to CyberTextMuted
        category == TrackCategory.NEW_YEAR_EXCLUSIVE -> CyberAmberContainer to CyberAmber
        category == TrackCategory.CHRISTMAS -> CyberIceContainer to CyberIce
        else -> CyberCyanContainer to CyberCyan
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(50),
        border = androidx.compose.foundation.BorderStroke(1.dp, fg.copy(alpha = 0.4f)),
        modifier = modifier,
    ) {
        Text(
            text = customLabel ?: category.shortBadge,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = fg,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
        )
    }
}

fun formatDurationMs(ms: Int): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.US, "%d:%02d", minutes, seconds)
}
