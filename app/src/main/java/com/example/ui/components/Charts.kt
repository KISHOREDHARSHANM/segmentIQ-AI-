package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CustomerClusterPoint
import com.example.model.ElbowPoint
import com.example.model.SegmentProfile
import com.example.model.segmentColorCompose
import com.example.ui.theme.PrimaryNavy
import com.example.ui.theme.PrimaryTeal
import com.example.ui.theme.SecondaryBlue
import java.util.Locale
import kotlin.math.hypot

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SegmentDonutChart(
    segments: List<SegmentProfile>,
    totalCustomers: Int,
    modifier: Modifier = Modifier
) {
    val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier.size(180.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(164.dp)) {
                val strokeWidth = 26.dp.toPx()
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)

                if (segments.isEmpty()) {
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(strokeWidth)
                    )
                } else {
                    var startAngle = -90f
                    segments.forEach { seg ->
                        val sweep = ((seg.percentage / 100.0) * 360.0).toFloat()
                        if (sweep > 0.5f) {
                            drawArc(
                                color = seg.color,
                                startAngle = startAngle,
                                sweepAngle = (sweep - 1.5f).coerceAtLeast(0.5f),
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(strokeWidth, cap = StrokeCap.Butt)
                            )
                        }
                        startAngle += sweep
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "$totalCustomers",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Customers",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            segments.forEach { seg ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(seg.color)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${seg.name} (${String.format(Locale.US, "%.1f%%", seg.percentage)})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun InteractiveScatterPlot(
    points: List<CustomerClusterPoint>,
    xFeature: String,
    yFeature: String,
    onPointSelected: (CustomerClusterPoint) -> Unit,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outline
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    var selectedPoint by remember(points, xFeature, yFeature) { mutableStateOf<CustomerClusterPoint?>(null) }

    val coords = remember(points, xFeature, yFeature) {
        points.mapNotNull { pt ->
            val x = pt.featureValues[xFeature]
            val y = pt.featureValues[yFeature]
            if (x != null && y != null && x.isFinite() && y.isFinite()) Triple(pt, x, y) else null
        }
    }

    if (coords.isEmpty()) {
        Text(
            "Select two numeric features to display the scatter plot.",
            style = MaterialTheme.typography.bodySmall,
            color = labelColor
        )
        return
    }

    val minX = coords.minOf { it.second }
    val maxX = coords.maxOf { it.second }.let { if (it - minX < 1e-6) minX + 1.0 else it }
    val minY = coords.minOf { it.third }
    val maxY = coords.maxOf { it.third }.let { if (it - minY < 1e-6) minY + 1.0 else it }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Y: $yFeature (${String.format(Locale.US, "%.0f", minY)}–${String.format(Locale.US, "%.0f", maxY)})",
                style = MaterialTheme.typography.labelSmall,
                color = labelColor
            )
            Text(
                text = "Tap dot to inspect",
                style = MaterialTheme.typography.labelSmall,
                color = PrimaryTeal
            )
        }
        Spacer(Modifier.height(6.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                .pointerInput(coords) {
                    detectTapGestures { tap ->
                        val pad = 20.dp.toPx()
                        val plotW = (size.width - pad * 2).coerceAtLeast(1f)
                        val plotH = (size.height - pad * 2).coerceAtLeast(1f)
                        var nearest: CustomerClusterPoint? = null
                        var bestDist = 28.dp.toPx()
                        coords.forEach { (pt, x, y) ->
                            val px = pad + ((x - minX) / (maxX - minX)).toFloat() * plotW
                            val py = size.height - pad - ((y - minY) / (maxY - minY)).toFloat() * plotH
                            val d = hypot(tap.x - px, tap.y - py)
                            if (d < bestDist) {
                                bestDist = d
                                nearest = pt
                            }
                        }
                        if (nearest != null) {
                            selectedPoint = nearest
                            onPointSelected(nearest!!)
                        }
                    }
                }
        ) {
            val pad = 20.dp.toPx()
            val plotW = (size.width - pad * 2).coerceAtLeast(1f)
            val plotH = (size.height - pad * 2).coerceAtLeast(1f)
            val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)

            for (step in 0..4) {
                val fy = pad + (plotH * step / 4f)
                drawLine(gridColor, Offset(pad, fy), Offset(size.width - pad, fy), strokeWidth = 1f, pathEffect = dash)
                val fx = pad + (plotW * step / 4f)
                drawLine(gridColor, Offset(fx, pad), Offset(fx, size.height - pad), strokeWidth = 1f, pathEffect = dash)
            }

            coords.forEach { (pt, x, y) ->
                val px = pad + ((x - minX) / (maxX - minX)).toFloat() * plotW
                val py = size.height - pad - ((y - minY) / (maxY - minY)).toFloat() * plotH
                val color = segmentColorCompose(pt.clusterId)
                val isSelected = selectedPoint?.rowIndex == pt.rowIndex
                drawCircle(
                    color = color.copy(alpha = if (isSelected) 1f else 0.78f),
                    radius = if (isSelected) 8.dp.toPx() else 5.dp.toPx(),
                    center = Offset(px, py)
                )
                if (isSelected) {
                    drawCircle(
                        color = PrimaryNavy,
                        radius = 11.dp.toPx(),
                        center = Offset(px, py),
                        style = Stroke(2.dp.toPx())
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(String.format(Locale.US, "%.0f", minX), style = MaterialTheme.typography.labelSmall, color = labelColor)
            Text("X: $xFeature", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
            Text(String.format(Locale.US, "%.0f", maxX), style = MaterialTheme.typography.labelSmall, color = labelColor)
        }
        selectedPoint?.let { pt ->
            Spacer(Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "${pt.customerId}  •  ${pt.segmentName}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            "$xFeature: ${String.format(Locale.US, "%.1f", pt.featureValues[xFeature] ?: 0.0)}  |  $yFeature: ${String.format(Locale.US, "%.1f", pt.featureValues[yFeature] ?: 0.0)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = labelColor
                        )
                    }
                    StatusBadge("Sil: ${String.format(Locale.US, "%.2f", pt.silhouetteValue)}", segmentColorCompose(pt.clusterId))
                }
            }
        }
    }
}

