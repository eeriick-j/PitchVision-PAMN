package com.example.pitchvision.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.min

/** Full-screen branded backdrop with a faint pitch diagram and a soft glow. */
@Composable
fun PitchBackdrop(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(colors.background, colors.surface),
                startY = 0f,
                endY = size.height,
            ),
        )

        val glowCenter = Offset(size.width * 0.82f, size.height * 0.04f)
        val glowRadius = size.width * 0.8f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(colors.primary.copy(alpha = 0.16f), Color.Transparent),
                center = glowCenter,
                radius = glowRadius,
            ),
            radius = glowRadius,
            center = glowCenter,
        )

        val lineColor = colors.onBackground.copy(alpha = 0.045f)
        val stroke = 1.2.dp.toPx()
        val left = size.width * 0.05f
        val top = size.height * 0.13f
        val right = size.width * 0.95f
        val bottom = size.height * 0.87f
        val pitchWidth = right - left
        val pitchHeight = bottom - top

        drawRect(
            color = lineColor,
            topLeft = Offset(left, top),
            size = Size(pitchWidth, pitchHeight),
            style = Stroke(width = stroke),
        )
        drawLine(
            color = lineColor,
            start = Offset(size.width / 2f, top),
            end = Offset(size.width / 2f, bottom),
            strokeWidth = stroke,
        )
        drawCircle(
            color = lineColor,
            radius = min(pitchWidth, pitchHeight) * 0.16f,
            center = Offset(size.width / 2f, (top + bottom) / 2f),
            style = Stroke(width = stroke),
        )

        val boxWidth = pitchWidth * 0.15f
        val boxHeight = pitchHeight * 0.42f
        val boxTop = top + (pitchHeight - boxHeight) / 2f
        drawRect(
            color = lineColor,
            topLeft = Offset(left, boxTop),
            size = Size(boxWidth, boxHeight),
            style = Stroke(width = stroke),
        )
        drawRect(
            color = lineColor,
            topLeft = Offset(right - boxWidth, boxTop),
            size = Size(boxWidth, boxHeight),
            style = Stroke(width = stroke),
        )
    }
}
