package com.example.engine

import com.example.model.CleanedDataset
import com.example.model.CustomerClusterPoint
import com.example.model.ElbowPoint
import com.example.model.MarketingAction
import com.example.model.SegmentProfile
import com.example.model.SegmentationResult
import com.example.model.SemanticField
import com.example.model.segmentColorLong
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.random.Random

object KMeansEngine {

    private const val MAX_ITER = 300
    private const val N_INIT = 8
    private const val BASE_SEED = 42L
    private const val SILHOUETTE_SAMPLE_LIMIT = 300

    private data class RawKMeansRun(
        val labels: IntArray,
        val centroids: Array<DoubleArray>,
        val inertia: Double,
        val iterations: Int
    )

    /**
     * Runs the Elbow Method and Silhouette Score across K = 2..maxK so users can inspect
     * cluster compactness and separation before or during final clustering.
     */
    fun computeElbowAndRecommendation(
        scaledMatrix: Array<DoubleArray>,
        maxKRequested: Int = 8
    ): Pair<List<ElbowPoint>, Int> {
        val n = scaledMatrix.size
        if (n < 3) return emptyList<ElbowPoint>() to 2

        val maxK = min(maxKRequested, min(8, n - 1)).coerceAtLeast(2)
        val curve = mutableListOf<ElbowPoint>()
        for (k in 2..maxK) {
            val run = fitKMeansPlusPlus(scaledMatrix, k, nInit = 5, maxIter = 120)
            val sil = computeSilhouetteScore(scaledMatrix, run.labels, k).first
            curve.add(ElbowPoint(k = k, inertia = run.inertia, silhouetteScore = sil))
        }

        // Recommend K with highest Silhouette Score (preferring K in 3..5 on near-ties)
        val bestPoint = curve.maxByOrNull { pt ->
            val bonus = if (pt.k in 3..5) 0.015 else 0.0
            pt.silhouetteScore + bonus
        } ?: curve.first()

        return curve to bestPoint.k
    }

