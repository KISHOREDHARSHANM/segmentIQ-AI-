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
import com.example.data.db.AssessmentEntity
import com.example.export.LoanCsvExporter
import com.example.ui.LoanWiseUiState
import com.example.ui.components.EducationalDisclaimerBanner
import com.example.ui.components.FinCard
import com.example.ui.components.SectionTitle
import com.example.ui.theme.AccentTeal
import com.example.ui.theme.PrimaryNavy
import com.example.ui.theme.RiskLowGreen
import java.util.Locale

@Composable
fun ReportsScreen(
    state: LoanWiseUiState,
    history: List<AssessmentEntity>,
    historyCsvBytes: () -> ByteArray,
    modelsCsvBytes: () -> ByteArray?,
    pdfBytes: () -> ByteArray?,
    onShareCsv: () -> Unit,
    onSharePdf: () -> Unit
) {
    val context = LocalContext.current
    var feedback by remember { mutableStateOf<String?>(null) }

    val saveHistoryCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            feedback = LoanCsvExporter.writeToUri(context, uri, historyCsvBytes()).fold(
                onSuccess = { "Saved assessment history CSV (${history.size} records)." },
                onFailure = { "Export failed: ${it.message}" }
            )
        }
    }

    val saveModelsCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            val bytes = modelsCsvBytes() ?: return@rememberLauncherForActivityResult
            feedback = LoanCsvExporter.writeToUri(context, uri, bytes).fold(
                onSuccess = { "Saved ML model evaluation metrics CSV." },
                onFailure = { "Export failed: ${it.message}" }
            )
        }
    }

    val savePdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) {
            val bytes = pdfBytes() ?: return@rememberLauncherForActivityResult
            feedback = LoanCsvExporter.writeToUri(context, uri, bytes).fold(
                onSuccess = { "Saved styled PDF educational report." },
                onFailure = { "Export failed: ${it.message}" }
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

        item {
            EducationalDisclaimerBanner(
                text = "Every exported CSV and PDF includes an explicit educational disclaimer marking outputs as synthetic demonstration scores."
            )
        }

        feedback?.let { msg ->
            item { EducationalDisclaimerBanner(text = msg, isAmber = false) }
        }

        item {
            FinCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionTitle(
                        title = "CSV Exports",
                        subtitle = "Download structured records or share directly"
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { saveHistoryCsv.launch("loanwise_assessments.csv") },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryNavy),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("export_history_csv_button")
                        ) {
                            Icon(Icons.Outlined.Description, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("History CSV")
                        }
                        OutlinedButton(
                            onClick = onShareCsv,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("share_history_csv_button")
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Share CSV")
                        }
                    }
                    OutlinedButton(
                        onClick = { saveModelsCsv.launch("loanwise_model_metrics.csv") },
                        enabled = state.trainingSummary != null,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("export_models_csv_button")
                    ) {
                        Text("Save Model Comparison Metrics CSV")
                    }
                }
            }
        }

        item {
            FinCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionTitle(
                        title = "PDF Summary & Printing",
                        subtitle = "Formatted report containing metrics, disclaimer, and history"
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { savePdf.launch("loanwise_educational_report.pdf") },
                            enabled = state.trainingSummary != null,
                            colors = ButtonDefaults.buttonColors(containerColor = AccentTeal),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("export_pdf_report_button")
                        ) {
                            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Save PDF")
                        }
                        OutlinedButton(
                            onClick = onSharePdf,
                            enabled = state.trainingSummary != null,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("share_pdf_report_button")
                        ) {
                            Text("Share PDF")
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            pdfBytes()?.let { LoanCsvExporter.printPdf(context, it) }
                        },
                        enabled = state.trainingSummary != null,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("print_report_button")
                    ) {
                        Icon(Icons.Outlined.Print, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Print Educational Report")
                    }
                }
            }
        }

        state.trainingSummary?.let { s ->
            item {
                FinCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SectionTitle(title = "Export Summary Preview", subtitle = s.engineSource)
                        Text("• Demonstration dataset records: ${s.totalRecords} (${s.trainRecords} train / ${s.testRecords} test)", style = MaterialTheme.typography.bodySmall)
                        Text("• Logistic Regression: Acc ${String.format(Locale.US, "%.1f%%", s.logisticRegression.accuracy * 100)} | ROC-AUC ${String.format(Locale.US, "%.3f", s.logisticRegression.rocAuc)}", style = MaterialTheme.typography.bodySmall)
                        Text("• Decision Tree: Acc ${String.format(Locale.US, "%.1f%%", s.decisionTree.accuracy * 100)} | ROC-AUC ${String.format(Locale.US, "%.3f", s.decisionTree.rocAuc)}", style = MaterialTheme.typography.bodySmall)
                        Text("• Saved applicant assessments included: ${history.size}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = RiskLowGreen)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
