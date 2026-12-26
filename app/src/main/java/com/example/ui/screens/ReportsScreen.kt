package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.export.ReportExporter
import com.example.model.AppRoute
import com.example.model.AppSettings
import com.example.ui.MainUiState
import com.example.ui.components.DashboardCard
import com.example.ui.components.InfoBanner
import com.example.ui.components.SectionHeader
import com.example.ui.theme.PrimaryNavy
import com.example.ui.theme.PrimaryTeal
import com.example.ui.theme.SecondaryBlue
import com.example.ui.theme.StatusSuccess
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ReportsScreen(
    state: MainUiState,
    settings: AppSettings,
    onShareCsv: (Boolean) -> Unit,
    onSharePdf: () -> Unit,
    buildAssignmentsCsvBytes: () -> ByteArray?,
    buildSummaryCsvBytes: () -> ByteArray?,
    buildPdfBytes: () -> ByteArray?,
    onNavigate: (AppRoute) -> Unit
) {
    val context = LocalContext.current
    val result = state.segmentationResult
    var saveFeedback by remember { mutableStateOf<String?>(null) }

    val saveAssignmentsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            val bytes = buildAssignmentsCsvBytes() ?: return@rememberLauncherForActivityResult
            saveFeedback = ReportExporter.writeToUri(context, uri, bytes).fold(
                onSuccess = { "Saved customer segment assignments CSV." },
                onFailure = { "Save failed: ${it.message}" }
            )
        }
    }

    val saveSummaryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            val bytes = buildSummaryCsvBytes() ?: return@rememberLauncherForActivityResult
            saveFeedback = ReportExporter.writeToUri(context, uri, bytes).fold(
                onSuccess = { "Saved segment summaries CSV." },
                onFailure = { "Save failed: ${it.message}" }
            )
        }
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            val bytes = buildPdfBytes() ?: return@rememberLauncherForActivityResult
            saveFeedback = ReportExporter.writeToUri(context, uri, bytes).fold(
                onSuccess = { "Saved styled PDF analytical report." },
                onFailure = { "Save failed: ${it.message}" }
            )
        }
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
                        InfoBanner("Complete a segmentation run first to export customer assignments (CSV), segment summaries (CSV), styled PDF reports, or print directly.")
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

        saveFeedback?.let { msg ->
            item { InfoBanner(msg, accentColor = StatusSuccess) }
        }

        item {
            DashboardCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Export & Print Reports",
                        subtitle = "Generate real files directly from your clustering output"
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { savePdfLauncher.launch("segmentiq_report_${result.k}_clusters.pdf") },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryNavy),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_pdf_button")
                        ) {
                            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Save PDF")
                        }
                        OutlinedButton(
                            onClick = onSharePdf,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("share_pdf_button")
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Share PDF")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { saveAssignmentsLauncher.launch("segmentiq_assignments.csv") },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryTeal),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_assignments_csv_button")
                        ) {
                            Icon(Icons.Outlined.Description, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Assignments CSV")
                        }
                        OutlinedButton(
                            onClick = { onShareCsv(false) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("share_csv_button")
                        ) {
                            Text("Share CSV")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { saveSummaryLauncher.launch("segmentiq_summary.csv") },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_summary_csv_button")
                        ) {
                            Text("Summary CSV")
                        }
                        OutlinedButton(
                            onClick = {
                                ReportExporter.printReport(
                                    context = context,
                                    result = result,
                                    cleaned = state.cleanedDataset,
                                    currencySymbol = settings.currencySymbol
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("print_report_button")
                        ) {
                            Icon(Icons.Outlined.Print, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Print Report")
                        }
                    }
                }
            }
        }

        val dateFmt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US)
        item {
            DashboardCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(
                        title = "Executive Report Preview",
                        subtitle = dateFmt.format(Date(result.timestampMillis))
                    )
                    Text("Analysis: ${result.analysisName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text("Dataset: ${result.datasetName} (${result.totalCustomers} customers)", style = MaterialTheme.typography.bodySmall)
                    Text("Engine: ${result.engineSource}", style = MaterialTheme.typography.bodySmall, color = SecondaryBlue)
                    Text(
                        "Metrics: K=${result.k} (Rec: ${result.recommendedK}) • Silhouette ${String.format(Locale.US, "%.3f", result.silhouetteScore)} • Inertia ${String.format(Locale.US, "%.1f", result.inertia)} • Iterations ${result.iterationsRun}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "Features: ${result.usedFeatures.joinToString(", ")} • StandardScaler: ${if (result.normalized) "On" else "Off"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    state.cleanedDataset?.let { cleaned ->
                        Text(
                            "Preprocessing: ${cleaned.originalRowCount} -> ${cleaned.rowCount} rows | ${cleaned.duplicatesRemoved} duplicates removed | ${cleaned.missingCellsHandled} missing handled | ${cleaned.outliersHandled} outliers handled",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("Segments Included:", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    result.segments.forEach { seg ->
                        Text(
                            "• ${seg.name}: ${seg.customerCount} customers (${String.format(Locale.US, "%.1f%%", seg.percentage)}) — ${seg.ruleExplanation}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