    /**
     * Trains K-Means++ on the cleaned/scaled dataset and produces explainable business segments.
     */
    fun runSegmentation(
        cleaned: CleanedDataset,
        k: Int,
        columnMapping: Map<SemanticField, String>,
        analysisName: String,
        precomputedElbow: List<ElbowPoint>? = null
    ): SegmentationResult {
        val n = cleaned.scaledMatrix.size
        require(n >= 3) { "Need at least 3 valid customer records to run K-Means clustering." }
        val safeK = k.coerceIn(2, min(8, n - 1))

        val (elbowCurve, recommendedK) = if (!precomputedElbow.isNullOrEmpty()) {
            val rec = precomputedElbow.maxByOrNull { pt ->
                pt.silhouetteScore + if (pt.k in 3..5) 0.015 else 0.0
            }?.k ?: safeK
            precomputedElbow to rec
        } else {
            computeElbowAndRecommendation(cleaned.scaledMatrix)
        }

        val bestRun = fitKMeansPlusPlus(cleaned.scaledMatrix, safeK, nInit = N_INIT, maxIter = MAX_ITER)
        val (overallSilhouette, sampleSilhouettes) = computeSilhouetteScore(cleaned.scaledMatrix, bestRun.labels, safeK)

        // Compute global feature means & stds from cleaned raw numeric matrix for explainable business rules
        val featureNames = cleaned.featureNames
        val nFeatures = featureNames.size
        val globalMeans = DoubleArray(nFeatures) { c ->
            cleaned.numericMatrix.sumOf { it[c] } / n
        }
        val globalStds = DoubleArray(nFeatures) { c ->
            val variance = cleaned.numericMatrix.sumOf { (it[c] - globalMeans[c]).pow(2) } / n
            sqrt(variance).let { if (it < 1e-9) 1.0 else it }
        }

        val headerIndexMap = cleaned.headers.withIndex().associate { it.value to it.index }
        val customerIdIdx = columnMapping[SemanticField.CUSTOMER_ID]?.let { headerIndexMap[it] }
        val incomeColName = columnMapping[SemanticField.ANNUAL_INCOME]
        val spendingColName = columnMapping[SemanticField.SPENDING_SCORE]
        val freqColName = columnMapping[SemanticField.PURCHASE_FREQUENCY]
        val totalColName = columnMapping[SemanticField.TOTAL_PURCHASE_AMOUNT]
        val ageColName = columnMapping[SemanticField.AGE]

        val incomeColIdx = incomeColName?.let { headerIndexMap[it] }
        val spendingColIdx = spendingColName?.let { headerIndexMap[it] }
        val freqColIdx = freqColName?.let { headerIndexMap[it] }
        val totalColIdx = totalColName?.let { headerIndexMap[it] }
        val ageColIdx = ageColName?.let { headerIndexMap[it] }

        // Build per-cluster raw stats
        val usedLabels = mutableSetOf<String>()
        val profiles = mutableListOf<SegmentProfile>()
        val centroidMaps = mutableListOf<Map<String, Double>>()

        for (cid in 0 until safeK) {
            val memberIndices = bestRun.labels.indices.filter { bestRun.labels[it] == cid }
            val count = memberIndices.size
            if (count == 0) continue

            val featureAverages = mutableMapOf<String, Double>()
            val featureZScores = mutableMapOf<String, Double>()
            featureNames.forEachIndexed { fIdx, fName ->
                val avg = memberIndices.sumOf { cleaned.numericMatrix[it][fIdx] } / count
                featureAverages[fName] = avg
                featureZScores[fName] = (avg - globalMeans[fIdx]) / globalStds[fIdx]
            }
            centroidMaps.add(featureAverages)

            fun colAverage(colIdx: Int?): Double? {
                if (colIdx == null) return null
                val vals = memberIndices.mapNotNull { rIdx ->
                    DatasetParser.parseCleanDouble(cleaned.rows[rIdx].getOrElse(colIdx) { "" })
                }
                return if (vals.isNotEmpty()) vals.average() else null
            }

            val avgIncome = colAverage(incomeColIdx)
            val avgSpending = colAverage(spendingColIdx)
            val avgFreq = colAverage(freqColIdx)
            val avgTotal = colAverage(totalColIdx)
            val avgAge = colAverage(ageColIdx)

            // Global averages for semantic columns to evaluate rule-based labels
            fun globalColAverage(colIdx: Int?): Double? {
                if (colIdx == null) return null
                val vals = cleaned.rows.mapNotNull { row ->
                    DatasetParser.parseCleanDouble(row.getOrElse(colIdx) { "" })
                }
                return if (vals.isNotEmpty()) vals.average() else null
            }

            val naming = assignExplainableSegmentName(
                clusterId = cid,
                avgIncome = avgIncome,
                globalIncome = globalColAverage(incomeColIdx),
                avgSpending = avgSpending,
                globalSpending = globalColAverage(spendingColIdx),
                avgFreq = avgFreq,
                globalFreq = globalColAverage(freqColIdx),
                avgTotal = avgTotal,
                globalTotal = globalColAverage(totalColIdx),
                featureZScores = featureZScores,
                usedLabels = usedLabels
            )
            usedLabels.add(naming.name)

            val characteristics = buildCharacteristics(
                featureZScores = featureZScores,
                avgIncome = avgIncome,
                globalIncome = globalColAverage(incomeColIdx),
                avgSpending = avgSpending,
                globalSpending = globalColAverage(spendingColIdx),
                avgFreq = avgFreq,
                globalFreq = globalColAverage(freqColIdx),
                avgAge = avgAge
            )

            val actions = buildMarketingActions(
                segmentName = naming.name,
                badgeTag = naming.badgeTag,
                avgIncome = avgIncome,
                avgSpending = avgSpending,
                avgFreq = avgFreq,
                pct = (count * 100.0) / n
            )

            profiles.add(
                SegmentProfile(
                    clusterId = cid,
                    name = naming.name,
                    badgeTag = naming.badgeTag,
                    colorHex = segmentColorLong(cid),
                    customerCount = count,
                    percentage = (count * 100.0) / n,
                    avgIncome = avgIncome,
                    avgSpendingScore = avgSpending,
                    avgPurchaseFrequency = avgFreq,
                    avgTotalPurchase = avgTotal,
                    avgAge = avgAge,
                    featureAverages = featureAverages,
                    ruleExplanation = naming.ruleExplanation,
                    characteristics = characteristics,
                    marketingActions = actions
                )
            )
        }

        // Order segments logically by value / size
        val profileById = profiles.associateBy { it.clusterId }

        val points = (0 until n).map { rIdx ->
            val cid = bestRun.labels[rIdx]
            val dist = euclideanDistance(cleaned.scaledMatrix[rIdx], bestRun.centroids[cid])
            val custId = customerIdIdx?.let { cleaned.rows[rIdx].getOrNull(it) }?.takeIf { it.isNotBlank() }
                ?: "CUST-${(rIdx + 1).toString().padStart(4, '0')}"

            val featureMap = featureNames.withIndex().associate { (fIdx, fName) ->
                fName to cleaned.numericMatrix[rIdx][fIdx]
            }
            val rawAttrMap = cleaned.headers.withIndex().associate { (cIdx, hName) ->
                hName to cleaned.rows[rIdx].getOrElse(cIdx) { "" }
            }

            CustomerClusterPoint(
                rowIndex = rIdx,
                customerId = custId,
                clusterId = cid,
                segmentName = profileById[cid]?.name ?: "Cluster ${cid + 1}",
                featureValues = featureMap,
                rawAttributes = rawAttrMap,
                distanceToCentroid = dist,
                silhouetteValue = sampleSilhouettes.getOrElse(rIdx) { overallSilhouette }
            )
        }

        val highValuePct = profiles
            .filter { it.badgeTag in setOf("HIGH_VALUE", "LOYAL") }
            .sumOf { it.percentage }

        return SegmentationResult(
            analysisId = UUID.randomUUID().toString(),
            analysisName = analysisName.ifBlank { "${cleaned.sourceFileName.substringBeforeLast('.')} (K=$safeK)" },
            datasetName = cleaned.sourceFileName,
            timestampMillis = System.currentTimeMillis(),
            k = safeK,
            recommendedK = recommendedK,
            inertia = bestRun.inertia,
            silhouetteScore = overallSilhouette,
            iterationsRun = bestRun.iterations,
            usedFeatures = featureNames,
            normalized = cleaned.isNormalized,
            totalCustomers = n,
            engineSource = "On-Device Kotlin K-Means++",
            elbowCurve = elbowCurve,
            segments = profiles.sortedByDescending { it.customerCount },
            points = points,
            centroids = centroidMaps,
            highValuePercentage = highValuePct
        )
    }

