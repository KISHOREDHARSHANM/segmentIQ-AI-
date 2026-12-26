package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AttachMoney
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.ScatterPlot
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.db.AnalysisEntity
import com.example.model.AppRoute
import com.example.model.AppSettings
import com.example.ui.MainUiState
import com.example.ui.components.DashboardCard
import com.example.ui.components.GuidedWorkflowBar
import com.example.ui.components.HorizontalSegmentBarChart
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SegmentDonutChart
import com.example.ui.components.StatusBadge
import com.example.ui.theme.AccentPurple
import com.example.ui.theme.PrimaryNavy
import com.example.ui.theme.PrimaryTeal
import com.example.ui.theme.SecondaryBlue
import com.example.ui.theme.StatusSuccess
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun OverviewScreen(
    state: MainUiState,
    settings: AppSettings,
    history: List<AnalysisEntity>,
    onNavigate: (AppRoute) -> Unit,
    onStepTap: (Int) -> Unit,
    onLoadSample: () -> Unit,
    onOpenHistoryRecord: (String) -> Unit
) {
    val result = state.segmentationResult
    val dataset = state.parsedDataset

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        item {
            GuidedWorkflowBar(
                currentStep = state.currentWorkflowStep,
                hasDataset = dataset != null,
                hasCleaned = state.cleanedDataset != null,
                hasResult = result != null,
                onStepTap = onStepTap
            )
        }

        if (result == null && dataset == null) {
            item {
                val previewPainter = if (LocalInspectionMode.current) {
                    painterResource(R.drawable.img_empty_analytics)
                } else null

                DashboardCard {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AsyncImage(
                            model = R.drawable.img_empty_analytics,
                            contentDescription = "Customer analytics illustration",
                            placeholder = previewPainter,
                            error = previewPainter,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                        )
                        Spacer(Modifier.height(16.dp))
                        StatusBadge("Ready for Real Data", PrimaryTeal)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "No customer dataset loaded yet",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Upload your CSV or Excel (.xlsx) customer file to run real preprocessing, K-Means++ clustering, explainable segment profiling, and marketing recommendations. All metrics reflect actual uploaded data.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(18.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { onNavigate(AppRoute.UPLOAD_DATASET) },
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryNavy),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("overview_upload_button")
                            ) {
                                Icon(Icons.Outlined.UploadFile, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Upload Dataset")
                            }
                            OutlinedButton(
                                onClick = onLoadSample,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("overview_sample_button")
                            ) {
                                Text("Try Sample CSV")
                            }
                        }
                    }
                }
            }
        } else if (result == null && dataset != null) {
            item {
                DashboardCard {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusBadge(if (dataset.isSampleDataset) "Optional Sample Loaded" else "Dataset Uploaded", PrimaryTeal)
                            StatusBadge("${dataset.fileFormat}", SecondaryBlue)
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(dataset.fileName, style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${dataset.rowCount} customer rows • ${dataset.columnCount} columns • ${dataset.totalMissingCells} missing cells • ${dataset.duplicateRowCount} duplicates",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onNavigate(AppRoute.DATA_CLEANING) },
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryNavy),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("overview_clean_button")
                            ) {
                                Text("Clean Data")
                            }
                            OutlinedButton(
                                onClick = { onNavigate(AppRoute.SEGMENTATION) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("overview_segment_button")
                            ) {
                                Text("Run K-Means")
                            }
                        }
                    }
                }
            }
        } else if (result != null) {
            val avgSpend = result.segments.mapNotNull { seg ->
                seg.avgTotalPurchase ?: seg.avgSpendingScore
            }.let { list -> if (list.isNotEmpty()) list.average() else null }
            val avgFreq = result.segments.mapNotNull { it.avgPurchaseFrequency }
                .let { list -> if (list.isNotEmpty()) list.average() else null }
            val usesTotalCurrency = result.segments.any { it.avgTotalPurchase != null }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    KpiMetricCard(
                        label = "Total Customers",
                        value = "${result.totalCustomers}",
                        subtitle = result.datasetName,
                        icon = Icons.Outlined.Groups,
                        accentColor = PrimaryNavy,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        label = "Segments (K)",
                        value = "${result.k}",
                        subtitle = "Silhouette ${String.format(Locale.US, "%.3f", result.silhouetteScore)}",
                        icon = Icons.Outlined.ScatterPlot,
                        accentColor = PrimaryTeal,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    KpiMetricCard(
                        label = if (usesTotalCurrency) "Avg Spend Value" else "Avg Spend Score",
                        value = if (avgSpend != null) {
                            if (usesTotalCurrency) "${settings.currencySymbol}${String.format(Locale.US, "%.0f", avgSpend)}"
                            else String.format(Locale.US, "%.1f", avgSpend)
                        } else "N/A",
                        subtitle = if (usesTotalCurrency) "Across clustered cohorts" else "Mapped from dataset",
                        icon = Icons.Outlined.AttachMoney,
                        accentColor = SecondaryBlue,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        label = "Avg Frequency",
                        value = if (avgFreq != null) String.format(Locale.US, "%.1f", avgFreq) else "N/A",
                        subtitle = "Orders per customer",
                        icon = Icons.Outlined.Repeat,
                        accentColor = AccentPurple,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    KpiMetricCard(
                        label = "High-Value & Loyal",
                        value = String.format(Locale.US, "%.1f%%", result.highValuePercentage),
                        subtitle = "Explainable rule share",
                        icon = Icons.Outlined.AutoAwesome,
                        accentColor = StatusSuccess,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        label = "Model Inertia",
                        value = String.format(Locale.US, "%.1f", result.inertia),
                        subtitle = "Converged in ${result.iterationsRun} iter",
                        icon = Icons.Outlined.Analytics,
                        accentColor = PrimaryNavy,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                DashboardCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        SectionHeader(
                            title = "Customer Distribution",
                            subtitle = result.engineSource,
                            trailing = {
                                TextButton(onClick = { onNavigate(AppRoute.SEGMENT_INSIGHTS) }) {
                                    Text("Inspect")
                                }
                            }
                        )
                        Spacer(Modifier.height(14.dp))
                        SegmentDonutChart(
                            segments = result.segments,
                            totalCustomers = result.totalCustomers
                        )
                    }
                }
            }

            item {
                DashboardCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        SectionHeader(
                            title = "Segment Size Comparison",
                            subtitle = "Actual headcount per cluster"
                        )
                        Spacer(Modifier.height(14.dp))
                        HorizontalSegmentBarChart(
                            items = result.segments.map {
                                Triple(it.name, it.customerCount.toDouble(), it.color)
                            },
                            valueSuffix = " customers"
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onNavigate(AppRoute.CUSTOMER_ANALYTICS) },
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryTeal),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("overview_open_charts_button")
                            ) {
                                Text("Open Charts")
                            }
                            OutlinedButton(
                                onClick = { onNavigate(AppRoute.MARKETING_INTELLIGENCE) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("overview_open_marketing_button")
                            ) {
                                Text("Marketing")
                            }
                        }
                    }
                }
            }
        }

        if (history.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Recent Analysis History",
                    subtitle = "Saved locally on this device",
                    trailing = {
                        TextButton(onClick = { onNavigate(AppRoute.ANALYSIS_HISTORY) }) {
                            Text("View All")
                        }
                    }
                )
            }
            val dateFmt = SimpleDateFormat("dd MMM, HH:mm", Locale.US)
            items(history.take(3), key = { it.id }) { item ->
                DashboardCard(
                    onClick = { onOpenHistoryRecord(item.id) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.analysisName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "${item.totalCustomers} customers • K=${item.clusterCount} • Sil ${String.format(Locale.US, "%.3f", item.silhouetteScore)} • ${dateFmt.format(Date(item.timestampMillis))}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = "Open saved analysis",
                            tint = PrimaryTeal
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
