package com.example.pitchvision.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.pitchvision.domain.analysis.Heatmap
import com.example.pitchvision.domain.analysis.MinimapFrame

/** Team colours are fixed (not themed) so they stay distinguishable on the green pitch. */
object TeamColors {
    val A = Color(0xFF4FC3F7)
    val B = Color(0xFFFF7A59)

    fun of(team: Int): Color = if (team == 0) A else B
}

private val PitchGreen = Color(0xFF1B5E3A)
private val PitchLine = Color.White.copy(alpha = 0.75f)
private const val CELL_M = 5f // must match CELL_M in backend/app/stats.py

/** Players and ball of one instant, drawn over a to-scale pitch. */
@Composable
fun MinimapPitch(
    frame: MinimapFrame?,
    pitchLength: Float,
    pitchWidth: Float,
    description: String,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(pitchLength / pitchWidth)
            .semantics { contentDescription = description },
    ) {
        val scale = size.width / pitchLength
        drawPitch(pitchLength, pitchWidth, scale)
        frame?.players?.forEach { p ->
            val c = Offset(p.position.x * scale, p.position.y * scale)
            drawCircle(Color.Black.copy(alpha = 0.5f), radius = 1.5f * scale, center = c)
            drawCircle(TeamColors.of(p.team), radius = 1.2f * scale, center = c)
        }
        frame?.ball?.let { b ->
            val c = Offset(b.x * scale, b.y * scale)
            drawCircle(Color.Black, radius = 0.9f * scale, center = c)
            drawCircle(Color.White, radius = 0.65f * scale, center = c)
        }
    }
}

/** Intensity grid (0..1 per 5 m cell) drawn as translucent squares over the pitch. */
@Composable
fun HeatmapPitch(
    heatmap: Heatmap,
    color: Color,
    pitchLength: Float,
    pitchWidth: Float,
    description: String,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(pitchLength / pitchWidth)
            .semantics { contentDescription = description },
    ) {
        val scale = size.width / pitchLength
        drawRect(PitchGreen, size = Size(pitchLength * scale, pitchWidth * scale))
        heatmap.forEachIndexed { row, cells ->
            cells.forEachIndexed { col, v ->
                if (v > 0f) {
                    val left = col * CELL_M * scale
                    val top = row * CELL_M * scale
                    drawRect(
                        color = color.copy(alpha = (v * 0.85f).coerceIn(0.08f, 0.85f)),
                        topLeft = Offset(left, top),
                        size = Size(
                            minOf(CELL_M * scale, size.width - left),
                            minOf(CELL_M * scale, size.height - top),
                        ),
                    )
                }
            }
        }
        drawMarkings(pitchLength, pitchWidth, scale) // lines above the heat so they stay readable
    }
}

private fun DrawScope.drawPitch(length: Float, width: Float, scale: Float) {
    drawRect(PitchGreen, size = Size(length * scale, width * scale))
    drawMarkings(length, width, scale)
}

/** FIFA markings: touchlines, halfway line, centre circle, penalty and goal areas. */
private fun DrawScope.drawMarkings(length: Float, width: Float, scale: Float) {
    val stroke = Stroke(width = maxOf(1f, 0.25f * scale))
    val w = width * scale
    val l = length * scale
    drawRect(PitchLine, size = Size(l, w), style = stroke)
    drawLine(PitchLine, Offset(l / 2, 0f), Offset(l / 2, w), strokeWidth = stroke.width)
    drawCircle(PitchLine, radius = 9.15f * scale, center = Offset(l / 2, w / 2), style = stroke)
    val penaltyW = 40.32f * scale
    val penaltyD = 16.5f * scale
    val goalW = 18.32f * scale
    val goalD = 5.5f * scale
    drawRect(PitchLine, Offset(0f, (w - penaltyW) / 2), Size(penaltyD, penaltyW), style = stroke)
    drawRect(PitchLine, Offset(l - penaltyD, (w - penaltyW) / 2), Size(penaltyD, penaltyW), style = stroke)
    drawRect(PitchLine, Offset(0f, (w - goalW) / 2), Size(goalD, goalW), style = stroke)
    drawRect(PitchLine, Offset(l - goalD, (w - goalW) / 2), Size(goalD, goalW), style = stroke)
}