    private fun fitKMeansPlusPlus(
        data: Array<DoubleArray>,
        k: Int,
        nInit: Int,
        maxIter: Int
    ): RawKMeansRun {
        var best: RawKMeansRun? = null
        for (init in 0 until nInit) {
            val rng = Random(BASE_SEED + init * 997L + k * 31L)
            val run = singleKMeansRun(data, k, maxIter, rng)
            if (best == null || run.inertia < best.inertia) {
                best = run
            }
        }
        return best!!
    }

    private fun singleKMeansRun(
        data: Array<DoubleArray>,
        k: Int,
        maxIter: Int,
        rng: Random
    ): RawKMeansRun {
        val n = data.size
        val dim = data[0].size

        // K-Means++ initialization
        val centroids = Array(k) { DoubleArray(dim) }
        val firstIdx = rng.nextInt(n)
        centroids[0] = data[firstIdx].copyOf()

        val minDistSq = DoubleArray(n) { Double.MAX_VALUE }
        for (c in 1 until k) {
            var totalDistSq = 0.0
            for (i in 0 until n) {
                val dSq = squaredDistance(data[i], centroids[c - 1])
                if (dSq < minDistSq[i]) minDistSq[i] = dSq
                totalDistSq += minDistSq[i]
            }
            if (totalDistSq <= 1e-12) {
                centroids[c] = data[rng.nextInt(n)].copyOf()
            } else {
                val target = rng.nextDouble() * totalDistSq
                var cumulative = 0.0
                var chosen = n - 1
                for (i in 0 until n) {
                    cumulative += minDistSq[i]
                    if (cumulative >= target) {
                        chosen = i
                        break
                    }
                }
                centroids[c] = data[chosen].copyOf()
            }
        }

        val labels = IntArray(n) { -1 }
        var iterations = 0

        for (iter in 0 until maxIter) {
            iterations = iter + 1
            var changed = false

            // Assignment step
            for (i in 0 until n) {
                var bestCluster = 0
                var bestDist = Double.MAX_VALUE
                for (c in 0 until k) {
                    val d = squaredDistance(data[i], centroids[c])
                    if (d < bestDist) {
                        bestDist = d
                        bestCluster = c
                    }
                }
                if (labels[i] != bestCluster) {
                    labels[i] = bestCluster
                    changed = true
                }
            }

            if (!changed && iter > 0) break

            // Update step
            val sums = Array(k) { DoubleArray(dim) }
            val counts = IntArray(k)
            for (i in 0 until n) {
                val c = labels[i]
                counts[c]++
                for (d in 0 until dim) {
                    sums[c][d] += data[i][d]
                }
            }
            for (c in 0 until k) {
                if (counts[c] > 0) {
                    for (d in 0 until dim) {
                        centroids[c][d] = sums[c][d] / counts[c]
                    }
                } else {
                    // Re-seed empty cluster to farthest point
                    val farthestIdx = (0 until n).maxByOrNull { squaredDistance(data[it], centroids[labels[it]]) } ?: rng.nextInt(n)
                    centroids[c] = data[farthestIdx].copyOf()
                }
            }
        }

        var inertia = 0.0
        for (i in 0 until n) {
            inertia += squaredDistance(data[i], centroids[labels[i]])
        }

        return RawKMeansRun(labels = labels, centroids = centroids, inertia = inertia, iterations = iterations)
    }

