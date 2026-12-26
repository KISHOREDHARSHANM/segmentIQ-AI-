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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.LoanWiseSettings
import com.example.model.MlModelType
import com.example.ui.LoanWiseUiState
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.EducationalDisclaimerBanner
import com.example.ui.components.FinCard
import com.example.ui.components.SectionTitle
import com.example.ui.theme.PrimaryNavy
import com.example.ui.theme.RiskHighCoral

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsAboutScreen(
    state: LoanWiseUiState,
    settings: LoanWiseSettings,
    onUpdateSettings: ((LoanWiseSettings) -> LoanWiseSettings) -> Unit,
    onPingBackend: (String) -> Unit,
    onClearHistory: () -> Unit
) {
    var urlDraft by remember(settings.remoteBackendUrl) { mutableStateOf(settings.remoteBackendUrl) }
    var confirmClear by remember { mutableStateOf(false) }

    if (confirmClear) {
        ConfirmDialog(
            title = "Clear All Saved Assessments?",
            message = "Delete every assessment stored in the local SQLite database? This action cannot be undone.",
            confirmLabel = "Clear All",
            onConfirm = {
                onClearHistory()
                confirmClear = false
            },
            onDismiss = { confirmClear = false }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        item {
            FinCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionTitle(title = "Preferences", subtitle = "Customize theme, currency, and default classifier")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Dark Theme", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text("Switch between light banking and dark mode", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = settings.darkMode,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(darkMode = v) } }
                        )
                    }
                    Text("Currency Symbol", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("$", "₹", "€", "£").forEach { sym ->
                            FilterChip(
                                selected = settings.currencySymbol == sym,
                                onClick = { onUpdateSettings { it.copy(currencySymbol = sym) } },
                                label = { Text(sym) }
                            )
                        }
                    }
                    Text("Default ML Model", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MlModelType.entries.forEach { m ->
                            FilterChip(
                                selected = settings.defaultModel == m,
                                onClick = { onUpdateSettings { it.copy(defaultModel = m) } },
                                label = { Text(m.label) }
                            )
                        }
                    }
                }
            }
        }

        item {
            FinCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionTitle(
                        title = "Companion Python FastAPI Backend",
                        subtitle = "Optional Scikit-learn + Pandas + SQLite service bundled in /backend"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Use Remote FastAPI Inference", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text("Automatically falls back to real on-device Kotlin ML if unreachable", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = settings.useRemoteBackend,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(useRemoteBackend = v) } }
                        )
                    }
                    OutlinedTextField(
                        value = urlDraft,
                        onValueChange = {
                            urlDraft = it
                            onUpdateSettings { s -> s.copy(remoteBackendUrl = it) }
                        },
                        label = { Text("FastAPI Base URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("backend_url_input")
                    )
                    OutlinedButton(
                        onClick = { onPingBackend(urlDraft) },
                        enabled = !state.isPingingBackend,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ping_backend_button")
                    ) {
                        if (state.isPingingBackend) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        else Icon(Icons.Outlined.NetworkCheck, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Test Backend Connection")
                    }
                    state.backendPingMessage?.let { msg ->
                        EducationalDisclaimerBanner(text = msg, isAmber = !msg.startsWith("Connected"))
                    }
                }
            }
        }

        item {
            FinCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionTitle(title = "Local SQLite Storage", subtitle = "Delete saved demonstration assessments")
                    Button(
                        onClick = { confirmClear = true },
                        colors = ButtonDefaults.buttonColors(containerColor = RiskHighCoral),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("clear_history_button")
                    ) {
                        Icon(Icons.Outlined.DeleteForever, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Clear Assessment History")
                    }
                }
            }
        }

        item {
            FinCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("About LoanWise AI", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PrimaryNavy)
                    Text(
                        "Intelligent Loan Risk Analysis Platform — Educational Edition.\n\n" +
                            "• Models: L2-regularized Logistic Regression & CART Decision Tree Classifier (max depth 5)\n" +
                            "• Dataset: 420 deterministic synthetic records with intentional missing values (~3%) imputed via median/mode\n" +
                            "• Storage: Local SQLite database (Room)\n" +
                            "• Companion API: Python FastAPI + Pandas + Scikit-learn + SQLite in /backend\n\n" +
                            "Important Notice: This is an educational machine learning project. Synthetic model outputs must NOT be used for real lending decisions. Independent validation, fairness auditing, security review, and legal compliance are required before any real-world deployment.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
