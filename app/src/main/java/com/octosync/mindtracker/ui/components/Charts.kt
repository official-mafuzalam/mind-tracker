package com.octosync.mindtracker.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.octosync.mindtracker.R
import com.octosync.mindtracker.domain.Mood
import com.octosync.mindtracker.domain.TrendPoint
import com.octosync.mindtracker.ui.appLocale
import com.octosync.mindtracker.ui.localized
import com.octosync.mindtracker.ui.skeletonFormatter
import com.octosync.mindtracker.ui.theme.MindTheme
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/** Animated donut of mood counts with a centre label. */
@Composable
fun MoodDonut(
    distribution: Map<Mood, Int>,
    centerValue: String,
    centerLabel: String,
    modifier: Modifier = Modifier,
) {
    val palette = MindTheme.moods
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    val total = distribution.values.sum()
    val inPreview = LocalInspectionMode.current // static previews show the finished chart
    val progress = remember { Animatable(if (inPreview) 1f else 0f) }
    LaunchedEffect(distribution) {
        if (inPreview) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
    }
    Box(modifier.size(168.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(168.dp)) {
            val strokeWidth = 22.dp.toPx()
            val inset = strokeWidth / 2
            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
            val topLeft = Offset(inset, inset)
            drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(strokeWidth))
            if (total == 0) return@Canvas
            val segments = distribution.filterValues { it > 0 }
            val gap = if (segments.size > 1) 3f else 0f
            var start = -90f
            segments.forEach { (mood, count) ->
                val sweep = 360f * count / total
                drawArc(
                    color = palette.of(mood),
                    startAngle = start + gap / 2,
                    sweepAngle = ((sweep - gap) * progress.value).coerceAtLeast(0.5f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(strokeWidth, cap = StrokeCap.Butt),
                )
                start += sweep
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(centerValue, style = MaterialTheme.typography.headlineMedium)
            Text(centerLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun MoodLegend(distribution: Map<Mood, Int>, modifier: Modifier = Modifier) {
    val total = distribution.values.sum().coerceAtLeast(1)
    val locale = appLocale()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        distribution.forEach { (mood, count) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(MindTheme.moods.of(mood)),
                )
                Spacer(Modifier.width(10.dp))
                Text("${mood.emoji} ${stringResource(mood.label)}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text(
                    stringResource(R.string.legend_value, count.localized(locale), (count * 100f / total).roundToInt()),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Smooth mood line (valence 1..5 over time) with a soft gradient fill. */
@Composable
fun MoodTrendChart(points: List<TrendPoint>, modifier: Modifier = Modifier) {
    if (points.size < 2) {
        Text(
            stringResource(R.string.trend_need_more),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.padding(vertical = 24.dp),
        )
        return
    }
    val palette = MindTheme.moods
    val line = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    val dotRing = MaterialTheme.colorScheme.surfaceContainer
    val inPreview = LocalInspectionMode.current
    val reveal = remember { Animatable(if (inPreview) 1f else 0f) }
    LaunchedEffect(points) {
        if (inPreview) return@LaunchedEffect
        reveal.snapTo(0f)
        reveal.animateTo(1f, tween(1000, easing = FastOutSlowInEasing))
    }
    val locale = appLocale()
    val formatter = remember(locale) { skeletonFormatter(locale, "dMMM") }
    val description = pluralStringResource(R.plurals.trend_content_description, points.size, points.size)

    Column(modifier.semantics { contentDescription = description }) {
        Row(Modifier.fillMaxWidth().height(170.dp)) {
            Column(
                Modifier.fillMaxHeight().padding(end = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(Mood.GOOD.emoji, fontSize = 14.sp)
                Text(Mood.TIRED.emoji, fontSize = 14.sp)
                Text(Mood.ANXIOUS.emoji, fontSize = 14.sp)
            }
            Canvas(Modifier.weight(1f).fillMaxHeight()) {
                val first = points.first().date
                val span = ChronoUnit.DAYS.between(first, points.last().date).coerceAtLeast(1).toFloat()
                val padY = 10.dp.toPx()
                val h = size.height - padY * 2
                fun x(p: TrendPoint) = size.width * ChronoUnit.DAYS.between(first, p.date) / span
                fun y(v: Float) = padY + h * (1f - (v - 1f) / 4f)

                for (level in 1..5) {
                    val gy = y(level.toFloat())
                    drawLine(grid, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1.dp.toPx())
                }

                val offsets = points.map { Offset(x(it), y(it.valence)) }
                val path = Path().apply {
                    moveTo(offsets.first().x, offsets.first().y)
                    for (i in 1 until offsets.size) {
                        val prev = offsets[i - 1]
                        val cur = offsets[i]
                        val midX = (prev.x + cur.x) / 2
                        cubicTo(midX, prev.y, midX, cur.y, cur.x, cur.y)
                    }
                }
                val fill = Path().apply {
                    addPath(path)
                    lineTo(offsets.last().x, size.height)
                    lineTo(offsets.first().x, size.height)
                    close()
                }
                clipRect(right = size.width * reveal.value + 8.dp.toPx()) {
                    drawPath(fill, Brush.verticalGradient(listOf(line.copy(alpha = 0.28f), line.copy(alpha = 0f))))
                    drawPath(path, line, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
                    if (points.size <= 62) {
                        points.forEachIndexed { i, p ->
                            drawCircle(dotRing, radius = 6.dp.toPx(), center = offsets[i])
                            drawCircle(palette.of(Mood.nearest(p.valence)), radius = 4.dp.toPx(), center = offsets[i])
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().padding(start = 22.dp)) {
            Text(points.first().date.format(formatter), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            Text(points.last().date.format(formatter), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
