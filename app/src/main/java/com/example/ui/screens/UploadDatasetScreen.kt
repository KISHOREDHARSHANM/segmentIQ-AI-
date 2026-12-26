package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Dataset
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.AppRoute
import com.example.model.AppSettings
import com.example.model.SemanticField
import com.example.ui.MainUiState
import com.example.ui.components.DashboardCard
import com.example.ui.components.InfoBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.PrimaryNavy
import com.example.ui.theme.PrimaryTeal
import com.example.ui.theme.SecondaryBlue
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UploadDatasetScreen(
    state: MainUiState,
    settings: AppSettings,
    onFileSelected: (android.net.Uri) -> Unit,
    onLoadSample: () -> Unit,
    onUpdateMapping: (SemanticField, String?) -> Unit,
    onNavigate: (AppRoute) -> Unit
) {
    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onFileSelected(uri)
    }

    val dataset = state.parsedDataset

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        item {
            val previewPainter = if (LocalInspectionMode.current) {
                painterResource(R.drawable.img_upload_pipeline)
            } else null

            DashboardCard {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AsyncImage(
                        model = R.drawable.img_upload_pipeline,
                        contentDescription = "Dataset upload pipeline illustration",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Upload Customer Dataset",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Supports CSV and Excel (.xlsx) natively on-device up to ${settings.maxUploadSizeMb} MB. Legacy binary .xls files are detected and validated with guidance.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                filePicker.launch(
                                    arrayOf(
                                        "text/csv",
                                        "text/comma-separated-values",
                                        "text/tab-separated-values",
                                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                        "application/vnd.ms-excel",
                                        "application/octet-stream",
                                        "*/*"
                                    )
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryNavy),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("browse_dataset_button")
                        ) {
                            Icon(Icons.Outlined.CloudUpload, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Browse Files")
                        }
                        OutlinedButton(
                            onClick = onLoadSample,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("load_sample_dataset_button")
                        ) {
                            Icon(Icons.Outlined.Dataset, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Sample CSV")
                        }
                    }
                    if (!state.uploadError.isNullOrBlank()) {
                        Spacer(Modifier.height(12.dp))
                        InfoBanner(text = state.uploadError, accentColor = StatusDanger)
                    }
                }
            }
        }

        if (dataset != null) {
            item {
                DashboardCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(dataset.fileName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${String.format(Locale.US, "%.1f", dataset.fileSizeBytes / 1024.0)} KB  •  ${dataset.fileFormat}  •  ${if (dataset.isSampleDataset) "Optional Sample" else "Uploaded File"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusBadge(
                                text = "${dataset.rowCount} × ${dataset.columnCount}",
                                color = PrimaryTeal
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusBadge("${dataset.numericColumns.size} numeric cols", SecondaryBlue)
                            StatusBadge(
                                "${dataset.totalMissingCells} missing cells",
                                if (dataset.totalMissingCells > 0) StatusWarning else StatusSuccess
                            )
                            StatusBadge(
                                "${dataset.duplicateRowCount} duplicate rows",
                                if (dataset.duplicateRowCount > 0) StatusWarning else StatusSuccess
                            )
                        }
                    }
                }
            }

            item {
                DashboardCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        SectionHeader(
                            title = "Column Mapping",
                            subtitle = "Automatically detected compatible fields — tap any chip to remap"
                        )
                        Spacer(Modifier.height(10.dp))
                        SemanticField.entries.forEach { field ->
                            val mapped = dataset.columnMapping[field]
                            var expanded by remember { mutableStateOf(false) }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        field.displayName + if (field.requiredForClustering) " *" else "",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        if (mapped != null) "Mapped to: $mapped" else "Not mapped (optional)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (mapped != null) PrimaryTeal else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Box {
                                    TextButton(onClick = { expanded = true }) {
                                        Text(if (mapped != null) "Change" else "Select")
                                    }
                                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                        DropdownMenuItem(
                                            text = { Text("None / Unmapped") },
                                            onClick = {
                                                onUpdateMapping(field, null)
                                                expanded = false
                                            }
                                        )
                                        dataset.headers.forEach { header ->
                                            DropdownMenuItem(
                                                text = { Text(header) },
                                                onClick = {
                                                    onUpdateMapping(field, header)
                                                    expanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                DashboardCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        SectionHeader(
                            title = "Detected Schema & Types",
                            subtitle = "Profiled from ${dataset.rowCount} customer records"
                        )
                        Spacer(Modifier.height(10.dp))
                        dataset.columnProfiles.forEach { col ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(col.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text(
                                        "${col.uniqueCount} unique • ${col.missingCount} missing" +
                                            if (col.outlierCount > 0) " • ${col.outlierCount} IQR outliers" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusBadge(col.dataType.label, SecondaryBlue)
                            }
                        }
                    }
                }
            }

            item {
                DashboardCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        SectionHeader(
                            title = "Dataset Preview (First 12 Rows)",
                            subtitle = "Scroll horizontally to inspect all columns"
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier
                                        .background(PrimaryNavy.copy(alpha = 0.08f))
                                        .padding(vertical = 8.dp, horizontal = 6.dp)
                                ) {
                                    dataset.headers.forEach { h ->
                                        Text(
                                            text = h,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = PrimaryNavy,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .width(116.dp)
                                                .padding(horizontal = 6.dp)
                                        )
                                    }
                                }
                                dataset.rawRows.take(12).forEachIndexed { rIdx, row ->
                                    Surface(
                                        color = if (rIdx % 2 == 0) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline)
                                    ) {
                                        Row(modifier = Modifier.padding(vertical = 7.dp, horizontal = 6.dp)) {
                                            dataset.headers.indices.forEach { cIdx ->
                                                val v = row.getOrElse(cIdx) { "" }
                                                Text(
                                                    text = v.ifBlank { "—" },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (v.isBlank()) StatusWarning else MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier
                                                        .width(116.dp)
                                                        .padding(horizontal = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = { onNavigate(AppRoute.DATA_CLEANING) },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryTeal),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("proceed_to_cleaning_button")
                        ) {
                            Icon(Icons.Outlined.TableChart, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Proceed to Data Cleaning")
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
