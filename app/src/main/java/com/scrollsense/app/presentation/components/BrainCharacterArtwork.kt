package com.scrollsense.app.presentation.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Original minimalist brain character artwork for ScrollSense.
 */
@Composable
fun BrainCharacterArtwork(
    modifier: Modifier = Modifier,
    size: Dp = 136.dp,
) {
    val primary = MaterialTheme.colorScheme.primary
    val container = MaterialTheme.colorScheme.primaryContainer
    val onSurface = MaterialTheme.colorScheme.onSurface

    val infiniteTransition = rememberInfiniteTransition(label = "brain_breath")
    val breathScale by infiniteTransition.animateFloat(
        initialValue = 0.97f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2_400),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "brain_scale",
    )

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val r = (this.size.minDimension * 0.36f) * breathScale
        val strokeWidth = 3.dp.toPx()

        // Calm aura ring
        drawCircle(
            color = container.copy(alpha = 0.45f),
            radius = r * 1.28f,
            center = Offset(cx, cy),
        )

        // Brain silhouette: two gentle lobes + lower stem
        val brainWidth = r * 1.85f
        val brainHeight = r * 1.48f
        val bodyTopLeft = Offset(cx - brainWidth / 2f, cy - brainHeight / 2f)

        drawRoundRect(
            color = container,
            topLeft = bodyTopLeft,
            size = Size(brainWidth, brainHeight),
            cornerRadius = CornerRadius(r * 0.72f, r * 0.72f),
        )
        drawRoundRect(
            color = primary,
            topLeft = bodyTopLeft,
            size = Size(brainWidth, brainHeight),
            cornerRadius = CornerRadius(r * 0.72f, r * 0.72f),
            style = Stroke(width = strokeWidth, join = StrokeJoin.Round),
        )

        // Central cerebral divide
        drawLine(
            color = primary,
            start = Offset(cx, cy - brainHeight * 0.44f),
            end = Offset(cx, cy - brainHeight * 0.14f),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
        )

        // Left & right minimalist sulci curves
        val leftFold = Path().apply {
            moveTo(cx - r * 0.62f, cy - r * 0.24f)
            quadraticTo(cx - r * 0.34f, cy - r * 0.40f, cx - r * 0.20f, cy - r * 0.22f)
        }
        val rightFold = Path().apply {
            moveTo(cx + r * 0.20f, cy - r * 0.22f)
            quadraticTo(cx + r * 0.34f, cy - r * 0.40f, cx + r * 0.62f, cy - r * 0.24f)
        }
        drawPath(
            path = leftFold,
            color = primary,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
        )
        drawPath(
            path = rightFold,
            color = primary,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
        )

        // Calm eyes
        val eyeY = cy + r * 0.06f
        val eyeRadius = r * 0.09f
        drawCircle(
            color = onSurface,
            radius = eyeRadius,
            center = Offset(cx - r * 0.32f, eyeY),
        )
        drawCircle(
            color = onSurface,
            radius = eyeRadius,
            center = Offset(cx + r * 0.32f, eyeY),
        )

        // Gentle smile
        val smilePath = Path().apply {
            moveTo(cx - r * 0.22f, cy + r * 0.28f)
            quadraticTo(cx, cy + r * 0.42f, cx + r * 0.22f, cy + r * 0.28f)
        }
        drawPath(
            path = smilePath,
            color = onSurface,
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}
