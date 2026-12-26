package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.AppRoute
import com.example.model.AppSettings
import com.example.model.CustomerClusterPoint
import com.example.ui.MainUiState
import com.example.ui.components.DashboardCard
import com.example.ui.components.ElbowInertiaChart
import com.example.ui.components.HistogramBarChart
import com.example.ui.components.HorizontalSegmentBarChart
import com.example.ui.components.InfoBanner
import com.example.ui.components.InteractiveScatterPlot
import com.example.ui.components.SectionHeader
import com.example.ui.components.SilhouetteScoreBarChart
import com.example.ui.theme.AccentPurple
import com.example.ui.theme.PrimaryNavy
import com.example.ui.theme.PrimaryTeal
import com.example.ui.theme.SecondaryBlue

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomerAnalyticsScreen(
    state: MainUiState,
    settings: AppSettings,
    onSelectAxes: (String, String) -> Unit,
    onInspectCustomer: (CustomerClusterPoint) -> Unit,
    onNavigate: (AppRoute) -> Unit
) {
    val result = state.segmentationResult
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        if (result == null) {
            item {
                DashboardCard {
                    Column(modifier = Modifier.padding(20.dp)) {
                        InfoBanner("Run customer segmentation first to unlock interactive scatter plots, histograms, cluster comparison, Elbow curve, and Silhouette analysis.")
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = { onNavigate(if (state.parsedDataset == null) AppRoute.UPLOAD_DATASET else AppRoute.SEGMENTATION) },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryNavy),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("analytics_start_button")
                        ) {
                            Text(if (state.parsedDataset == null) "Upload Dataset" else "Go to Segmentation")
                        }
                    }
                }
            }
            return@LazyColumn
        }

        val features = result.usedFeatures
        val xAxis = state.scatterXFeature.takeIf { it in features } ?: features.firstOrNull().orEmpty()
        val yAxis = state.scatterYFeature.takeIf { it in features } ?: features.getOrNull(1) ?: xAxis

        item {
            DashboardCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionHeader(
                        title = "Cluster Scatter Plot",
                        subtitle = "Interactive comparison across any two features"
                    )
                    if (features.size >= 2) {
                        Spacer(Modifier.height(10.dp))
                        Text("X-Axis Feature", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            features.forEach { feat ->
                                FilterChip(
                                    selected = feat == xAxis,
                                    onClick = { onSelectAxes(feat, yAxis) },
                                    label = { Text(feat, maxLines = 1) }
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("Y-Axis Feature", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            features.forEach { feat ->
                                FilterChip(
                                    selected = feat == yAxis,
                                    onClick = { onSelectAxes(xAxis, feat) },
                                    label = { Text(feat, maxLines = 1) }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    InteractiveScatterPlot(
                        points = result.points,
                        xFeature = xAxis,
                        yFeature = yAxis,
                        onPointSelected = onInspectCustomer
                    )
                }
            }
        }

        item {
            DashboardCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    val primaryMetricName = when {
                        result.segments.any { it.avgTotalPurchase != null } -> "Average Total Purchase"
                        result.segments.any { it.avgSpendingScore != null } -> "Average Spending Score"
                        else -> "Primary Feature Average (${features.firstOrNull().orEmpty()})"
                    }
                    val suffix = if (result.segments.any { it.avgTotalPurchase != null }) " ${settings.currencySymbol}" else ""
                    SectionHeader(
                        title = "Segment Comparison",
                        subtitle = primaryMetricName
                    )
                    Spacer(Modifier.height(14.dp))
                    HorizontalSegmentBarChart(
                        items = result.segments.map { seg ->
                            val value = seg.avgTotalPurchase
                                ?: seg.avgSpendingScore
                                ?: seg.featureAverages[features.firstOrNull()] ?: 0.0
                            Triple(seg.name, value, seg.color)
                        },
                        valueSuffix = suffix
                    )
                }
            }
        }

        item {
            DashboardCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    val distVals = result.points.mapNotNull { it.featureValues[yAxis] }
                    SectionHeader(
                        title = "$yAxis Distribution",
                        subtitle = "Histogram across all ${result.totalCustomers} customers"
                    )
                    Spacer(Modifier.height(12.dp))
                    HistogramBarChart(
                        values = distVals,
                        barColor = PrimaryTeal,
                        xAxisLabel = yAxis
                    )
                }
            }
        }

        if (xAxis != yAxis) {
            item {
                DashboardCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        val distVals = result.points.mapNotNull { it.featureValues[xAxis] }
                        SectionHeader(
                            title = "$xAxis Distribution",
                            subtitle = "Histogram across all ${result.totalCustomers} customers"
                        )
                        Spacer(Modifier.height(12.dp))
                        HistogramBarChart(
                            values = distVals,
                            barColor = AccentPurple,
                            xAxisLabel = xAxis
                        )
                    }
                }
            }
        }

        if (result.elbowCurve.isNotEmpty()) {
            item {
                DashboardCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        SectionHeader(
                            title = "Elbow Method (Inertia)",
                            subtitle = "Within-cluster sum of squared errors across K"
                        )
                        Spacer(Modifier.height(12.dp))
                        ElbowInertiaChart(
                            curve = result.elbowCurve,
                            selectedK = result.k,
                            recommendedK = result.recommendedK
                        )
                    }
                }
            }

            item {
                DashboardCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        SectionHeader(
                            title = "Silhouette Analysis",
                            subtitle = "Cluster cohesion & separation (-1 to +1; higher is better)"
                        )
                        Spacer(Modifier.height(12.dp))
                        SilhouetteScoreBarChart(
                            curve = result.elbowCurve,
                            selectedK = result.k,
                            recommendedK = result.recommendedK
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
