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
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Balance
import androidx.compose.material.icons.outlined.Dataset
import androidx.compose.material.icons.outlined.PersonAddAlt
import androidx.compose.material.icons.outlined.Verified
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
import com.example.data.db.AssessmentEntity
import com.example.model.AppRoute
import com.example.model.LoanWiseSettings
import com.example.model.RiskBand
import com.example.ui.LoanWiseUiState
import com.example.ui.components.EducationalDisclaimerBanner
import com.example.ui.components.FinCard
import com.example.ui.components.GroupedModelComparisonChart
import com.example.ui.components.KpiTile
import com.example.ui.components.RiskBadge
import com.example.ui.components.SectionTitle
import com.example.ui.components.color
import com.example.ui.theme.AccentTeal
import com.example.ui.theme.PrimaryNavy
import com.example.ui.theme.SecondaryBlue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    state: LoanWiseUiState,
    settings: LoanWiseSettings,
    history: List<AssessmentEntity>,
    onNavigate: (AppRoute) -> Unit,
    onOpenHistory: (String) -> Unit
) {
    val summary = state.trainingSummary
    val dateFmt = SimpleDateFormat("dd MMM, HH:mm", Locale.US)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        item {
            EducationalDisclaimerBanner()
        }

        item {
            val previewPainter = if (LocalInspectionMode.current) {
                painterResource(R.drawable.img_loanwise_hero)
            } else null

            FinCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    AsyncImage(
                        model = R.drawable.img_loanwise_hero,
                        contentDescription = "LoanWise AI risk analytics illustration",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Explore Credit Risk Modeling",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Compare real Logistic Regression and Decision Tree models trained on a clearly labeled synthetic dataset, then inspect illustrative risk scores for fictional applicants.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { onNavigate(AppRoute.APPLICANT_INFO) },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryNavy),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("dashboard_new_assessment_button")
                        ) {
                            Icon(Icons.Outlined.PersonAddAlt, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Assess Applicant")
                        }
                        OutlinedButton(
                            onClick = { onNavigate(AppRoute.MODEL_COMPARISON) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("dashboard_compare_models_button")
                        ) {
                            Text("Compare Models")
                        }
                    }
                }
            }
        }

        if (summary != null) {
            val bestAuc = maxOf(summary.logisticRegression.rocAuc, summary.decisionTree.rocAuc)
            val bestModel = if (summary.logisticRegression.rocAuc >= summary.decisionTree.rocAuc) "Logistic Regression" else "Decision Tree"

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiTile(
                        label = "Demo Records",
                        value = "${summary.totalRecords}",
                        subtitle = "${summary.missingValuesImputed} missing imputed",
                        icon = Icons.Outlined.Dataset,
                        accent = PrimaryNavy,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = "Best ROC-AUC",
                        value = String.format(Locale.US, "%.3f", bestAuc),
                        subtitle = bestModel,
                        icon = Icons.Outlined.Verified,
                        accent = AccentTeal,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiTile(
                        label = "LogReg Accuracy",
                        value = String.format(Locale.US, "%.1f%%", summary.logisticRegression.accuracy * 100),
                        subtitle = "Precision ${String.format(Locale.US, "%.1f%%", summary.logisticRegression.precision * 100)}",
                        icon = Icons.Outlined.Assessment,
                        accent = SecondaryBlue,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = "Saved Runs",
                        value = "${history.size}",
                        subtitle = "Persisted in SQLite",
                        icon = Icons.Outlined.Balance,
                        accent = PrimaryNavy,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                FinCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        SectionTitle(
                            title = "Model Performance Snapshot",
                            subtitle = "Evaluated on ${summary.testRecords} held-out synthetic test records",
                            trailing = {
                                TextButton(onClick = { onNavigate(AppRoute.ANALYTICS) }) { Text("Charts") }
                            }
                        )
                        Spacer(Modifier.height(12.dp))
                        GroupedModelComparisonChart(
                            logReg = summary.logisticRegression,
                            decisionTree = summary.decisionTree
                        )
                    }
                }
            }
        }

        item {
            SectionTitle(
                title = "Recent Assessments",
                subtitle = if (history.isEmpty()) "No saved runs yet — assess a fictional applicant" else "Persisted locally via Room SQLite",
                trailing = {
                    if (history.isNotEmpty()) {
                        TextButton(onClick = { onNavigate(AppRoute.ASSESSMENT_HISTORY) }) { Text("View All") }
                    }
                }
            )
        }

        if (history.isEmpty()) {
            item {
                FinCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Your assessment history is empty.", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Enter fictional borrower details or pick a preset profile in Applicant Information to run real ML inference and save the result.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(history.take(3), key = { it.id }) { e ->
                val band = runCatching { RiskBand.valueOf(e.riskBand) }.getOrDefault(RiskBand.MODERATE)
                FinCard(onClick = { onOpenHistory(e.id) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(e.applicantLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${settings.currencySymbol}${String.format(Locale.US, "%,.0f", e.requestedLoanAmount)} • ${e.loanTermMonths} mo • ${dateFmt.format(Date(e.timestampMillis))}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        RiskBadge("${e.riskScore100}/100", band.color())
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = "Open assessment", tint = AccentTeal)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
