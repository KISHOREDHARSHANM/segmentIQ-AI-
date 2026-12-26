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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.example.data.db.AssessmentEntity
import com.example.model.AppRoute
import com.example.model.LoanWiseSettings
import com.example.model.RiskBand
import com.example.ui.LoanWiseUiState
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.FinCard
import com.example.ui.components.RiskBadge
import com.example.ui.components.color
import com.example.ui.theme.AccentTeal
import com.example.ui.theme.PrimaryNavy
import com.example.ui.theme.RiskHighCoral
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
    state: LoanWiseUiState,
    settings: LoanWiseSettings,
    history: List<AssessmentEntity>,
    onSearchChange: (String) -> Unit,
    onFilterChange: (RiskBand?) -> Unit,
    onOpenRecord: (String) -> Unit,
    onDeleteRecord: (String) -> Unit,
    onNavigate: (AppRoute) -> Unit
) {
    var pendingDelete by remember { mutableStateOf<AssessmentEntity?>(null) }
    val fmt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US)

    pendingDelete?.let { record ->
        ConfirmDialog(
            title = "Delete Assessment?",
            message = "Remove '${record.applicantLabel}' from local SQLite history? This cannot be undone.",
            onConfirm = {
                onDeleteRecord(record.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }

    val filtered = history.filter { e ->
        val matchesBand = state.historyRiskFilter == null || e.riskBand == state.historyRiskFilter.name
        val q = state.historySearch.trim().lowercase(Locale.US)
        val matchesQuery = q.isEmpty() ||
            e.applicantLabel.lowercase(Locale.US).contains(q) ||
            e.modelUsed.lowercase(Locale.US).contains(q) ||
            e.employmentType.lowercase(Locale.US).contains(q)
        matchesBand && matchesQuery
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = state.historySearch,
                    onValueChange = onSearchChange,
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    placeholder = { Text("Search applicant, model, or employment...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("history_search_input")
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = state.historyRiskFilter == null,
                        onClick = { onFilterChange(null) },
                        label = { Text("All (${history.size})") }
                    )
                    RiskBand.entries.forEach { band ->
                        val count = history.count { it.riskBand == band.name }
                        FilterChip(
                            selected = state.historyRiskFilter == band,
                            onClick = { onFilterChange(band) },
                            label = { Text("${band.name.lowercase(Locale.US).replaceFirstChar { it.uppercase() }} ($count)") }
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                FinCard {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Outlined.History, contentDescription = null, tint = AccentTeal)
                        Text(
                            if (history.isEmpty()) "No saved assessments yet" else "No matching records",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            if (history.isEmpty()) "Assessments persist in SQLite across app restarts." else "Try adjusting your search or risk band filter.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (history.isEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Button(
                                onClick = { onNavigate(AppRoute.APPLICANT_INFO) },
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryNavy),
                                modifier = Modifier.height(48.dp)
                            ) { Text("Run First Assessment") }
                        }
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { e ->
                val band = runCatching { RiskBand.valueOf(e.riskBand) }.getOrDefault(RiskBand.MODERATE)
                FinCard(onClick = { onOpenRecord(e.id) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(e.applicantLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${settings.currencySymbol}${String.format(Locale.US, "%,.0f", e.requestedLoanAmount)} • ${e.loanTermMonths} mo • ${e.modelUsed.replace("_", " ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "DTI ${String.format(Locale.US, "%.1f%%", e.debtToIncomeRatio)} • ${fmt.format(Date(e.timestampMillis))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(6.dp))
                            RiskBadge("Score ${e.riskScore100}/100 • ${band.name}", band.color())
                        }
                        IconButton(
                            onClick = { pendingDelete = e },
                            modifier = Modifier.testTag("delete_assessment_${e.id}")
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete ${e.applicantLabel}", tint = RiskHighCoral)
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
