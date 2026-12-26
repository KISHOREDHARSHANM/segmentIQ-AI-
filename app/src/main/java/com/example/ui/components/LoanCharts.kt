package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ConfusionMatrix
import com.example.model.FeatureContribution
import com.example.model.FeatureImportanceItem
import com.example.model.ModelMetrics
import com.example.model.RocPoint
import com.example.ui.theme.AccentTeal
import com.example.ui.theme.PrimaryNavy
import com.example.ui.theme.RiskHighCoral
import com.example.ui.theme.RiskLowGreen
import com.example.ui.theme.RiskModerateAmber
import com.example.ui.theme.SecondaryBlue
import java.util.Locale
import kotlin.math.abs

@Composable
fun IllustrativeRiskGauge(
    score100: Int,
    color: Color,
    label: String,
    modifier: Modifier = Modifier
) {
    val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.size(width = 210.dp, height = 128.dp), contentAlignment = Alignment.BottomCenter) {
            Canvas(modifier = Modifier.size(width = 196.dp, height = 196.dp).align(Alignment.TopCenter)) {
                val stroke = 18.dp.toPx()
                val arcSize = Size(size.width - stroke, size.height - stroke)
                val tl = Offset(stroke / 2f, stroke / 2f)
                drawArc(
                    color = trackColor,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = tl,
                    size = arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round)
                )
                val sweep = (score100.coerceIn(0, 100) / 100f) * 180f
                drawArc(
                    color = color,
                    startAngle = 180f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = tl,
                    size = arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(bottom = 12.dp)) {
                Text(
                    "$score100",
                    style = MaterialTheme.typography.headlineLarge.copy(fontSize = 36.sp),
                    fontWeight = FontWeight.Bold,
                    color = color
                )
                Text(
                    "Illustrative Score / 100",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        RiskBadge(label, color)
    }
}

@Composable
fun GroupedModelComparisonChart(
    logReg: ModelMetrics,
    decisionTree: ModelMetrics,
    modifier: Modifier = Modifier
) {
    val metrics = listOf(
        Triple("Accuracy", logReg.accuracy, decisionTree.accuracy),
        Triple("Precision", logReg.precision, decisionTree.precision),
        Triple("Recall", logReg.recall, decisionTree.recall),
        Triple("F1-Score", logReg.f1Score, decisionTree.f1Score),
        Triple("ROC-AUC", logReg.rocAuc, decisionTree.rocAuc)
    )
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LegendChip("Logistic Regression", PrimaryNavy)
            LegendChip("Decision Tree", AccentTeal)
        }
        metrics.forEach { (name, lrVal, dtVal) ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        "LR ${String.format(Locale.US, "%.1f%%", lrVal * 100)}  vs  DT ${String.format(Locale.US, "%.1f%%", dtVal * 100)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(lrVal.toFloat().coerceIn(0.02f, 1f))
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(PrimaryNavy)
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(dtVal.toFloat().coerceIn(0.02f, 1f))
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(AccentTeal)
                    )
                }
            }
        }
    }
}

