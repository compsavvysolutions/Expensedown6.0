package com.compsavvy.expensedown.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.compsavvy.expensedown.core.Slice
import com.compsavvy.expensedown.ui.theme.Amber
import com.compsavvy.expensedown.ui.theme.Blue
import com.compsavvy.expensedown.ui.theme.ExpenseRed
import com.compsavvy.expensedown.ui.theme.IncomeGreen
import kotlin.math.max
import kotlin.math.min

@Composable
fun DonutChart(slices: List<Slice>, centerTop: String, centerBottom: String, modifier: Modifier = Modifier) {
    val total = slices.sumOf { it.value }.coerceAtLeast(0.0001)
    val progress = remember { Animatable(0f) }
    LaunchedEffect(slices) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(1000, easing = FastOutSlowInEasing))
    }
    val track = MaterialTheme.colorScheme.surfaceVariant
    Box(modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = size.minDimension * 0.17f
            val d = size.minDimension - stroke
            val topLeft = Offset(stroke / 2f, stroke / 2f)
            drawArc(track, 0f, 360f, false, topLeft, Size(d, d), style = Stroke(stroke))
            val limit = 360f * progress.value
            var start = 0f
            val gap = if (slices.size > 1) 2f else 0f
            for (s in slices) {
                val full = (s.value / total * 360f).toFloat()
                val drawn = min(full, max(0f, limit - start))
                if (drawn > gap) {
                    drawArc(Color(s.color), -90f + start, drawn - gap, false, topLeft, Size(d, d), style = Stroke(stroke))
                }
                start += full
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(centerTop, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(centerBottom, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        }
    }
}

/** Bars with optional dashed limit line. Bars above the limit turn red, bars above 75% turn amber. */
@Composable
fun BarChart(
    values: List<Double>, labels: List<String>, modifier: Modifier = Modifier,
    limit: Double = 0.0, barColor: Color = Blue
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(values) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(800, easing = FastOutSlowInEasing))
    }
    val maxV = max(values.maxOrNull() ?: 1.0, if (limit > 0) limit * 1.1 else 1.0).coerceAtLeast(1.0)
    val track = MaterialTheme.colorScheme.surfaceVariant
    val lineColor = MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(150.dp)) {
            val slot = size.width / max(values.size, 1)
            val bw = slot * 0.5f
            values.forEachIndexed { i, v ->
                val x = i * slot + (slot - bw) / 2f
                drawRoundRect(track, Offset(x, 0f), Size(bw, size.height), CornerRadius(bw / 2f))
                val h = (v / maxV).toFloat() * size.height * progress.value
                val color = when {
                    limit > 0 && v > limit -> ExpenseRed
                    limit > 0 && v > limit * 0.75 -> Amber
                    else -> barColor
                }
                if (h > 0f) drawRoundRect(color, Offset(x, size.height - h), Size(bw, h), CornerRadius(bw / 2f))
            }
            if (limit > 0) {
                val y = size.height - (limit / maxV).toFloat() * size.height
                drawLine(lineColor, Offset(0f, y), Offset(size.width, y), 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)))
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            labels.forEach {
                Text(
                    it, Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1
                )
            }
        }
    }
}

@Composable
fun TrendChart(expense: List<Double>, income: List<Double>, labels: List<String>, modifier: Modifier = Modifier) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(expense, income) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(1100, easing = FastOutSlowInEasing))
    }
    val maxV = max(max(expense.maxOrNull() ?: 0.0, income.maxOrNull() ?: 0.0), 1.0)
    val grid = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(150.dp)) {
            for (i in 0..3) {
                val y = size.height * i / 3f
                drawLine(grid, Offset(0f, y), Offset(size.width, y), 1f)
            }
            fun path(values: List<Double>, close: Boolean): Path {
                val p = Path()
                if (values.isEmpty()) return p
                val stepX = if (values.size > 1) size.width / (values.size - 1) else size.width
                fun pt(i: Int) = Offset(i * stepX, size.height - (values[i] / maxV).toFloat() * size.height * 0.92f - 4f)
                p.moveTo(pt(0).x, pt(0).y)
                for (i in 1 until values.size) {
                    val a = pt(i - 1)
                    val b = pt(i)
                    val mx = (a.x + b.x) / 2f
                    p.cubicTo(mx, a.y, mx, b.y, b.x, b.y)
                }
                if (close) {
                    p.lineTo(pt(values.size - 1).x, size.height)
                    p.lineTo(0f, size.height)
                    p.close()
                }
                return p
            }
            clipRect(right = size.width * progress.value) {
                drawPath(path(expense, true), Brush.verticalGradient(listOf(ExpenseRed.copy(alpha = 0.30f), Color.Transparent)))
                drawPath(path(expense, false), ExpenseRed, style = Stroke(5f, cap = StrokeCap.Round))
                drawPath(path(income, true), Brush.verticalGradient(listOf(IncomeGreen.copy(alpha = 0.25f), Color.Transparent)))
                drawPath(path(income, false), IncomeGreen, style = Stroke(5f, cap = StrokeCap.Round))
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            labels.forEach {
                Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Ring gauge for limits. Green -> amber at 75% -> pulsing red when exceeded. */
@Composable
fun RingGauge(ratio: Double, level: Int, centerText: String, modifier: Modifier = Modifier) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(ratio) { anim.animateTo(min(ratio.toFloat(), 1f), tween(900, easing = FastOutSlowInEasing)) }
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        1f, if (level == 2) 0.45f else 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "pulseAlpha"
    )
    val color = when (level) { 2 -> ExpenseRed; 1 -> Amber; else -> IncomeGreen }
    val track = MaterialTheme.colorScheme.surfaceVariant
    Box(modifier.size(76.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val st = size.minDimension * 0.14f
            val d = size.minDimension - st
            drawArc(track, 0f, 360f, false, Offset(st / 2, st / 2), Size(d, d), style = Stroke(st))
            drawArc(color.copy(alpha = pulse), -90f, 360f * anim.value, false, Offset(st / 2, st / 2), Size(d, d), style = Stroke(st, cap = StrokeCap.Round))
        }
        Text(centerText, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = color)
    }
}
