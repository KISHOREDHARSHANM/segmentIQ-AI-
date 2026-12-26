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
import androidx.compose.material3.Slider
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
import com.example.model.AppSettings
import com.example.ui.MainUiState
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.DashboardCard
import com.example.ui.components.InfoBanner
import com.example.ui.components.SectionHeader
import com.example.ui.theme.PrimaryNavy
import com.example.ui.theme.PrimaryTeal
import com.example.ui.theme.StatusDanger
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: MainUiState,
    settings: AppSettings,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onPingRemote: (String) -> Unit,
    onClearAllData: () -> Unit
) {
    var urlDraft by remember(settings.remoteBackendUrl) { mutableStateOf(settings.remoteBackendUrl) }
    var nameDraft by remember(settings.analystName) { mutableStateOf(settings.analystName) }
    var confirmClear by remember { mutableStateOf(false) }

    if (confirmClear) {
        ConfirmActionDialog(
            title = "Clear All Local Data?",
            message = "This will remove the active dataset, clustering results, and all saved analysis history records from this device.",
            confirmText = "Clear All",
            onConfirm = {
                onClearAllData()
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
            DashboardCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(title = "Appearance & Profile", subtitle = "Customize workspace preferences")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Dark Theme", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text("Switch between crisp light SaaS and dark slate mode", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = settings.darkMode,
                            onCheckedChange = { checked -> onUpdateSettings { it.copy(darkMode = checked) } }
                        )
                    }
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = {
                            nameDraft = it
                            onUpdateSettings { s -> s.copy(analystName = it) }
                        },
                        label = { Text("Analyst Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Currency Symbol", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("$", "₹", "€", "£").forEach { symbol ->
                            FilterChip(
                                selected = settings.currencySymbol == symbol,
                                onClick = { onUpdateSettings { it.copy(currencySymbol = symbol) } },
                                label = { Text(symbol) }
                            )
                        }
                    }
                }
            }
        }

        item {
            DashboardCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = "Clustering Defaults", subtitle = "Applied when uploading new datasets")
                    Text("Default Cluster Count (K): ${settings.defaultClusterCount}", style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = settings.defaultClusterCount.toFloat(),
                        onValueChange = { v -> onUpdateSettings { it.copy(defaultClusterCount = v.roundToInt()) } },
                        valueRange = 2f..8f,
                        steps = 5
                    )
                    Text("Max File Upload Limit: ${settings.maxUploadSizeMb} MB", style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = settings.maxUploadSizeMb.toFloat(),
                        onValueChange = { v -> onUpdateSettings { it.copy(maxUploadSizeMb = v.roundToInt()) } },
                        valueRange = 5f..50f,
                        steps = 8
                    )
                }
            }
        }

        item {
            DashboardCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Companion Python FastAPI Backend",
                        subtitle = "Optional Scikit-learn remote ML service (source bundled in /backend)"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Use Remote FastAPI Engine", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text("Falls back cleanly to on-device Kotlin K-Means++ if unreachable", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = settings.useRemoteBackend,
                            onCheckedChange = { checked -> onUpdateSettings { it.copy(useRemoteBackend = checked) } }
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
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = { onPingRemote(urlDraft) },
                        enabled = !state.isPingingRemote,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("test_fastapi_connection_button")
                    ) {
                        if (state.isPingingRemote) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Outlined.NetworkCheck, contentDescription = null)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text("Test Backend Health")
                    }
                    state.remotePingStatus?.let { status ->
                        InfoBanner(
                            text = status,
                            accentColor = if (status.startsWith("Connected")) PrimaryTeal else StatusDanger
                        )
                    }
                }
            }
        }

        item {
            DashboardCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = "Privacy & Local Data Control", subtitle = "No customer records leave this device unless remote backend is enabled")
                    Button(
                        onClick = { confirmClear = true },
                        colors = ButtonDefaults.buttonColors(containerColor = StatusDanger),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("clear_all_data_button")
                    ) {
                        Icon(Icons.Outlined.DeleteForever, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Delete All Datasets & History")
                    }
                }
            }
        }

        item {
            DashboardCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("SegmentIQ AI", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PrimaryNavy)
                    Text(
                        "Customer Segmentation & Business Intelligence Platform\nOn-Device Engine: Kotlin K-Means++ • StandardScaler • Elbow • Silhouette\nCompanion Service: Python FastAPI + Pandas + Scikit-learn (/backend)\nCloud Sync & Gemini AI: Disabled (Firebase setup declined)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