    /**
     * Computes Silhouette Score in [-1, 1]. Uses exact computation for <= 300 points,
     * and deterministic stride sampling above that for fast interactive performance.
     */
    private fun computeSilhouetteScore(
        data: Array<DoubleArray>,
        labels: IntArray,
        k: Int
    ): Pair<Double, DoubleArray> {
        val n = data.size
        val perPoint = DoubleArray(n)
        if (k < 2 || n < 3) return 0.0 to perPoint

        val sampleIndices = if (n <= SILHOUETTE_SAMPLE_LIMIT) {
            (0 until n).toList()
        } else {
            val step = n.toDouble() / SILHOUETTE_SAMPLE_LIMIT
            (0 until SILHOUETTE_SAMPLE_LIMIT).map { (it * step).toInt().coerceIn(0, n - 1) }.distinct()
        }

        val clusterSums = DoubleArray(k)
        val clusterCounts = IntArray(k)
        var totalSil = 0.0
        var validCount = 0

        for (i in sampleIndices) {
            val ownCluster = labels[i]
            clusterSums.fill(0.0)
            clusterCounts.fill(0)

            for (j in sampleIndices) {
                if (i == j) continue
                val c = labels[j]
                clusterSums[c] += euclideanDistance(data[i], data[j])
                clusterCounts[c]++
            }

            val a = if (clusterCounts[ownCluster] > 0) {
                clusterSums[ownCluster] / clusterCounts[ownCluster]
            } else 0.0

            var b = Double.MAX_VALUE
            for (c in 0 until k) {
                if (c != ownCluster && clusterCounts[c] > 0) {
                    val avgDist = clusterSums[c] / clusterCounts[c]
                    if (avgDist < b) b = avgDist
                }
            }

            val sil = if (b == Double.MAX_VALUE || (a == 0.0 && b == 0.0)) {
                0.0
            } else {
                (b - a) / max(a, b)
            }
            perPoint[i] = sil
            totalSil += sil
            validCount++
        }

        val overall = if (validCount > 0) totalSil / validCount else 0.0
        // Fill unsampled points with overall mean for UI consistency
        if (n > SILHOUETTE_SAMPLE_LIMIT) {
            val sampleSet = sampleIndices.toSet()
            for (i in 0 until n) {
                if (i !in sampleSet) perPoint[i] = overall
            }
        }
        return overall.coerceIn(-1.0, 1.0) to perPoint
    }

    private fun squaredDistance(a: DoubleArray, b: DoubleArray): Double {
        var sum = 0.0
        for (i in a.indices) {
            val diff = a[i] - b[i]
            sum += diff * diff
        }
        return sum
    }

    private fun euclideanDistance(a: DoubleArray, b: DoubleArray): Double = sqrt(squaredDistance(a, b))

    private data class SegmentNaming(val name: String, val badgeTag: String, val ruleExplanation: String)

