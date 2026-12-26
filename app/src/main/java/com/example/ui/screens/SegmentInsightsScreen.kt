package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AppRoute
import com.example.model.AppSettings
import com.example.model.CustomerClusterPoint
import com.example.model.segmentColorCompose
import com.example.ui.MainUiState
import com.example.ui.components.DashboardCard
import com.example.ui.components.InfoBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.PrimaryNavy
import com.example.ui.theme.PrimaryTeal
import java.util.Locale

private const val PAGE_SIZE = 20

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SegmentInsightsScreen(
    state: MainUiState,
    settings: AppSettings,
    onSelectFilter: (Int?) -> Unit,
    onSearchChange: (String) -> Unit,
    onInspectCustomer: (CustomerClusterPoint) -> Unit,
    onNavigate: (AppRoute) -> Unit
) {
    val result = state.segmentationResult
    var visibleCount by remember(state.selectedSegmentFilter, state.customerSearchQuery, result?.analysisId) {
        mutableIntStateOf(PAGE_SIZE)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        if (result == null) {
            item {
                DashboardCard {
                    Column(modifier = Modifier.padding(20.dp)) {
                        InfoBanner("No segmentation results available yet. Run K-Means++ clustering to explore generated segments and inspect individual customers.")
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = { onNavigate(if (state.parsedDataset == null) AppRoute.UPLOAD_DATASET else AppRoute.SEGMENTATION) },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryNavy),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text(if (state.parsedDataset == null) "Upload Dataset" else "Run Segmentation")
                        }
                    }
                }
            }
            return@LazyColumn
        }

        item {
            SectionHeader(
                title = "Generated Customer Segments (${result.k})",
                subtitle = "Labels assigned via explainable cluster z-score rules"
            )
        }

        items(result.segments, key = { it.clusterId }) { seg ->
            val isSelected = state.selectedSegmentFilter == seg.clusterId
            DashboardCard(
                onClick = { onSelectFilter(if (isSelected) null else seg.clusterId) }
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(seg.color)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(seg.name, style = MaterialTheme.typography.titleMedium)
                        }
                        StatusBadge("${seg.customerCount} (${String.format(Locale.US, "%.1f%%", seg.percentage)})", seg.color)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        seg.ruleExplanation,
                        style = MaterialTheme.typography.bodySmall,
                        color = PrimaryTeal,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        seg.avgIncome?.let {
                            MetricPill("Avg Income", "${settings.currencySymbol}${String.format(Locale.US, "%.1f", it)}")
                        }
                        seg.avgSpendingScore?.let {
                            MetricPill("Spend Score", String.format(Locale.US, "%.1f", it))
                        }
                        seg.avgPurchaseFrequency?.let {
                            MetricPill("Frequency", String.format(Locale.US, "%.1f", it))
                        }
                        seg.avgTotalPurchase?.let {
                            MetricPill("Total Purchase", "${settings.currencySymbol}${String.format(Locale.US, "%.0f", it)}")
                        }
                        seg.avgAge?.let {
                            MetricPill("Avg Age", String.format(Locale.US, "%.1f", it))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    seg.characteristics.forEach { bullet ->
                        Text(
                            "• $bullet",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        val filteredCustomers = result.points.filter { pt ->
            val matchesCluster = state.selectedSegmentFilter == null || pt.clusterId == state.selectedSegmentFilter
            val q = state.customerSearchQuery.trim().lowercase(Locale.US)
            val matchesSearch = q.isEmpty() ||
                pt.customerId.lowercase(Locale.US).contains(q) ||
                pt.segmentName.lowercase(Locale.US).contains(q) ||
                pt.rawAttributes.values.any { it.lowercase(Locale.US).contains(q) }
            matchesCluster && matchesSearch
        }

        item {
            SectionHeader(
                title = "Customer Inspector (${filteredCustomers.size})",
                subtitle = "Tap any customer row to view full attributes & silhouette fit"
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = state.customerSearchQuery,
                    onValueChange = onSearchChange,
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    placeholder = { Text("Search Customer ID, segment, or attribute...") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("customer_search_input")
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = state.selectedSegmentFilter == null,
                        onClick = { onSelectFilter(null) },
                        label = { Text("All (${result.totalCustomers})") }
                    )
                    result.segments.forEach { seg ->
                        FilterChip(
                            selected = state.selectedSegmentFilter == seg.clusterId,
                            onClick = { onSelectFilter(seg.clusterId) },
                            label = { Text("${seg.name.substringBefore(' ')} (${seg.customerCount})") }
                        )
                    }
                }
            }
        }

        items(filteredCustomers.take(visibleCount), key = { "${it.rowIndex}-${it.customerId}" }) { pt ->
            DashboardCard(onClick = { onInspectCustomer(pt) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(pt.customerId, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        val previewMetrics = pt.featureValues.entries.take(2).joinToString(" • ") {
                            "${it.key}: ${String.format(Locale.US, "%.1f", it.value)}"
                        }
                        Text(
                            previewMetrics,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    StatusBadge(pt.segmentName.take(18), segmentColorCompose(pt.clusterId))
                }
            }
        }

        if (filteredCustomers.size > visibleCount) {
            item {
                OutlinedButton(
                    onClick = { visibleCount += PAGE_SIZE },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Outlined.PersonSearch, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Load More (${filteredCustomers.size - visibleCount} remaining)")
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun MetricPill(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    }
}
