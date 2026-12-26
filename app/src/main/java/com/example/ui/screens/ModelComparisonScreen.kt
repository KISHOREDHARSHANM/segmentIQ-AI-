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
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.ModelMetrics
import com.example.ui.LoanWiseUiState
import com.example.ui.components.ConfusionMatrixGrid
import com.example.ui.components.EducationalDisclaimerBanner
import com.example.ui.components.FinCard
import com.example.ui.components.GroupedModelComparisonChart
import com.example.ui.components.SectionTitle
import com.example.ui.theme.AccentTeal
import com.example.ui.theme.PrimaryNavy
import java.util.Locale

@Composable
fun ModelComparisonScreen(
    state: LoanWiseUiState,
    onRetrain: () -> Unit
) {
    val summary = state.trainingSummary

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        item {
            EducationalDisclaimerBanner(
                text = "Both classifiers are trained and evaluated on a deterministic synthetic split (75% train / 25% stratified test) with missing-value imputation and leak-free StandardScaler."
            )
        }

        if (summary == null) {
            item { Text("Training models on synthetic demonstration dataset...", style = MaterialTheme.typography.bodyMedium) }
            return@LazyColumn
        }

        item {
            FinCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionTitle(
                        title = "Logistic Regression vs Decision Tree",
                        subtitle = "${summary.trainRecords} train • ${summary.testRecords} test • ${summary.missingValuesImputed} missing values imputed"
                    )
                    GroupedModelComparisonChart(
                        logReg = summary.logisticRegression,
                        decisionTree = summary.decisionTree
                    )
                    Button(
                        onClick = onRetrain,
                        enabled = !state.isTraining,
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryNavy),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("retrain_models_button")
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (state.isTraining) "Training..." else "Retrain & Re-evaluate Models")
                    }
                }
            }
        }

        item {
            FinCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionTitle(title = "Side-by-Side Metrics Table", subtitle = "Computed directly on held-out test set")
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text("Metric", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.2f))
                        Text("LogReg", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = PrimaryNavy, modifier = Modifier.weight(1f))
                        Text("Decision Tree", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AccentTeal, modifier = Modifier.weight(1f))
                    }
                    HorizontalDivider()
                    MetricCompareRow("Accuracy", summary.logisticRegression.accuracy, summary.decisionTree.accuracy)
                    MetricCompareRow("Precision", summary.logisticRegression.precision, summary.decisionTree.precision)
                    MetricCompareRow("Recall", summary.logisticRegression.recall, summary.decisionTree.recall)
                    MetricCompareRow("F1-Score", summary.logisticRegression.f1Score, summary.decisionTree.f1Score)
                    MetricCompareRow("ROC-AUC", summary.logisticRegression.rocAuc, summary.decisionTree.rocAuc, isPercent = false)
                }
            }
        }

        item {
            FinCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    SectionTitle(title = "Confusion Matrices", subtitle = "Threshold = 0.50 on synthetic test set")
                    ConfusionMatrixGrid("Logistic Regression (L2)", summary.logisticRegression.confusionMatrix)
                    ConfusionMatrixGrid("Decision Tree Classifier (CART, max_depth=5)", summary.decisionTree.confusionMatrix)
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun MetricCompareRow(label: String, lr: Double, dt: Double, isPercent: Boolean = true) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1.2f))
        Text(
            if (isPercent) String.format(Locale.US, "%.1f%%", lr * 100) else String.format(Locale.US, "%.3f", lr),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = PrimaryNavy,
            modifier = Modifier.weight(1f)
        )
        Text(
            if (isPercent) String.format(Locale.US, "%.1f%%", dt * 100) else String.format(Locale.US, "%.3f", dt),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = AccentTeal,
            modifier = Modifier.weight(1f)
        )
    }
}
