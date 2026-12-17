package com.scrollsense.app.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun ScrollSenseLogoPlaceholder(
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
) {
    val primary = MaterialTheme.colorScheme.primary
    val surfaceVariant = MaterialTheme.colorScheme.primaryContainer

    Canvas(modifier = modifier.size(size)) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val radius = this.size.minDimension * 0.42f

        drawCircle(
            color = surfaceVariant,
            radius = radius,
            center = center,
        )
        drawCircle(
            color = primary,
            radius = radius,
            center = center,
            style = Stroke(width = 2.5.dp.toPx()),
        )
        drawLine(
            color = primary,
            start = Offset(center.x, center.y - radius * 0.55f),
            end = Offset(center.x, center.y + radius * 0.55f),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = primary,
            radius = radius * 0.16f,
            center = center,
        )
    }
}
