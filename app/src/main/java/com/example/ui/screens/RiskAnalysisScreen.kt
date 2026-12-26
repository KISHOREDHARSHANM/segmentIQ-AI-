package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AppRoute
import com.example.model.LoanWiseSettings
import com.example.ui.LoanWiseUiState
import com.example.ui.components.ContributionRow
import com.example.ui.components.EducationalDisclaimerBanner
import com.example.ui.components.FinCard
import com.example.ui.components.IllustrativeRiskGauge
import com.example.ui.components.SectionTitle
import com.example.ui.components.color
import com.example.ui.theme.PrimaryNavy
import com.example.ui.theme.SecondaryBlue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RiskAnalysisScreen(
    state: LoanWiseUiState,
    settings: LoanWiseSettings,
    onNavigate: (AppRoute) -> Unit
) {
    val result = state.latestResult
    val dateFmt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        item {
            EducationalDisclaimerBanner(
                text = "This educational model output is an illustrative statistical alignment score — NEVER an actual loan approval, rejection, or creditworthiness determination."
            )
        }

        if (result == null) {
            item {
                FinCard {
                    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("No Risk Assessment Yet", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Submit a fictional applicant profile in Applicant Information to inspect an illustrative score, feature contributions, and model limitations.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { onNavigate(AppRoute.APPLICANT_INFO) },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryNavy),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("Go to Applicant Form")
                        }
                    }
                }
            }
            return@LazyColumn
        }

        item {
            FinCard {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(result.applicantLabel, style = MaterialTheme.typography.titleLarge)
                            Text(
                                "Model: ${result.modelUsed.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = SecondaryBlue,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Text(
                            dateFmt.format(Date(result.timestampMillis)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IllustrativeRiskGauge(
                        score100 = result.riskScore100,
                        color = result.riskBand.color(),
                        label = result.riskBand.label
                    )

                    Text(
                        result.riskBand.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Engine: ${result.engineSource}  •  Raw Model Probability: ${String.format(Locale.US, "%.1f%%", result.riskProbability * 100)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            FinCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionTitle(title = "Derived Financial Ratios", subtitle = "Computed directly from applicant inputs")
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        RatioTile("Debt-to-Income", String.format(Locale.US, "%.1f%%", result.debtToIncomeRatio))
                        RatioTile("Loan-to-Income", String.format(Locale.US, "%.2fx", result.loanToIncomeRatio))
                        RatioTile("Est. Monthly*", "${settings.currencySymbol}${String.format(Locale.US, "%,.0f", result.estimatedMonthlyPayment)}")
                    }
                    Text(
                        "*Illustrative amortizing estimate assuming 9.5% APR over ${result.loanTermMonths} months for educational context only.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            FinCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionTitle(
                        title = "Explanation of Model Output",
                        subtitle = "Top factors shifting this illustrative score vs synthetic training mean"
                    )
                    Spacer(Modifier.height(8.dp))
                    result.contributions.forEachIndexed { idx, contrib ->
                        ContributionRow(contrib)
                        if (idx < result.contributions.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                        }
                    }
                }
            }
        }

        item {
            FinCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionTitle(title = "Model Limitations & Governance", subtitle = "Why this output cannot be used for real lending")
                    result.limitations.forEach { line ->
                        Text("• $line", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { onNavigate(AppRoute.APPLICANT_INFO) },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryNavy),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("results_assess_another_button")
                ) {
                    Text("Assess Another")
                }
                OutlinedButton(
                    onClick = { onNavigate(AppRoute.REPORTS) },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("results_export_button")
                ) {
                    Text("Export CSV / PDF")
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun RatioTile(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PrimaryNavy)
    }
}