    private fun assignExplainableSegmentName(
        clusterId: Int,
        avgIncome: Double?,
        globalIncome: Double?,
        avgSpending: Double?,
        globalSpending: Double?,
        avgFreq: Double?,
        globalFreq: Double?,
        avgTotal: Double?,
        globalTotal: Double?,
        featureZScores: Map<String, Double>,
        usedLabels: Set<String>
    ): SegmentNaming {
        val incHigh = avgIncome != null && globalIncome != null && avgIncome >= globalIncome * 1.12
        val incLow = avgIncome != null && globalIncome != null && avgIncome <= globalIncome * 0.88
        val spendHigh = avgSpending != null && globalSpending != null && avgSpending >= globalSpending * 1.12
        val spendLow = avgSpending != null && globalSpending != null && avgSpending <= globalSpending * 0.88
        val freqHigh = avgFreq != null && globalFreq != null && avgFreq >= globalFreq * 1.10
        val freqLow = avgFreq != null && globalFreq != null && avgFreq <= globalFreq * 0.85
        val totalHigh = avgTotal != null && globalTotal != null && avgTotal >= globalTotal * 1.15
        val totalLow = avgTotal != null && globalTotal != null && avgTotal <= globalTotal * 0.85

        val primaryCandidate = when {
            (incHigh && spendHigh) || (totalHigh && freqHigh) ->
                SegmentNaming(
                    "High-Value Customers",
                    "HIGH_VALUE",
                    "Cluster mean income/value and spending sit >12% above the dataset average."
                )
            (incHigh && spendLow) || (totalLow && incHigh) ->
                SegmentNaming(
                    "Potential Customers",
                    "POTENTIAL",
                    "Above-average earning capacity paired with below-average current spending intensity."
                )
            (incLow && spendHigh) || (freqHigh && !incHigh) ->
                SegmentNaming(
                    "Loyal Customers",
                    "LOYAL",
                    "High spending score or purchase frequency relative to the customer base average."
                )
            (incLow && spendLow) || (totalLow && freqLow) ->
                SegmentNaming(
                    "At-Risk Customers",
                    "AT_RISK",
                    "Both purchasing activity and monetary metrics fall noticeably below the dataset mean."
                )
            spendLow ->
                SegmentNaming(
                    "Budget-Conscious Customers",
                    "BUDGET",
                    "Conservative spending behavior below the global average despite stable demographics."
                )
            else -> {
                val topFeature = featureZScores.maxByOrNull { abs(it.value) }
                val direction = if ((topFeature?.value ?: 0.0) >= 0) "above" else "below"
                SegmentNaming(
                    if (topFeature != null && topFeature.value > 0.35) "Growth-Oriented Segment" else "Balanced Core Segment",
                    if (topFeature != null && topFeature.value > 0.35) "POTENTIAL" else "CORE",
                    if (topFeature != null) "Strongest differentiator is '${topFeature.key}' (${String.format(Locale.US, "%+.2f", topFeature.value)}σ $direction mean)."
                    else "Metrics sit close to the overall dataset centroid."
                )
            }
        }

        if (primaryCandidate.name !in usedLabels) return primaryCandidate

        // Disambiguate cleanly if multiple clusters share the same business rule band
        val fallbackPool = listOf(
            "Premium Growth Tier" to "HIGH_VALUE",
            "Steady Loyalists" to "LOYAL",
            "Emerging Potential" to "POTENTIAL",
            "Value Seekers" to "BUDGET",
            "Dormant Watchlist" to "AT_RISK",
            "Balanced Core Segment" to "CORE",
            "Occasional Shoppers" to "BUDGET"
        )
        val alt = fallbackPool.firstOrNull { it.first !in usedLabels }
        val finalName = alt?.first ?: "Segment Group ${clusterId + 1}"
        val finalTag = alt?.second ?: primaryCandidate.badgeTag
        return primaryCandidate.copy(
            name = "$finalName",
            badgeTag = finalTag,
            ruleExplanation = "${primaryCandidate.ruleExplanation} (Sub-cluster #${clusterId + 1})"
        )
    }

    private fun buildCharacteristics(
        featureZScores: Map<String, Double>,
        avgIncome: Double?,
        globalIncome: Double?,
        avgSpending: Double?,
        globalSpending: Double?,
        avgFreq: Double?,
        globalFreq: Double?,
        avgAge: Double?
    ): List<String> {
        val traits = mutableListOf<String>()
        if (avgIncome != null && globalIncome != null && globalIncome != 0.0) {
            val pct = ((avgIncome - globalIncome) / globalIncome) * 100.0
            traits.add("Income is ${String.format(Locale.US, "%+.0f%%", pct)} vs dataset average")
        }
        if (avgSpending != null && globalSpending != null && globalSpending != 0.0) {
            val pct = ((avgSpending - globalSpending) / globalSpending) * 100.0
            traits.add("Spending score is ${String.format(Locale.US, "%+.0f%%", pct)} vs mean")
        }
        if (avgFreq != null && globalFreq != null && globalFreq != 0.0) {
            val pct = ((avgFreq - globalFreq) / globalFreq) * 100.0
            traits.add("Order frequency is ${String.format(Locale.US, "%+.0f%%", pct)} vs mean")
        }
        if (avgAge != null) {
            traits.add("Typical customer age averages ${String.format(Locale.US, "%.1f", avgAge)} years")
        }
        if (traits.size < 3) {
            featureZScores.entries
                .sortedByDescending { abs(it.value) }
                .take(3 - traits.size)
                .forEach { (feat, z) ->
                    val qualifier = if (z >= 0) "above" else "below"
                    traits.add("$feat sits ${String.format(Locale.US, "%.2f", abs(z))}σ $qualifier average")
                }
        }
        return traits.take(4)
    }

