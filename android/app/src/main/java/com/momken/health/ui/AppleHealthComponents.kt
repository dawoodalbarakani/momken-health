package com.momken.health.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

fun normalizedTrendValues(values: List<Double>): List<Float> {
    val valid = values.filter { it.isFinite() }
    if (valid.isEmpty()) return emptyList()
    if (valid.size == 1) return listOf(0.5f)
    val min = valid.minOrNull() ?: return emptyList()
    val max = valid.maxOrNull() ?: return emptyList()
    val range = max - min
    if (range == 0.0) return List(valid.size) { 0.5f }
    return valid.map { ((it - min) / range).toFloat().coerceIn(0f, 1f) }
}

@Composable
fun AppleHealthSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            if (!subtitle.isNullOrBlank()) Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        }
        trailing?.invoke()
    }
}

@Composable
fun AppleHealthCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(23.dp),
        tonalElevation = 0.dp,
        shadowElevation = 1.dp
    ) {
        Column(Modifier.padding(16.dp), content = content)
    }
}

@Composable
fun AppleHealthMetricCard(
    title: String,
    value: String,
    unit: String,
    history: List<Double>,
    accent: Color,
    modifier: Modifier = Modifier,
    context: String? = null
) {
    val points = normalizedTrendValues(history)
    AppleHealthCard(modifier) {
        Text(title, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, color = MaterialTheme.colorScheme.onSurface, fontSize = 27.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            if (unit.isNotBlank()) {
                Spacer(Modifier.width(5.dp))
                Text(unit, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
            }
        }
        if (points.size >= 2) {
            Spacer(Modifier.height(10.dp))
            Canvas(Modifier.fillMaxWidth().height(34.dp)) {
                val path = Path()
                points.forEachIndexed { index, point ->
                    val x = size.width * index / (points.size - 1).toFloat()
                    val y = size.height - point * size.height
                    if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path, accent, style = Stroke(width = 2.5.dp.toPx()))
                val last = points.last()
                drawCircle(accent, radius = 3.5.dp.toPx(), center = Offset(size.width, size.height - last * size.height))
            }
        } else {
            Spacer(Modifier.height(10.dp))
            Text(context ?: "—", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
