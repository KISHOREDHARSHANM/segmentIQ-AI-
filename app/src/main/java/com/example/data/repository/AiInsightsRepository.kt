package com.example.data.repository

import com.example.model.AiNarrativeResult
import com.example.model.SegmentationResult
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * Clean abstraction for generative AI narrative insights.
 * Because Firebase setup was declined by the user, this is backed by
 * [PlaceholderAiInsightsRepository], which returns clearly labeled sample
 * responses derived from the real computed metrics alongside a Firebase notice.
 */
interface AiInsightsRepository {
    val isLiveGeminiEnabled: Boolean
    suspend fun generateExecutiveNarrative(result: SegmentationResult): Result<AiNarrativeResult>
}

class PlaceholderAiInsightsRepository : AiInsightsRepository {
    override val isLiveGeminiEnabled: Boolean = false

    override suspend fun generateExecutiveNarrative(result: SegmentationResult): Result<AiNarrativeResult> {
        delay(450) // Brief transition for visual clarity
        val topSegment = result.segments.maxByOrNull { it.customerCount }
        val highValueSeg = result.segments.firstOrNull { it.badgeTag == "HIGH_VALUE" } ?: topSegment
        val atRiskSeg = result.segments.firstOrNull { it.badgeTag == "AT_RISK" }

        val headline = "[Sample AI Preview] ${result.k}-Segment Portfolio Strategy"
        val summary = buildString {
            append("Sample narrative generated from your real clustering output (")
            append("${result.totalCustomers} customers, Silhouette ")
            append(String.format(Locale.US, "%.3f", result.silhouetteScore))
            append("). ")
            if (highValueSeg != null) {
                append("${highValueSeg.name} accounts for ${String.format(Locale.US, "%.1f%%", highValueSeg.percentage)} ")
                append("of customers and anchors core retention priorities. ")
            }
            if (atRiskSeg != null) {
                append("Meanwhile, ${atRiskSeg.name} (${String.format(Locale.US, "%.1f%%", atRiskSeg.percentage)}) ")
                append("shows lower relative engagement and warrants structured feedback loops.")
            }
        }

        val moves = listOfNotNull(
            highValueSeg?.let { "Prioritize tailored retention perks for ${it.name} (${it.customerCount} customers)." },
            topSegment?.takeIf { it.clusterId != highValueSeg?.clusterId }?.let {
                "Test cross-sell bundles tailored to your largest group, ${it.name} (${String.format(Locale.US, "%.1f%%", it.percentage)})."
            },
            atRiskSeg?.let { "Run a lightweight win-back survey with ${it.name} before increasing discount spend." }
        ).ifEmpty {
            listOf("Review each segment card below for exact rule-based campaign actions.")
        }

        val risk = "Clustering quality is ${
            when {
                result.silhouetteScore >= 0.50 -> "strong"
                result.silhouetteScore >= 0.30 -> "moderate"
                else -> "weak — consider adjusting K or selected features"
            }
        }; treat recommendations as testable hypotheses rather than guaranteed outcomes."

        return Result.success(
            AiNarrativeResult(
                isPlaceholder = true,
                headline = headline,
                executiveSummary = summary,
                priorityMoves = moves,
                riskWatchout = risk,
                disclaimer = "Sample response (Firebase AI Logic is not enabled). Enable Firebase to generate live Gemini executive narratives."
            )
        )
    }
}
