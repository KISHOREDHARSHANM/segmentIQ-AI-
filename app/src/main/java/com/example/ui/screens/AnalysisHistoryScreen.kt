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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.example.data.db.AnalysisEntity
import com.example.model.AppRoute
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.DashboardCard
import com.example.ui.components.InfoBanner
import com.example.ui.components.StatusBadge
import com.example.ui.theme.PrimaryNavy
import com.example.ui.theme.PrimaryTeal
import com.example.ui.theme.StatusDanger
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AnalysisHistoryScreen(
    history: List<AnalysisEntity>,
    onRestore: (String) -> Unit,
    onDelete: (String) -> Unit,
    onNavigate: (AppRoute) -> Unit
) {
    var pendingDelete by remember { mutableStateOf<AnalysisEntity?>(null) }
    val dateFmt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US)

    pendingDelete?.let { record ->
        ConfirmActionDialog(
            title = "Delete Analysis Record?",
            message = "Remove '${record.analysisName}' from your local device history? This action cannot be undone.",
            confirmText = "Delete",
            onConfirm = {
                onDelete(record.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        item {
            InfoBanner(
                text = "Analysis runs are persisted locally on this device using Room SQLite storage (cloud sync is disabled because Firebase setup was declined)."
            )
        }

        if (history.isEmpty()) {
            item {
                DashboardCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.History,
                            contentDescription = null,
                            tint = PrimaryTeal
                        )
                        Spacer(Modifier.height(10.dp))
                        Text("No saved analyses yet", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Run your first customer segmentation to record metrics, cluster summaries, and exportable snapshots.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = { onNavigate(AppRoute.UPLOAD_DATASET) },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryNavy),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Start First Analysis")
                        }
                    }
                }
            }
        } else {
            items(history, key = { it.id }) { item ->
                DashboardCard(onClick = { onRestore(item.id) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                item.analysisName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "${item.datasetName} • ${dateFmt.format(Date(item.timestampMillis))}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusBadge("${item.totalCustomers} rows", PrimaryNavy)
                                StatusBadge("K=${item.clusterCount}", PrimaryTeal)
                                StatusBadge("Sil ${String.format(Locale.US, "%.2f", item.silhouetteScore)}", PrimaryTeal)
                            }
                        }
                        IconButton(
                            onClick = { pendingDelete = item },
                            modifier = Modifier.testTag("delete_history_${item.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete ${item.analysisName}",
                                tint = StatusDanger
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
