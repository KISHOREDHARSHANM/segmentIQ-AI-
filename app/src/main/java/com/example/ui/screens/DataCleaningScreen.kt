package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AppRoute
import com.example.model.CleaningConfig
import com.example.model.DataType
import com.example.model.MissingValueStrategy
import com.example.model.OutlierStrategy
import com.example.ui.MainUiState
import com.example.ui.components.DashboardCard
import com.example.ui.components.InfoBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.PrimaryNavy
import com.example.ui.theme.PrimaryTeal
import com.example.ui.theme.SecondaryBlue
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DataCleaningScreen(
    state: MainUiState,
    onUpdateConfig: ((CleaningConfig) -> CleaningConfig) -> Unit,
    onToggleFeature: (String) -> Unit,
    onRunCleaning: (Boolean) -> Unit,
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
                        InfoBanner("Upload a customer dataset first to inspect missing values, duplicates, invalid types, and IQR outliers.")
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = { onNavigate(AppRoute.UPLOAD_DATASET) },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryNavy),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("Go to Upload Dataset")
                        }
                    }
                }
            }
            return@LazyColumn
        }

        val config = state.cleaningConfig
        val numericCols = dataset.columnProfiles.filter { it.dataType == DataType.NUMERIC }

        item {
            DashboardCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionHeader(
                        title = "Data Quality Audit",
                        subtitle = "Original uploaded file is never modified silently"
                    )
                    Spacer(Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusBadge("${dataset.rowCount} raw rows", PrimaryNavy)
                        StatusBadge(
                            "${dataset.totalMissingCells} missing cells",
                            if (dataset.totalMissingCells > 0) StatusWarning else StatusSuccess
                        )
                        StatusBadge(
                            "${dataset.duplicateRowCount} duplicate rows",
                            if (dataset.duplicateRowCount > 0) StatusWarning else StatusSuccess
                        )
                        val totalOutliers = numericCols.sumOf { it.outlierCount }
                        StatusBadge(
                            "$totalOutliers IQR outliers",
                            if (totalOutliers > 0) SecondaryBlue else StatusSuccess
                        )
                    }
                }
            }
        }

        item {
            DashboardCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionHeader(
                        title = "Feature Selection",
                        subtitle = "Choose numerical columns to clean & pass into K-Means++"
                    )
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        numericCols.forEach { col ->
                            val selected = col.name in config.selectedFeatures
                            FilterChip(
                                selected = selected,
                                onClick = { onToggleFeature(col.name) },
                                label = { Text(col.name) }
                            )
                        }
                    }
                }
            }
        }

        item {
            DashboardCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionHeader(
                        title = "Preprocessing Pipeline",
                        subtitle = "Configure duplicate removal, imputation, outliers, and scaling"
                    )
                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Remove Duplicate Rows", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text("Drop exact duplicate records before clustering", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = config.removeDuplicates,
                            onCheckedChange = { checked -> onUpdateConfig { it.copy(removeDuplicates = checked) } }
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Text("Missing Value Handling", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        MissingValueStrategy.entries.forEach { strat ->
                            FilterChip(
                                selected = config.missingStrategy == strat,
                                onClick = { onUpdateConfig { it.copy(missingStrategy = strat) } },
                                label = { Text(strat.label) }
                            )
                        }
                    }
                    Text(
                        config.missingStrategy.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(12.dp))
                    Text("Outlier Handling (1.5 × IQR Fences)", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlierStrategy.entries.forEach { strat ->
                            FilterChip(
                                selected = config.outlierStrategy == strat,
                                onClick = { onUpdateConfig { it.copy(outlierStrategy = strat) } },
                                label = { Text(strat.label) }
                            )
                        }
                    }
                    Text(
                        config.outlierStrategy.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("StandardScaler Normalization", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text("Scale features to mean = 0, std = 1 (recommended for K-Means)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = config.normalizeWithStandardScaler,
                            onCheckedChange = { checked -> onUpdateConfig { it.copy(normalizeWithStandardScaler = checked) } }
                        )
                    }

                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { onRunCleaning(false) },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryNavy),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("apply_cleaning_button")
                        ) {
                            Icon(Icons.Outlined.CleaningServices, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Apply Cleaning")
                        }
                        OutlinedButton(
                            onClick = { onRunCleaning(true) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("clean_and_continue_button")
                        ) {
                            Text("Clean & Next")
                        }
                    }
                }
            }
        }

        if (cleaned != null) {
            item {
                DashboardCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        SectionHeader(
                            title = "Before vs After Cleaning",
                            subtitle = "Original data preserved; cleaned matrix ready for K-Means++"
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Original", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${cleaned.originalRowCount} rows", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("After Cleaning", style = MaterialTheme.typography.labelSmall, color = PrimaryTeal)
                                Text("${cleaned.rowCount} rows", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = PrimaryTeal)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        cleaned.logs.forEach { log ->
                            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                Text(log.step, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = PrimaryNavy)
                                Text(log.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("Normalized Feature Summary (mean ± std)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        cleaned.featureNames.forEachIndexed { idx, name ->
                            Text(
                                "• $name: ${String.format(Locale.US, "%.2f", cleaned.featureMeans[idx])} ± ${String.format(Locale.US, "%.2f", cleaned.featureStds[idx])}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
