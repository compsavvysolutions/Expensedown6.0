package com.compsavvy.expensedown.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp

private val tr = listOf(51.15f to 27.59f, 77.75f to 27.59f, 77.75f to 57.23f, 67.87f to 57.23f, 67.87f to 37.85f, 51.15f to 37.85f)
private val bl = listOf(30.25f to 51.53f, 39.75f to 51.53f, 39.75f to 68.25f, 56.85f to 68.25f, 56.85f to 80.41f, 30.25f to 80.41f)
private val sq = listOf(65.21f to 68.25f, 77.75f to 68.25f, 77.75f to 80.41f, 65.21f to 80.41f)
private val arrow = listOf(51f to 40f, 57f to 40f, 57f to 54f, 65f to 54f, 54f to 67f, 43f to 54f, 51f to 54f)

/** ExpenceDown mark: Compsavvy corner brackets framing a down arrow, same geometry as the launcher icon. */
@Composable
fun AppLogoMark(size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val k = this.size.minDimension / 108f
        drawRoundRect(
            Brush.linearGradient(listOf(Color(0xFF060F30), Color(0xFF0A3BD0))),
            size = Size(this.size.minDimension, this.size.minDimension),
            cornerRadius = CornerRadius(24f * k)
        )
        fun poly(pts: List<Pair<Float, Float>>, color: Color) {
            val p = Path()
            pts.forEachIndexed { i, (x, y) -> if (i == 0) p.moveTo(x * k, y * k) else p.lineTo(x * k, y * k) }
            p.close()
            drawPath(p, color)
        }
        poly(tr, Color(0xFF4D8DFF))
        poly(bl, Color.White)
        poly(sq, Color.White)
        poly(arrow, Color(0xFF2EE6A6))
    }
}
