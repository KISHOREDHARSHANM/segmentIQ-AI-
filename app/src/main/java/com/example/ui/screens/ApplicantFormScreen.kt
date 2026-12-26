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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.ml.SyntheticDataset
import com.example.model.ApplicantInput
import com.example.model.CreditHistoryStatus
import com.example.model.EmploymentType
import com.example.model.LoanWiseSettings
import com.example.model.MlModelType
import com.example.model.PropertyOwnership
import com.example.ui.LoanWiseUiState
import com.example.ui.components.EducationalDisclaimerBanner
import com.example.ui.components.FinCard
import com.example.ui.components.SectionTitle
import com.example.ui.theme.AccentTeal
import com.example.ui.theme.PrimaryNavy

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ApplicantFormScreen(
    state: LoanWiseUiState,
    settings: LoanWiseSettings,
    onUpdateForm: ((ApplicantInput) -> ApplicantInput) -> Unit,
    onApplyPreset: (SyntheticDataset.FictionalPreset) -> Unit,
    onSelectModel: (MlModelType) -> Unit,
    onSubmit: () -> Unit
) {
    val form = state.applicantInput
    val errors = state.formErrors

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        item {
            EducationalDisclaimerBanner(
                text = "Use fictional demonstration data only. Do not enter real personal or sensitive financial details."
            )
        }

        item {
            FinCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionTitle(
                        title = "Load Fictional Preset",
                        subtitle = "Quickly explore contrasting synthetic borrower profiles"
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SyntheticDataset.presets.forEach { preset ->
                            FilterChip(
                                selected = form.applicantLabel == preset.applicantLabel,
                                onClick = { onApplyPreset(preset) },
                                label = { Text(preset.title.substringBefore(" (")) }
                            )
                        }
                    }
                }
            }
        }

        item {
            FinCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionTitle(
                        title = "Applicant Financial Profile",
                        subtitle = "All numeric fields are validated before inference"
                    )

                    OutlinedTextField(
                        value = form.applicantLabel,
                        onValueChange = { v -> onUpdateForm { it.copy(applicantLabel = v) } },
                        label = { Text("Fictional Name / Reference ID *") },
                        supportingText = { Text(errors.applicantLabel ?: "e.g., Maya Lin (Demo) or CASE-104") },
                        isError = errors.applicantLabel != null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("applicant_label_input")
                    )

                    OutlinedTextField(
                        value = form.annualIncome,
                        onValueChange = { v -> onUpdateForm { it.copy(annualIncome = v) } },
                        label = { Text("Annual Income (${settings.currencySymbol}) *") },
                        supportingText = { Text(errors.annualIncome ?: "Gross yearly income before taxes") },
                        isError = errors.annualIncome != null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("annual_income_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = form.requestedLoanAmount,
                            onValueChange = { v -> onUpdateForm { it.copy(requestedLoanAmount = v) } },
                            label = { Text("Loan Amount (${settings.currencySymbol}) *") },
                            supportingText = { Text(errors.requestedLoanAmount ?: "Min 500") },
                            isError = errors.requestedLoanAmount != null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("loan_amount_input")
                        )
                        OutlinedTextField(
                            value = form.loanTermMonths,
                            onValueChange = { v -> onUpdateForm { it.copy(loanTermMonths = v) } },
                            label = { Text("Term (Months) *") },
                            supportingText = { Text(errors.loanTermMonths ?: "6 – 360 mo") },
                            isError = errors.loanTermMonths != null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("loan_term_input")
                        )
                    }

                    OutlinedTextField(
                        value = form.existingMonthlyDebt,
                        onValueChange = { v -> onUpdateForm { it.copy(existingMonthlyDebt = v) } },
                        label = { Text("Existing Monthly Debt (${settings.currencySymbol}) *") },
                        supportingText = { Text(errors.existingMonthlyDebt ?: "Total recurring monthly debt payments (0 if none)") },
                        isError = errors.existingMonthlyDebt != null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("monthly_debt_input")
                    )

                    Text("Credit History *", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CreditHistoryStatus.entries.forEach { status ->
                            FilterChip(
                                selected = form.creditHistory == status,
                                onClick = { onUpdateForm { it.copy(creditHistory = status) } },
                                label = { Text(status.label) }
                            )
                        }
                    }

                    Text("Employment Type *", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EmploymentType.entries.forEach { type ->
                            FilterChip(
                                selected = form.employmentType == type,
                                onClick = { onUpdateForm { it.copy(employmentType = type) } },
                                label = { Text(type.label) }
                            )
                        }
                    }

                    Text("Property Ownership *", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PropertyOwnership.entries.forEach { own ->
                            FilterChip(
                                selected = form.propertyOwnership == own,
                                onClick = { onUpdateForm { it.copy(propertyOwnership = own) } },
                                label = { Text(own.label) }
                            )
                        }
                    }

                    Text("Select ML Model", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MlModelType.entries.forEach { model ->
                            FilterChip(
                                selected = state.selectedModel == model,
                                onClick = { onSelectModel(model) },
                                label = { Text(model.label) }
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = onSubmit,
                        enabled = !state.isAnalyzing,
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryNavy),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("run_risk_analysis_button")
                    ) {
                        if (state.isAnalyzing) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Running ML Inference...")
                        } else {
                            Icon(Icons.Outlined.Calculate, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Run Illustrative Risk Analysis")
                        }
                    }
                    Text(
                        "Result is persisted automatically to local SQLite Assessment History.",
                        style = MaterialTheme.typography.labelSmall,
                        color = AccentTeal
                    )
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
