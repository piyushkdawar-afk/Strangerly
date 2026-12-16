package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.AVATAR_CATALOG
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.MagentaPink

@Composable
fun StrangerlyLogo(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val strokeWidth = w * 0.11f

        val gradient = Brush.linearGradient(
            colors = listOf(ElectricViolet, MagentaPink),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        )

        // Left interconnected conversation bubble
        val leftCenter = Offset(w * 0.39f, h * 0.43f)
        val radius = w * 0.27f
        drawArc(
            brush = gradient,
            startAngle = 140f,
            sweepAngle = 295f,
            useCenter = false,
            topLeft = Offset(leftCenter.x - radius, leftCenter.y - radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )
        // Left bubble tail
        val leftTail = Path().apply {
            moveTo(w * 0.18f, h * 0.60f)
            lineTo(w * 0.12f, h * 0.77f)
            lineTo(w * 0.31f, h * 0.69f)
        }
        drawPath(
            path = leftTail,
            brush = gradient,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )

        // Right interconnected conversation bubble
        val rightCenter = Offset(w * 0.62f, h * 0.56f)
        drawArc(
            brush = gradient,
            startAngle = -40f,
            sweepAngle = 295f,
            useCenter = false,
            topLeft = Offset(rightCenter.x - radius, rightCenter.y - radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )
        // Right bubble tail
        val rightTail = Path().apply {
            moveTo(w * 0.82f, h * 0.74f)
            lineTo(w * 0.89f, h * 0.88f)
            lineTo(w * 0.70f, h * 0.82f)
        }
        drawPath(
            path = rightTail,
            brush = gradient,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )
    }
}

@Composable
fun AnonymousAvatar(
    avatarId: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    showRing: Boolean = false
) {
    val option = AVATAR_CATALOG.firstOrNull { it.id == avatarId } ?: AVATAR_CATALOG.first()
    val c1 = Color(option.primaryHex)
    val c2 = Color(option.secondaryHex)

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(c1.copy(alpha = 0.25f), c2.copy(alpha = 0.35f))))
            .then(
                if (showRing) Modifier.border(2.dp, Brush.linearGradient(listOf(c1, c2)), CircleShape)
                else Modifier.border(1.dp, c1.copy(alpha = 0.45f), CircleShape)
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.72f)) {
            val w = this.size.width
            val h = this.size.height
            val grad = Brush.linearGradient(listOf(c1, c2))

            when (option.id) {
                "fox" -> {
                    val ears = Path().apply {
                        moveTo(w * 0.18f, h * 0.48f)
                        lineTo(w * 0.26f, h * 0.14f)
                        lineTo(w * 0.44f, h * 0.34f)
                        lineTo(w * 0.56f, h * 0.34f)
                        lineTo(w * 0.74f, h * 0.14f)
                        lineTo(w * 0.82f, h * 0.48f)
                        lineTo(w * 0.50f, h * 0.84f)
                        close()
                    }
                    drawPath(ears, brush = grad)
                    drawCircle(Color.White, radius = w * 0.06f, center = Offset(w * 0.38f, h * 0.50f))
                    drawCircle(Color.White, radius = w * 0.06f, center = Offset(w * 0.62f, h * 0.50f))
                }
                "panda" -> {
                    drawCircle(grad, radius = w * 0.13f, center = Offset(w * 0.24f, h * 0.26f))
                    drawCircle(grad, radius = w * 0.13f, center = Offset(w * 0.76f, h * 0.26f))
                    drawCircle(Color.White.copy(alpha = 0.92f), radius = w * 0.34f, center = Offset(w * 0.5f, h * 0.55f))
                    drawCircle(c1, radius = w * 0.09f, center = Offset(w * 0.37f, h * 0.51f))
                    drawCircle(c1, radius = w * 0.09f, center = Offset(w * 0.63f, h * 0.51f))
                    drawCircle(Color.White, radius = w * 0.03f, center = Offset(w * 0.37f, h * 0.50f))
                    drawCircle(Color.White, radius = w * 0.03f, center = Offset(w * 0.63f, h * 0.50f))
                }
                "cat" -> {
                    val head = Path().apply {
                        moveTo(w * 0.20f, h * 0.22f)
                        lineTo(w * 0.40f, h * 0.35f)
                        lineTo(w * 0.60f, h * 0.35f)
                        lineTo(w * 0.80f, h * 0.22f)
                        lineTo(w * 0.84f, h * 0.66f)
                        lineTo(w * 0.50f, h * 0.84f)
                        lineTo(w * 0.16f, h * 0.66f)
                        close()
                    }
                    drawPath(head, brush = grad)
                    drawCircle(Color.White, radius = w * 0.055f, center = Offset(w * 0.37f, h * 0.54f))
                    drawCircle(Color.White, radius = w * 0.055f, center = Offset(w * 0.63f, h * 0.54f))
                }
                "astronaut" -> {
                    drawCircle(grad, radius = w * 0.36f, center = Offset(w * 0.5f, h * 0.5f))
                    drawRoundRect(
                        color = Color(0xFF0B0B12),
                        topLeft = Offset(w * 0.23f, h * 0.34f),
                        size = Size(w * 0.54f, h * 0.32f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.14f, w * 0.14f)
                    )
                    drawCircle(c2, radius = w * 0.045f, center = Offset(w * 0.39f, h * 0.50f))
                    drawCircle(c2, radius = w * 0.045f, center = Offset(w * 0.61f, h * 0.50f))
                }
                "owl" -> {
                    drawCircle(grad, radius = w * 0.34f, center = Offset(w * 0.5f, h * 0.54f))
                    drawCircle(Color.White, radius = w * 0.12f, center = Offset(w * 0.36f, h * 0.48f))
                    drawCircle(Color.White, radius = w * 0.12f, center = Offset(w * 0.64f, h * 0.48f))
                    drawCircle(Color(0xFF0B0B12), radius = w * 0.05f, center = Offset(w * 0.36f, h * 0.48f))
                    drawCircle(Color(0xFF0B0B12), radius = w * 0.05f, center = Offset(w * 0.64f, h * 0.48f))
                }
                "rabbit" -> {
                    drawOval(grad, topLeft = Offset(w * 0.26f, h * 0.08f), size = Size(w * 0.16f, h * 0.42f))
                    drawOval(grad, topLeft = Offset(w * 0.58f, h * 0.08f), size = Size(w * 0.16f, h * 0.42f))
                    drawCircle(grad, radius = w * 0.30f, center = Offset(w * 0.5f, h * 0.64f))
                    drawCircle(Color.White, radius = w * 0.05f, center = Offset(w * 0.40f, h * 0.61f))
                    drawCircle(Color.White, radius = w * 0.05f, center = Offset(w * 0.60f, h * 0.61f))
                }
                else -> {
                    drawCircle(grad, radius = w * 0.35f, center = Offset(w * 0.5f, h * 0.52f))
                    drawCircle(Color.White.copy(alpha = 0.9f), radius = w * 0.06f, center = Offset(w * 0.38f, h * 0.48f))
                    drawCircle(Color.White.copy(alpha = 0.9f), radius = w * 0.06f, center = Offset(w * 0.62f, h * 0.48f))
                    drawArc(
                        color = Color.White.copy(alpha = 0.85f),
                        startAngle = 20f,
                        sweepAngle = 140f,
                        useCenter = false,
                        topLeft = Offset(w * 0.34f, h * 0.50f),
                        size = Size(w * 0.32f, h * 0.20f),
                        style = Stroke(width = w * 0.06f, cap = StrokeCap.Round)
                    )
                }
            }
        }
    }
}

