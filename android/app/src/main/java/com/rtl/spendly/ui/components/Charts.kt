package com.rtl.spendly.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rtl.spendly.data.DailyPoint
import com.rtl.spendly.data.TrendPoint
import com.rtl.spendly.ui.theme.extra
import com.rtl.spendly.util.monthLabel

/** Circular progress with content in the middle. */
@Composable
fun Ring(value: Long, max: Long, size: Dp = 132.dp, stroke: Dp = 12.dp, color: Color = MaterialTheme.colorScheme.primary, track: Color = extra.track, content: @Composable () -> Unit) {
    val target = if (max > 0) (value.toFloat() / max).coerceIn(0f, 1f) else 0f
    val p by animateFloatAsState(target, tween(900, easing = FastOutSlowInEasing), label = "ring")
    val over = max in 1 until value
    val bad = extra.bad
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val w = stroke.toPx()
            val inset = w / 2
            val arc = Size(this.size.width - w, this.size.height - w)
            drawArc(track, -90f, 360f, false, Offset(inset, inset), arc, style = Stroke(w, cap = StrokeCap.Round))
            drawArc(if (over) bad else color, -90f, 360f * p, false, Offset(inset, inset), arc, style = Stroke(w, cap = StrokeCap.Round))
        }
        content()
    }
}

data class Slice(val value: Long, val color: Color)

@Composable
fun Donut(slices: List<Slice>, size: Dp = 168.dp, stroke: Dp = 26.dp, content: @Composable () -> Unit = {}) {
    val total = slices.sumOf { it.value }.coerceAtLeast(1)
    val anim = remember { Animatable(0f) }
    LaunchedEffect(slices) { anim.snapTo(0f); anim.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val w = stroke.toPx()
            val arc = Size(this.size.width - w, this.size.height - w)
            var start = -90f
            val gap = if (slices.size > 1) 2.2f else 0f
            slices.forEach { s ->
                val sweep = 360f * s.value / total * anim.value
                if (sweep > gap) drawArc(s.color, start + gap / 2, sweep - gap, false, Offset(w / 2, w / 2), arc, style = Stroke(w))
                start += sweep
            }
        }
        content()
    }
}

