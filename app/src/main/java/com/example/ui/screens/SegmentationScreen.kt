package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoGraph
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AppRoute
import com.example.model.AppSettings
import com.example.ui.MainUiState
import com.example.ui.components.DashboardCard
import com.example.ui.components.ElbowInertiaChart
import com.example.ui.components.InfoBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.SilhouetteScoreBarChart
import com.example.ui.components.StatusBadge
import com.example.ui.theme.PrimaryNavy
import com.example.ui.theme.PrimaryTeal
import com.example.ui.theme.SecondaryBlue
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SegmentationScreen(
    state: MainUiState,
    settings: AppSettings,
    onAnalysisNameChange: (String) -> Unit,
    onKChange: (Int) -> Unit,
    onRunElbow: () -> Unit,
    onRunSegmentation: () -> Unit,
    onNavigate: (AppRoute) -> Unit
) {
    val dataset = state.parsedDataset
    val cleaned = state.cleanedDataset

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        if (dataset == null) {
            item {
                DashboardCard {
                    Column(modifier = Modifier.padding(20.dp)) {
                        InfoBanner("Upload a customer dataset first to configure K-Means++ clustering and evaluate cluster quality.")
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = { onNavigate(AppRoute.UPLOAD_DATASET) },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryNavy),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("Upload Dataset")
                        }
                    }
                }
            }
            return@LazyColumn
        }

        item {
            DashboardCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("K-Means++ Clustering", style = MaterialTheme.typography.titleLarge)
                            Text(
                                if (settings.useRemoteBackend) "Engine: Remote FastAPI (with on-device fallback)" else "Engine: On-Device Kotlin K-Means++ (8 restarts)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusBadge(
                            text = if (cleaned != null) "Cleaned" else "Auto-Clean",
                            color = if (cleaned != null) PrimaryTeal else SecondaryBlue
                        )
                    }

                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(
                        value = state.analysisNameInput,
                        onValueChange = onAnalysisNameChange,
                        label = { Text("Analysis Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("analysis_name_input")
                    )

                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Number of Clusters (K): ${state.selectedK}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        state.recommendedK?.let { rec ->
                            StatusBadge("Recommended: K=$rec", PrimaryTeal)
                        }
                    }

                    Slider(
                        value = state.selectedK.toFloat(),
                        onValueChange = { onKChange(it.roundToInt()) },
                        valueRange = 2f..8f,
                        steps = 5,
                        colors = SliderDefaults.colors(
                            thumbColor = PrimaryNavy,
                            activeTrackColor = PrimaryTeal
                        ),
                        modifier = Modifier.testTag("cluster_k_slider")
                    )

                    Text(
                        "Features: ${(cleaned?.featureNames ?: state.cleaningConfig.selectedFeatures).joinToString(", ")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onRunElbow,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("evaluate_elbow_button")
                        ) {
                            Icon(Icons.Outlined.AutoGraph, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Auto Recommend")
                        }
                        Button(
                            onClick = onRunSegmentation,
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryNavy),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("run_segmentation_button")
                        ) {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Run K-Means")
                        }
                    }
                }
            }
        }

        if (state.elbowCurve.isNotEmpty()) {
            item {
                DashboardCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        SectionHeader(
                            title = "Elbow Curve (Inertia)",
                            subtitle = "Look for the bend where adding more clusters yields smaller inertia drops"
                        )
                        Spacer(Modifier.height(12.dp))
                        ElbowInertiaChart(
                            curve = state.elbowCurve,
                            selectedK = state.selectedK,
                            recommendedK = state.recommendedK ?: state.selectedK
                        )
                    }
                }
            }

            item {
                DashboardCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        SectionHeader(
                            title = "Silhouette Score Evaluation",
                            subtitle = "Measures how distinct and well-separated customer segments are"
                        )
                        Spacer(Modifier.height(12.dp))
                        SilhouetteScoreBarChart(
                            curve = state.elbowCurve,
                            selectedK = state.selectedK,
                            recommendedK = state.recommendedK ?: state.selectedK
                        )
                    }
                }
            }
        }

        state.segmentationResult?.let { result ->
            item {
                DashboardCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        SectionHeader(
                            title = "Latest Run Metrics",
                            subtitle = result.engineSource
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            MetricMini("Silhouette", String.format(Locale.US, "%.3f", result.silhouetteScore))
                            MetricMini("Inertia", String.format(Locale.US, "%.1f", result.inertia))
                            MetricMini("Iterations", "${result.iterationsRun}")
                            MetricMini("Customers", "${result.totalCustomers}")
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun MetricMini(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PrimaryNavy)
    }
}