@Composable
fun HorizontalSegmentBarChart(
    items: List<Triple<String, Double, Color>>,
    valueSuffix: String = "",
    modifier: Modifier = Modifier
) {
    val maxVal = (items.maxOfOrNull { it.second } ?: 1.0).coerceAtLeast(1e-6)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.forEach { (label, value, color) ->
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${String.format(Locale.US, if (value >= 100) "%.0f" else "%.1f", value)}$valueSuffix",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = color
                    )
                }
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    val fraction = (value / maxVal).toFloat().coerceIn(0.02f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .height(10.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(color)
                    )
                }
            }
        }
    }
}

@Composable
fun HistogramBarChart(
    values: List<Double>,
    binCount: Int = 8,
    barColor: Color = SecondaryBlue,
    xAxisLabel: String = "",
    modifier: Modifier = Modifier
) {
    if (values.isEmpty()) return
    val minV = values.minOrNull() ?: 0.0
    val maxV = values.maxOrNull() ?: 1.0
    val span = (maxV - minV).coerceAtLeast(1e-6)
    val counts = remember(values, binCount) {
        val bins = IntArray(binCount)
        values.forEach { v ->
            val idx = (((v - minV) / span) * (binCount - 1)).toInt().coerceIn(0, binCount - 1)
            bins[idx]++
        }
        bins.toList()
    }
    val maxCount = (counts.maxOrNull() ?: 1).coerceAtLeast(1)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
        ) {
            val padH = 14.dp.toPx()
            val padV = 14.dp.toPx()
            val availW = size.width - padH * 2
            val availH = size.height - padV * 2
            val gap = 6.dp.toPx()
            val barW = ((availW - gap * (binCount - 1)) / binCount).coerceAtLeast(4f)

            counts.forEachIndexed { idx, c ->
                val h = (c.toFloat() / maxCount) * availH
                val left = padH + idx * (barW + gap)
                val top = size.height - padV - h
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(left, top),
                    size = Size(barW, h.coerceAtLeast(2f)),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(String.format(Locale.US, "%.0f", minV), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (xAxisLabel.isNotBlank()) {
                Text(xAxisLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
            }
            Text(String.format(Locale.US, "%.0f", maxV), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ElbowInertiaChart(
    curve: List<ElbowPoint>,
    selectedK: Int,
    recommendedK: Int,
    modifier: Modifier = Modifier
) {
    if (curve.isEmpty()) return
    val gridColor = MaterialTheme.colorScheme.outline
    val minI = curve.minOf { it.inertia }
    val maxI = curve.maxOf { it.inertia }.let { if (it - minI < 1e-6) minI + 1.0 else it }

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(155.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
        ) {
            val pad = 18.dp.toPx()
            val plotW = (size.width - pad * 2).coerceAtLeast(1f)
            val plotH = (size.height - pad * 2).coerceAtLeast(1f)

            for (i in 0..3) {
                val gy = pad + plotH * i / 3f
                drawLine(gridColor, Offset(pad, gy), Offset(size.width - pad, gy), strokeWidth = 1f)
            }

            val path = Path()
            val pts = curve.mapIndexed { idx, pt ->
                val x = pad + (if (curve.size == 1) 0.5f else idx.toFloat() / (curve.size - 1)) * plotW
                val y = size.height - pad - ((pt.inertia - minI) / (maxI - minI)).toFloat() * plotH
                Triple(pt, x, y)
            }
            pts.forEachIndexed { idx, (_, x, y) ->
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color = SecondaryBlue, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))

            pts.forEach { (pt, x, y) ->
                val color = when (pt.k) {
                    selectedK -> PrimaryNavy
                    recommendedK -> PrimaryTeal
                    else -> SecondaryBlue
                }
                drawCircle(color = color, radius = if (pt.k == selectedK) 7.dp.toPx() else 5.dp.toPx(), center = Offset(x, y))
                if (pt.k == selectedK || pt.k == recommendedK) {
                    drawCircle(color = Color.White, radius = 2.5.dp.toPx(), center = Offset(x, y))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            curve.forEach { pt ->
                val color = when (pt.k) {
                    selectedK -> PrimaryNavy
                    recommendedK -> PrimaryTeal
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Text(
                    text = "K=${pt.k}",
                    fontSize = 11.sp,
                    fontWeight = if (pt.k == selectedK || pt.k == recommendedK) FontWeight.Bold else FontWeight.Normal,
                    color = color
                )
            }
        }
    }
}

@Composable
fun SilhouetteScoreBarChart(
    curve: List<ElbowPoint>,
    selectedK: Int,
    recommendedK: Int,
    modifier: Modifier = Modifier
) {
    if (curve.isEmpty()) return
    val maxS = curve.maxOf { it.silhouetteScore }.coerceAtLeast(0.1)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        curve.forEach { pt ->
            val color = when (pt.k) {
                selectedK -> PrimaryNavy
                recommendedK -> PrimaryTeal
                else -> SecondaryBlue
            }
            val labelSuffix = when {
                pt.k == recommendedK -> " (Recommended)"
                pt.k == selectedK -> " (Selected)"
                else -> ""
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "K=${pt.k}$labelSuffix",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (pt.k == selectedK || pt.k == recommendedK) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (pt.k == selectedK || pt.k == recommendedK) color else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.width(126.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    val frac = (pt.silhouetteScore.coerceAtLeast(0.0) / maxS).toFloat().coerceIn(0.02f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(frac)
                            .height(10.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(color)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = String.format(Locale.US, "%.3f", pt.silhouetteScore),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = color,
                    modifier = Modifier.width(38.dp)
                )
            }
        }
    }
}
