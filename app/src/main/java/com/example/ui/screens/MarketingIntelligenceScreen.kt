package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppRoute
import com.example.ui.MainUiState
import com.example.ui.components.DashboardCard
import com.example.ui.components.InfoBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.AccentPurple
import com.example.ui.theme.PrimaryNavy
import com.example.ui.theme.PrimaryTeal
import com.example.ui.theme.StatusWarning
import java.util.Locale

@Composable
fun MarketingIntelligenceScreen(
    state: MainUiState,
    isLiveGeminiEnabled: Boolean,
    onGenerateAiNarrative: () -> Unit,
    onNavigate: (AppRoute) -> Unit
) {
    val result = state.segmentationResult

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        if (result == null) {
            item {
                DashboardCard {
                    Column(modifier = Modifier.padding(20.dp)) {
                        InfoBanner("Run customer segmentation first to generate tailored, explainable marketing recommendations for every segment.")
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = { onNavigate(if (state.parsedDataset == null) AppRoute.UPLOAD_DATASET else AppRoute.SEGMENTATION) },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryNavy),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text(if (state.parsedDataset == null) "Upload Dataset" else "Run Segmentation")
                        }
                    }
                }
            }
            return@LazyColumn
        }

        // Firebase notice & clearly labeled AI Narrative Preview Card
        item {
            DashboardCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = AccentPurple)
                            Spacer(Modifier.width(8.dp))
                            Text("Executive AI Narrative", style = MaterialTheme.typography.titleMedium)
                        }
                        StatusBadge(
                            if (isLiveGeminiEnabled) "Live Gemini" else "Sample Preview",
                            if (isLiveGeminiEnabled) PrimaryTeal else StatusWarning
                        )
                    }
                    if (!isLiveGeminiEnabled) {
                        Spacer(Modifier.height(10.dp))
                        InfoBanner(
                            text = stringResource(R.string.firebase_ai_notice),
                            accentColor = StatusWarning
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = onGenerateAiNarrative,
                        enabled = !state.isAiLoading,
                        colors = ButtonDefaults.buttonColors(containerColor = AccentPurple),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("generate_ai_narrative_button")
                    ) {
                        if (state.isAiLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Preparing Narrative...")
                        } else {
                            Text(if (isLiveGeminiEnabled) "Generate Gemini Strategy" else "Preview Sample AI Narrative")
                        }
                    }

                    state.aiNarrative?.let { narrative ->
                        Spacer(Modifier.height(14.dp))
                        Text(narrative.headline, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PrimaryNavy)
                        Spacer(Modifier.height(6.dp))
                        Text(narrative.executiveSummary, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(8.dp))
                        narrative.priorityMoves.forEach { move ->
                            Text("• $move", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            narrative.riskWatchout,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            narrative.disclaimer,
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusWarning
                        )
                    }
                }
            }
        }

        item {
            InfoBanner("Rule-based strategies below come directly from your real cluster statistics. They guide testable marketing hypotheses and do not guarantee sales increases.")
        }

        item {
            SectionHeader(
                title = "Segment-Specific Campaigns",
                subtitle = "Explainable recommendations across ${result.k} segments"
            )
        }

        items(result.segments, key = { it.clusterId }) { seg ->
            DashboardCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(seg.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        StatusBadge("${String.format(Locale.US, "%.1f%%", seg.percentage)} share", seg.color)
                    }
                    Spacer(Modifier.height(10.dp))
                    seg.marketingActions.forEach { action ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Campaign, contentDescription = null, tint = seg.color, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(action.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            StatusBadge(action.channel, PrimaryTeal)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Why recommended: ${action.rationale}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        action.actionItems.forEach { bullet ->
                            Text("• $bullet", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