@Composable
fun GlowingMatchButton(
    label: String,
    isSearching: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val ring1Scale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.38f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring1Scale"
    )
    val ring1Alpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring1Alpha"
    )
    val ring2Scale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, delayMillis = 550, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring2Scale"
    )
    val ring2Alpha by infiniteTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, delayMillis = 550, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring2Alpha"
    )

    Box(
        modifier = modifier.size(220.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(164.dp)
                .scale(ring1Scale)
                .clip(CircleShape)
                .border(2.dp, ElectricViolet.copy(alpha = ring1Alpha), CircleShape)
        )
        Box(
            modifier = Modifier
                .size(164.dp)
                .scale(ring2Scale)
                .clip(CircleShape)
                .border(2.dp, MagentaPink.copy(alpha = ring2Alpha), CircleShape)
        )

        Box(
            modifier = Modifier
                .size(164.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(ElectricViolet, MagentaPink)
                    )
                )
                .clickable(role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(34.dp)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
fun VoiceWaveformBar(
    isPlaying: Boolean,
    barColor: Color,
    modifier: Modifier = Modifier
) {
    val heights = listOf(0.35f, 0.7f, 0.5f, 0.9f, 0.65f, 1.0f, 0.45f, 0.8f, 0.6f, 0.95f, 0.5f, 0.4f)
    val transition = rememberInfiniteTransition(label = "wave")
    val animFactor by transition.animateFloat(
        initialValue = 0.6f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(420, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "waveFactor"
    )

    Row(
        modifier = modifier.height(26.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        heights.forEachIndexed { idx, base ->
            val factor = if (isPlaying) {
                if (idx % 2 == 0) animFactor else (1.5f - animFactor).coerceIn(0.4f, 1f)
            } else 1f
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((22f * base * factor).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(barColor)
            )
        }
    }
}