@Composable
fun RocCurveComparisonChart(
    logRegCurve: List<RocPoint>,
    treeCurve: List<RocPoint>,
    logRegAuc: Double,
    treeAuc: Double,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outline
    Column(modifier = modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LegendChip("LogReg (AUC ${String.format(Locale.US, "%.3f", logRegAuc)})", PrimaryNavy)
            LegendChip("Decision Tree (AUC ${String.format(Locale.US, "%.3f", treeAuc)})", AccentTeal)
        }
        Spacer(Modifier.height(10.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
        ) {
            val pad = 18.dp.toPx()
            val w = size.width - pad * 2
            val h = size.height - pad * 2

            for (i in 0..4) {
                val fy = pad + h * i / 4f
                val fx = pad + w * i / 4f
                drawLine(gridColor, Offset(pad, fy), Offset(size.width - pad, fy), strokeWidth = 1f)
                drawLine(gridColor, Offset(fx, pad), Offset(fx, size.height - pad), strokeWidth = 1f)
            }

            // Random baseline diagonal
            drawLine(
                color = Color.Gray.copy(alpha = 0.6f),
                start = Offset(pad, size.height - pad),
                end = Offset(size.width - pad, pad),
                strokeWidth = 2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
            )

            fun drawCurve(pts: List<RocPoint>, color: Color) {
                if (pts.isEmpty()) return
                val path = Path()
                pts.forEachIndexed { idx, p ->
                    val x = pad + p.fpr.toFloat().coerceIn(0f, 1f) * w
                    val y = size.height - pad - p.tpr.toFloat().coerceIn(0f, 1f) * h
                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path, color = color, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
            }

            drawCurve(treeCurve, AccentTeal)
            drawCurve(logRegCurve, PrimaryNavy)
        }
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("FPR 0.0", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("False Positive Rate (1 - Specificity)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
            Text("1.0", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ConfusionMatrixGrid(
    title: String,
    cm: ConfusionMatrix,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MatrixCell("TN", cm.trueNegative, "Actual Low • Pred Low", RiskLowGreen, Modifier.weight(1f))
            MatrixCell("FP", cm.falsePositive, "Actual Low • Pred High", RiskModerateAmber, Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MatrixCell("FN", cm.falseNegative, "Actual High • Pred Low", RiskHighCoral, Modifier.weight(1f))
            MatrixCell("TP", cm.truePositive, "Actual High • Pred High", PrimaryNavy, Modifier.weight(1f))
        }
    }
}

@Composable
private fun MatrixCell(code: String, count: Int, caption: String, color: Color, modifier: Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = color.copy(alpha = 0.1f)
    ) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(code, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = color)
            Text("$count", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = color)
            Text(caption, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun FeatureImportanceBarChart(
    items: List<FeatureImportanceItem>,
    unitSuffix: String = "",
    modifier: Modifier = Modifier
) {
    val maxMag = items.maxOfOrNull { abs(it.score) }?.coerceAtLeast(0.01) ?: 1.0
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        items.forEach { item ->
            val color = when {
                !item.isSigned -> AccentTeal
                item.score >= 0 -> RiskHighCoral
                else -> RiskLowGreen
            }
            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(item.featureName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    Text(
                        String.format(Locale.US, if (item.isSigned) "%+.2f" else "%.1f%s", item.score, unitSuffix),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = color
                    )
                }
                Spacer(Modifier.height(3.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    val frac = (abs(item.score) / maxMag).toFloat().coerceIn(0.03f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(frac)
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(color)
                    )
                }
            }
        }
    }
}

@Composable
fun ContributionRow(item: FeatureContribution) {
    val color = when {
        item.impactScore > 0.25 -> RiskHighCoral
        item.impactScore < -0.25 -> RiskLowGreen
        else -> SecondaryBlue
    }
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("${item.featureName}: ${item.applicantValueDisplay}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                Text(item.explanation, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(8.dp))
            RiskBadge(String.format(Locale.US, "%+.2f", item.impactScore), color)
        }
    }
}

@Composable
fun SimpleDistributionHistogram(
    values: List<Double>,
    binCount: Int = 8,
    barColor: Color = SecondaryBlue,
    xAxisLabel: String = "",
    unitSuffix: String = "",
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
    val maxC = (counts.maxOrNull() ?: 1).coerceAtLeast(1)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(145.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
        ) {
            val pad = 12.dp.toPx()
            val gap = 6.dp.toPx()
            val availW = size.width - pad * 2
            val availH = size.height - pad * 2
            val barW = ((availW - gap * (binCount - 1)) / binCount).coerceAtLeast(4f)
            counts.forEachIndexed { idx, cnt ->
                val h = (cnt.toFloat() / maxC) * availH
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(pad + idx * (barW + gap), size.height - pad - h),
                    size = Size(barW, h.coerceAtLeast(2f)),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${String.format(Locale.US, "%.0f", minV)}$unitSuffix", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(xAxisLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
            Text("${String.format(Locale.US, "%.0f", maxV)}$unitSuffix", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun LegendChip(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
    }
}
