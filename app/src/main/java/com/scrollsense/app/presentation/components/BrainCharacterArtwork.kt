package com.scrollsense.app.presentation.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.scrollsense.app.domain.model.BrainState

/**
 * Original animated brain character artwork with five wellbeing states:
 * Healthy (0-49), Tired (50-99), Cracking (100-149), Damaged (150-199), Gone (200+).
 */
@Composable
fun BrainCharacterArtwork(
    modifier: Modifier = Modifier,
    brainState: BrainState = BrainState.HEALTHY,
    size: Dp = 148.dp,
) {
    val targetFill = when (brainState) {
        BrainState.HEALTHY -> Color(0xFFFBCFE8)
        BrainState.TIRED -> Color(0xFFD8D4E8)
        BrainState.CRACKING -> Color(0xFFFDE68A)
        BrainState.DAMAGED -> Color(0xFFFECACA)
        BrainState.GONE -> Color(0xFFCBD5E1)
    }
    val targetOutline = when (brainState) {
        BrainState.HEALTHY -> Color(0xFFDB2777)
        BrainState.TIRED -> Color(0xFF64748B)
        BrainState.CRACKING -> Color(0xFFD97706)
        BrainState.DAMAGED -> Color(0xFFDC2626)
        BrainState.GONE -> Color(0xFF475569)
    }

    val fillColor by animateColorAsState(
        targetValue = targetFill,
        animationSpec = tween(durationMillis = 500),
        label = "brain_fill",
    )
    val outlineColor by animateColorAsState(
        targetValue = targetOutline,
        animationSpec = tween(durationMillis = 500),
        label = "brain_outline",
    )
    val crackAlpha by animateFloatAsState(
        targetValue = when (brainState) {
            BrainState.HEALTHY, BrainState.TIRED -> 0f
            BrainState.CRACKING -> 0.75f
            BrainState.DAMAGED, BrainState.GONE -> 1f
        },
        animationSpec = tween(durationMillis = 450),
        label = "crack_alpha",
    )

    val pulseAmplitude = when (brainState) {
        BrainState.HEALTHY -> 0.035f
        BrainState.TIRED -> 0.015f
        BrainState.CRACKING -> 0.018f
        BrainState.DAMAGED -> 0.01f
        BrainState.GONE -> 0.0f
    }

    val infiniteTransition = rememberInfiniteTransition(label = "brain_breath")
    val breathPhase by infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (brainState == BrainState.HEALTHY) 1_800 else 2_800),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "brain_phase",
    )
    val scale = 1f + (breathPhase * pulseAmplitude)
    val featureColor = MaterialTheme.colorScheme.onSurface

    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val r = (this.size.minDimension * 0.36f) * scale
        val strokeWidth = 3.dp.toPx()

        // Soft ambient halo
        drawCircle(
            color = fillColor.copy(alpha = if (brainState == BrainState.GONE) 0.20f else 0.40f),
            radius = r * 1.28f,
            center = Offset(cx, cy),
        )

        val brainWidth = r * 1.88f
        val brainHeight = r * 1.50f
        val bodyTopLeft = Offset(cx - brainWidth / 2f, cy - brainHeight / 2f)

        drawRoundRect(
            color = fillColor,
            topLeft = bodyTopLeft,
            size = Size(brainWidth, brainHeight),
            cornerRadius = CornerRadius(r * 0.74f, r * 0.74f),
        )
        drawRoundRect(
            color = outlineColor,
            topLeft = bodyTopLeft,
            size = Size(brainWidth, brainHeight),
            cornerRadius = CornerRadius(r * 0.74f, r * 0.74f),
            style = Stroke(width = strokeWidth, join = StrokeJoin.Round),
        )

        // Cerebral divider & sulci
        drawLine(
            color = outlineColor,
            start = Offset(cx, cy - brainHeight * 0.44f),
            end = Offset(cx, cy - brainHeight * 0.16f),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
        )
        val leftFold = Path().apply {
            moveTo(cx - r * 0.62f, cy - r * 0.25f)
            quadraticTo(cx - r * 0.35f, cy - r * 0.40f, cx - r * 0.20f, cy - r * 0.22f)
        }
        val rightFold = Path().apply {
            moveTo(cx + r * 0.20f, cy - r * 0.22f)
            quadraticTo(cx + r * 0.35f, cy - r * 0.40f, cx + r * 0.62f, cy - r * 0.25f)
        }
        drawPath(leftFold, color = outlineColor, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
        drawPath(rightFold, color = outlineColor, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))

        // Cracks for Cracking / Damaged / Gone states
        if (crackAlpha > 0f) {
            val primaryCrack = Path().apply {
                moveTo(cx + r * 0.42f, cy - brainHeight * 0.42f)
                lineTo(cx + r * 0.28f, cy - r * 0.14f)
                lineTo(cx + r * 0.46f, cy + r * 0.04f)
            }
            drawPath(
                path = primaryCrack,
                color = outlineColor.copy(alpha = crackAlpha),
                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )

            if (brainState == BrainState.DAMAGED || brainState == BrainState.GONE) {
                val secondaryCrack = Path().apply {
                    moveTo(cx - r * 0.50f, cy - brainHeight * 0.34f)
                    lineTo(cx - r * 0.32f, cy - r * 0.08f)
                    lineTo(cx - r * 0.46f, cy + r * 0.16f)
                    moveTo(cx + r * 0.28f, cy - r * 0.14f)
                    lineTo(cx + r * 0.12f, cy - r * 0.02f)
                }
                drawPath(
                    path = secondaryCrack,
                    color = outlineColor.copy(alpha = crackAlpha),
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
        }

        // Eyes & expression per state
        val eyeY = cy + r * 0.06f
        val leftEyeX = cx - r * 0.32f
        val rightEyeX = cx + r * 0.32f
        val eyeRadius = r * 0.09f

        when (brainState) {
            BrainState.HEALTHY -> {
                drawCircle(color = featureColor, radius = eyeRadius, center = Offset(leftEyeX, eyeY))
                drawCircle(color = featureColor, radius = eyeRadius, center = Offset(rightEyeX, eyeY))
                val smile = Path().apply {
                    moveTo(cx - r * 0.24f, cy + r * 0.26f)
                    quadraticTo(cx, cy + r * 0.44f, cx + r * 0.24f, cy + r * 0.26f)
                }
                drawPath(smile, color = featureColor, style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round))
            }

            BrainState.TIRED -> {
                // Sleepy half-closed eyelids
                drawLine(
                    color = featureColor,
                    start = Offset(leftEyeX - eyeRadius, eyeY),
                    end = Offset(leftEyeX + eyeRadius, eyeY),
                    strokeWidth = 2.4.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = featureColor,
                    start = Offset(rightEyeX - eyeRadius, eyeY),
                    end = Offset(rightEyeX + eyeRadius, eyeY),
                    strokeWidth = 2.4.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = featureColor,
                    start = Offset(cx - r * 0.16f, cy + r * 0.30f),
                    end = Offset(cx + r * 0.16f, cy + r * 0.30f),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            BrainState.CRACKING -> {
                drawCircle(color = featureColor, radius = eyeRadius * 0.9f, center = Offset(leftEyeX, eyeY))
                drawCircle(color = featureColor, radius = eyeRadius * 0.9f, center = Offset(rightEyeX, eyeY))
                // Worried brows
                drawLine(
                    color = featureColor,
                    start = Offset(leftEyeX - eyeRadius, eyeY - r * 0.14f),
                    end = Offset(leftEyeX + eyeRadius, eyeY - r * 0.20f),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = featureColor,
                    start = Offset(rightEyeX - eyeRadius, eyeY - r * 0.20f),
                    end = Offset(rightEyeX + eyeRadius, eyeY - r * 0.14f),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                // Wavy tense mouth
                val worriedMouth = Path().apply {
                    moveTo(cx - r * 0.22f, cy + r * 0.32f)
                    quadraticTo(cx - r * 0.08f, cy + r * 0.24f, cx, cy + r * 0.32f)
                    quadraticTo(cx + r * 0.08f, cy + r * 0.40f, cx + r * 0.22f, cy + r * 0.30f)
                }
                drawPath(worriedMouth, color = featureColor, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
            }

            BrainState.DAMAGED -> {
                drawCircle(color = featureColor, radius = eyeRadius * 0.85f, center = Offset(leftEyeX, eyeY + r * 0.03f))
                drawCircle(color = featureColor, radius = eyeRadius * 0.85f, center = Offset(rightEyeX, eyeY + r * 0.03f))
                val sadMouth = Path().apply {
                    moveTo(cx - r * 0.22f, cy + r * 0.38f)
                    quadraticTo(cx, cy + r * 0.22f, cx + r * 0.22f, cy + r * 0.38f)
                }
                drawPath(sadMouth, color = featureColor, style = Stroke(width = 2.3.dp.toPx(), cap = StrokeCap.Round))
            }

            BrainState.GONE -> {
                // Crossed X eyes
                val half = eyeRadius * 1.05f
                listOf(leftEyeX, rightEyeX).forEach { ex ->
                    drawLine(
                        color = featureColor,
                        start = Offset(ex - half, eyeY - half),
                        end = Offset(ex + half, eyeY + half),
                        strokeWidth = 2.2.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = featureColor,
                        start = Offset(ex - half, eyeY + half),
                        end = Offset(ex + half, eyeY - half),
                        strokeWidth = 2.2.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
                drawLine(
                    color = featureColor,
                    start = Offset(cx - r * 0.20f, cy + r * 0.34f),
                    end = Offset(cx + r * 0.20f, cy + r * 0.34f),
                    strokeWidth = 2.2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}