/** Running total for the month, with touch to inspect a day. */
@Composable
fun DailyChart(points: List<DailyPoint>, format: (Long) -> String, modifier: Modifier = Modifier) {
    val line = MaterialTheme.colorScheme.primary
    val grid = extra.line
    val labelColor = extra.ink3
    val known = points.filter { it.cumulative != null }
    val maxV = (known.maxOfOrNull { it.cumulative ?: 0 } ?: 0).coerceAtLeast(1)
    var selected by remember(points) { mutableStateOf<Int?>(null) }
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(points) { reveal.snapTo(0f); reveal.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }

    Column(modifier) {
        val sel = selected?.let { i -> points.getOrNull(i) }
        Text(
            if (sel?.cumulative != null) "Day ${sel.day}: ${format(sel.cumulative)} so far" + (if (sel.amount > 0) " · ${format(sel.amount)} that day" else "")
            else "Touch the chart to see any day",
            style = MaterialTheme.typography.bodySmall, color = labelColor, modifier = Modifier.padding(bottom = 8.dp),
        )
        Canvas(
            Modifier.fillMaxWidth().height(150.dp)
                .pointerInput(points) {
                    fun pick(x: Float) {
                        if (points.isEmpty()) return
                        val i = ((x / size.width) * (points.size - 1)).toInt().coerceIn(0, points.size - 1)
                        selected = if (points[i].cumulative != null) i else known.lastOrNull()?.let { points.indexOf(it) }
                    }
                    detectTapGestures { pick(it.x) }
                }
                .pointerInput(points) {
                    detectDragGestures(onDragEnd = {}, onDrag = { change, _ ->
                        if (points.isNotEmpty()) {
                            val i = ((change.position.x / size.width) * (points.size - 1)).toInt().coerceIn(0, points.size - 1)
                            if (points[i].cumulative != null) selected = i
                        }
                    })
                },
        ) {
            if (points.size < 2) return@Canvas
            val w = size.width
            val h = size.height
            val dx = w / (points.size - 1)
            for (k in 1..3) drawLine(grid, Offset(0f, h * k / 4f), Offset(w, h * k / 4f), 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f)))
            val pts = known.map { Offset((it.day - 1) * dx, h - (it.cumulative!!.toFloat() / maxV) * (h * 0.92f)) }
            if (pts.isEmpty()) return@Canvas
            val visible = (pts.size * reveal.value).toInt().coerceAtLeast(1)
            val shown = pts.take(visible)
            val path = Path().apply {
                moveTo(shown.first().x, shown.first().y)
                for (i in 1 until shown.size) {
                    val a = shown[i - 1]; val b = shown[i]
                    val mx = (a.x + b.x) / 2
                    cubicTo(mx, a.y, mx, b.y, b.x, b.y)
                }
            }
            val fill = Path().apply { addPath(path); lineTo(shown.last().x, h); lineTo(shown.first().x, h); close() }
            drawPath(fill, Brush.verticalGradient(listOf(line.copy(alpha = 0.26f), line.copy(alpha = 0f))))
            drawPath(path, line, style = Stroke(2.6.dp.toPx(), cap = StrokeCap.Round))
            val last = shown.last()
            drawCircle(line, 4.5.dp.toPx(), last)
            drawCircle(Color.White, 2.dp.toPx(), last)
            selected?.let { i ->
                val p = points.getOrNull(i)?.cumulative ?: return@let
                val x = i * dx
                val y = h - (p.toFloat() / maxV) * (h * 0.92f)
                drawLine(line.copy(alpha = 0.4f), Offset(x, 0f), Offset(x, h), 1.5f)
                drawCircle(line, 6.dp.toPx(), Offset(x, y))
                drawCircle(Color.White, 2.5.dp.toPx(), Offset(x, y))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            listOf(1, 8, 15, 22, points.size.coerceAtLeast(29)).forEachIndexed { i, d ->
                Text(
                    "$d", style = MaterialTheme.typography.labelSmall, color = labelColor, modifier = Modifier.weight(1f),
                    textAlign = when (i) { 0 -> TextAlign.Start; 4 -> TextAlign.End; else -> TextAlign.Center },
                )
            }
        }
    }
}

/** Six months of spending as rounded bars; the chosen month is highlighted. */
@Composable
fun MonthBars(trend: List<TrendPoint>, current: String, format: (Long) -> String, modifier: Modifier = Modifier) {
    val strong = MaterialTheme.colorScheme.primary
    val soft = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
    val maxV = (trend.maxOfOrNull { it.total } ?: 0).coerceAtLeast(1)
    val anim = remember { Animatable(0f) }
    LaunchedEffect(trend) { anim.snapTo(0f); anim.animateTo(1f, tween(800, easing = FastOutSlowInEasing)) }
    var selected by remember(trend) { mutableStateOf(trend.indexOfFirst { it.month == current }) }
    Column(modifier) {
        trend.getOrNull(selected)?.let {
            Text("${monthLabel(it.month)}: ${format(it.total)}", style = MaterialTheme.typography.bodySmall, color = extra.ink3, modifier = Modifier.padding(bottom = 8.dp))
        }
        Canvas(
            Modifier.fillMaxWidth().height(140.dp).pointerInput(trend) {
                detectTapGestures { o -> if (trend.isNotEmpty()) selected = ((o.x / size.width) * trend.size).toInt().coerceIn(0, trend.size - 1) }
            },
        ) {
            if (trend.isEmpty()) return@Canvas
            val slot = size.width / trend.size
            val bw = (slot * 0.52f).coerceAtMost(34.dp.toPx())
            trend.forEachIndexed { i, t ->
                val bh = (t.total.toFloat() / maxV) * size.height * anim.value
                val x = i * slot + (slot - bw) / 2
                drawRoundRect(soft.copy(alpha = 0.10f), Offset(x, 0f), Size(bw, size.height), CornerRadius(10.dp.toPx()))
                if (bh > 0) drawRoundRect(if (i == selected || t.month == current) strong else soft, Offset(x, size.height - bh), Size(bw, bh), CornerRadius(10.dp.toPx()))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            trend.forEach { Text(monthLabel(it.month, true), style = MaterialTheme.typography.labelSmall, color = extra.ink3, modifier = Modifier.weight(1f), textAlign = TextAlign.Center) }
        }
    }
}
