package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.ExecutionMode
import com.example.data.TxStatus
import com.example.ui.theme.LocalRechargeColors
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun FintechBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit,
) {
    val ext = LocalRechargeColors.current
    val bgBrush = if (ext.isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF040814),
                Color(0xFF081228),
                Color(0xFF050A17),
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFFF3F7FC),
                Color(0xFFE9F2FF),
                Color(0xFFF6F9FE),
            )
        )
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgBrush)
    ) {
        content()
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    accentBorder: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val ext = LocalRechargeColors.current
    val shape = RoundedCornerShape(22.dp)
    val borderBrush = if (accentBorder) {
        Brush.linearGradient(
            colors = listOf(ext.cyanAccent.copy(alpha = 0.65f), ext.blueAccent.copy(alpha = 0.35f))
        )
    } else {
        Brush.linearGradient(
            colors = listOf(ext.glassBorder, Color.White.copy(alpha = if (ext.isDark) 0.08f else 0.6f))
        )
    }
    val fillBrush = Brush.linearGradient(
        colors = listOf(
            ext.glassSurfaceElevated,
            ext.glassSurface,
        )
    )

    val clickableMod = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier
    }

    Column(
        modifier = modifier
            .clip(shape)
            .background(fillBrush)
            .border(BorderStroke(1.dp, borderBrush), shape)
            .then(clickableMod)
            .padding(16.dp),
        content = content,
    )
}

@Composable
fun DemoModeBanner(
    sandboxMode: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val ext = LocalRechargeColors.current
    val color = if (sandboxMode) ext.warning else ext.success
    val bg = if (sandboxMode) ext.warningBg else ext.successBg
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = bg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.4f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = if (sandboxMode) Icons.Rounded.Science else Icons.Rounded.VerifiedUser,
                contentDescription = if (sandboxMode) "Demo Sandbox Mode" else "Live Verified Mode",
                tint = color,
                modifier = Modifier.size(18.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (sandboxMode) "DEMO SANDBOX MODE" else "LIVE BACKEND MODE",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = color,
                )
                Text(
                    text = if (sandboxMode) {
                        "Simulated provider & test wallet. No real carrier recharge or money settlement."
                    } else {
                        "Connected to verified backend & live provider gateway."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                )
            }
        }
    }
}

@Composable
fun StatusBadge(status: TxStatus, modifier: Modifier = Modifier) {
    val ext = LocalRechargeColors.current
    val (fg, bg) = when (status) {
        TxStatus.SUCCESS -> ext.success to ext.successBg
        TxStatus.PENDING, TxStatus.INITIATED -> ext.warning to ext.warningBg
        TxStatus.FAILED -> ext.errorAccent to ext.errorBg
        TxStatus.REVERSED -> ext.reversed to ext.reversedBg
    }
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.45f)),
    ) {
        Text(
            text = status.label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun ModePill(mode: ExecutionMode, modifier: Modifier = Modifier) {
    val ext = LocalRechargeColors.current
    val fg = if (mode == ExecutionMode.DEMO_SANDBOX) ext.warning else ext.success
    val bg = if (mode == ExecutionMode.DEMO_SANDBOX) ext.warningBg else ext.successBg
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(50),
    ) {
        Text(
            text = mode.label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
fun AnimatedLightningLogo(
    size: Dp = 96.dp,
    modifier: Modifier = Modifier,
) {
    val ext = LocalRechargeColors.current
    val transition = rememberInfiniteTransition(label = "lightning_pulse")
    val pulse by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )
    val glowAlpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "glow",
    )

    val cyan = ext.cyanAccent
    val blue = ext.blueAccent

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val radius = this.size.minDimension / 2f

            // Outer glowing energy halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(cyan.copy(alpha = glowAlpha * 0.45f), Color.Transparent),
                    center = center,
                    radius = radius * pulse,
                ),
                radius = radius * pulse,
                center = center,
            )

            // Faceted Hexagon Crest
            val hexPath = Path()
            val hexRadius = radius * 0.78f
            for (i in 0 until 6) {
                val angle = Math.toRadians((60.0 * i) - 90.0)
                val x = center.x + (hexRadius * cos(angle)).toFloat()
                val y = center.y + (hexRadius * sin(angle)).toFloat()
                if (i == 0) hexPath.moveTo(x, y) else hexPath.lineTo(x, y)
            }
            hexPath.close()

            drawPath(
                path = hexPath,
                brush = Brush.linearGradient(listOf(cyan, blue)),
                style = Stroke(width = radius * 0.08f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )

            // Lightning Bolt
            val w = this.size.width
            val h = this.size.height
            val bolt = Path().apply {
                moveTo(w * 0.56f, h * 0.22f)
                lineTo(w * 0.35f, h * 0.53f)
                lineTo(w * 0.50f, h * 0.53f)
                lineTo(w * 0.44f, h * 0.78f)
                lineTo(w * 0.66f, h * 0.46f)
                lineTo(w * 0.51f, h * 0.46f)
                close()
            }
            drawPath(
                path = bolt,
                brush = Brush.linearGradient(listOf(cyan, Color.White, blue)),
            )
        }
    }
}

@Composable
fun ShimmerSkeletonCard(modifier: Modifier = Modifier) {
    val ext = LocalRechargeColors.current
    val transition = rememberInfiniteTransition(label = "skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.65f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "skeleton_alpha",
    )
    val blockColor = ext.cyanAccent.copy(alpha = alpha * 0.25f)
    GlassCard(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(blockColor)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.55f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(blockColor)
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.8f)
                        .height(11.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(blockColor)
                )
            }
        }
    }
}
