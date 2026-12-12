package com.example.pitchvision.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.pitchvision.ui.theme.Emerald
import com.example.pitchvision.ui.theme.EmeraldDeep

/**
 * The Pitch Vision mark: a subtle pitch inside a rounded emerald tile.
 * Drawn in Compose so it stays crisp at every size.
 */
@Composable
fun PitchVisionMark(
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
) {
    val shape = RoundedCornerShape(size * 0.28f)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(Emerald, EmeraldDeep),
                    start = Offset.Zero,
                    end = Offset.Infinite,
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val inset = this.size.minDimension * 0.18f
            val left = inset
            val top = inset
            val right = this.size.width - inset
            val bottom = this.size.height - inset
            val stroke = this.size.minDimension * 0.045f
            val line = Color.White.copy(alpha = 0.92f)
            val corner = CornerRadius(this.size.minDimension * 0.04f)

            drawRoundRect(
                color = line,
                topLeft = Offset(left, top),
                size = Size(right - left, bottom - top),
                cornerRadius = corner,
                style = Stroke(width = stroke),
            )
            drawLine(
                color = line,
                start = Offset(this.size.width / 2f, top),
                end = Offset(this.size.width / 2f, bottom),
                strokeWidth = stroke,
            )
            drawCircle(
                color = line,
                radius = this.size.minDimension * 0.15f,
                center = center,
                style = Stroke(width = stroke),
            )
            drawCircle(
                color = line,
                radius = this.size.minDimension * 0.035f,
                center = center,
            )
        }
    }
}
