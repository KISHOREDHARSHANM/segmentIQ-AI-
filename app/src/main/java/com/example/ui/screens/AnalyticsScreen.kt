package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ui.LoanWiseUiState
import com.example.ui.components.EducationalDisclaimerBanner
import com.example.ui.components.FeatureImportanceBarChart
import com.example.ui.components.FinCard
import com.example.ui.components.RocCurveComparisonChart
import com.example.ui.components.SectionTitle
import com.example.ui.components.SimpleDistributionHistogram
import com.example.ui.theme.AccentTeal
import com.example.ui.theme.SecondaryBlue
import java.util.Locale

@Composable
fun AnalyticsScreen(state: LoanWiseUiState) {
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
                text = "All curves, coefficients, and distributions below are computed directly from the held-out synthetic demonstration dataset (${summary?.totalRecords ?: 420} records)."
            )
        }

        if (summary == null) {
            item { Text("Loading model analytics...", style = MaterialTheme.typography.bodyMedium) }
            return@LazyColumn
        }

        item {
            FinCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionTitle(
                        title = "ROC Curve Comparison",
                        subtitle = "Receiver Operating Characteristic — dashed line shows random baseline"
                    )
                    Spacer(Modifier.height(10.dp))
                    RocCurveComparisonChart(
                        logRegCurve = summary.logisticRegression.rocCurve,
                        treeCurve = summary.decisionTree.rocCurve,
                        logRegAuc = summary.logisticRegression.rocAuc,
                        treeAuc = summary.decisionTree.rocAuc
                    )
                }
            }
        }

        item {
            FinCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionTitle(
                        title = "Logistic Regression Coefficients",
                        subtitle = "Standardized weights (+ increases risk signal, − decreases risk signal)"
                    )
                    Spacer(Modifier.height(10.dp))
                    FeatureImportanceBarChart(items = summary.logisticRegression.featureImportances)
                }
            }
        }

        item {
            FinCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionTitle(
                        title = "Decision Tree Feature Importance",
                        subtitle = "Normalized Gini impurity reduction across splits (%)"
                    )
                    Spacer(Modifier.height(10.dp))
                    FeatureImportanceBarChart(
                        items = summary.decisionTree.featureImportances,
                        unitSuffix = "%"
                    )
                }
            }
        }

        item {
            FinCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionTitle(
                        title = "Test-Set Risk Score Distribution",
                        subtitle = "Logistic Regression predicted probability (%) across ${summary.testRecords} records"
                    )
                    Spacer(Modifier.height(10.dp))
                    SimpleDistributionHistogram(
                        values = summary.riskProbabilityHistogramLogReg,
                        barColor = SecondaryBlue,
                        xAxisLabel = "Illustrative Risk Score (%)",
                        unitSuffix = "%"
                    )
                }
            }
        }

        item {
            FinCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionTitle(
                        title = "Synthetic Debt-to-Income Ratio",
                        subtitle = "Elevated risk prevalence in dataset: ${String.format(Locale.US, "%.1f%%", summary.elevatedRiskRate)}"
                    )
                    Spacer(Modifier.height(10.dp))
                    SimpleDistributionHistogram(
                        values = summary.dtiDistribution,
                        barColor = AccentTeal,
                        xAxisLabel = "Existing Debt / Monthly Income (%)",
                        unitSuffix = "%"
                    )
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