    private fun buildMarketingActions(
        segmentName: String,
        badgeTag: String,
        avgIncome: Double?,
        avgSpending: Double?,
        avgFreq: Double?,
        pct: Double
    ): List<MarketingAction> {
        val shareText = String.format(Locale.US, "%.1f%%", pct)
        return when (badgeTag) {
            "HIGH_VALUE" -> listOf(
                MarketingAction(
                    title = "VIP Tier & Early-Access Drops",
                    channel = "Email + App Push",
                    priority = "High",
                    rationale = "$segmentName represents $shareText of customers with above-average income/value and spending intensity.",
                    actionItems = listOf(
                        "Offer tiered loyalty rewards and complimentary express shipping.",
                        "Invite top customers to early-access launches and curated bundles.",
                        "Assign dedicated support paths for high-basket inquiries."
                    )
                ),
                MarketingAction(
                    title = "Premium Cross-Sell Recommendations",
                    channel = "In-App Personalization",
                    priority = "Medium",
                    rationale = "High spending propensity supports higher-margin product discovery without steep discounting.",
                    actionItems = listOf(
                        "Surface complementary premium add-ons at checkout.",
                        "Test concierge-style product recommendations."
                    )
                )
            )
            "LOYAL" -> listOf(
                MarketingAction(
                    title = "Advocacy & Referral Programme",
                    channel = "Email + SMS",
                    priority = "High",
                    rationale = "Consistent engagement and high relative spend/frequency signal strong brand affinity across $shareText of the base.",
                    actionItems = listOf(
                        "Launch double-sided referral credits to expand acquisition.",
                        "Celebrate purchase milestones with personalized thank-you perks.",
                        "Introduce annual membership benefits to reinforce retention."
                    )
                ),
                MarketingAction(
                    title = "Habit-Reinforcing Subscriptions",
                    channel = "Checkout + Lifecycle Email",
                    priority = "Medium",
                    rationale = "Frequent repeat buyers respond well to frictionless replenishment reminders.",
                    actionItems = listOf(
                        "Offer optional subscribe-and-save reminders for core categories.",
                        "Track cadence dips to intervene before churn occurs."
                    )
                )
            )
            "POTENTIAL" -> listOf(
                MarketingAction(
                    title = "Targeted Discovery & Cross-Selling",
                    channel = "Personalized Email + Paid Social",
                    priority = "High",
                    rationale = "Observed capacity (${avgIncome?.let { "%.0f".format(it) } ?: "high"}) exceeds current spending intensity, highlighting conversion headroom.",
                    actionItems = listOf(
                        "Run category-expansion quizzes and tailored product recommendations.",
                        "Highlight value proofs, reviews, and risk-free trial offers.",
                        "Test threshold incentives (e.g., bonus perk above target cart size)."
                    )
                )
            )
            "AT_RISK" -> listOf(
                MarketingAction(
                    title = "Win-Back & Feedback Survey",
                    channel = "Email + SMS",
                    priority = "High",
                    rationale = "Below-average spending and frequency across $shareText of customers indicate declining engagement.",
                    actionItems = listOf(
                        "Send a short 2-question friction/satisfaction survey to uncover barriers.",
                        "Trigger a time-bounded personalized re-engagement incentive.",
                        "Suppress overly frequent promotional sends to reduce fatigue."
                    )
                )
            )
            else -> listOf(
                MarketingAction(
                    title = "Value-Focused Bundles & Seasonal Promos",
                    channel = "Email + On-Site Banner",
                    priority = "Medium",
                    rationale = "Price-sensitive and balanced segments ($shareText share) benefit from clear value communication.",
                    actionItems = listOf(
                        "Promote practical starter bundles with transparent per-unit savings.",
                        "Use seasonal flash events rather than permanent markdowns.",
                        "Collect preference signals to nurture toward higher-value tiers."
                    )
                )
            )
        }
    }
}
