package com.example.ml

import com.example.model.CreditHistoryStatus
import com.example.model.EmploymentType
import com.example.model.PropertyOwnership
import com.example.model.SyntheticLoanRecord
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.random.Random

data class PreprocessedDataset(
    val featureNames: List<String>,
    val xTrainRaw: Array<DoubleArray>,
    val xTrainScaled: Array<DoubleArray>,
    val yTrain: IntArray,
    val xTestRaw: Array<DoubleArray>,
    val xTestScaled: Array<DoubleArray>,
    val yTest: IntArray,
    val means: DoubleArray,
    val stds: DoubleArray,
    val missingValuesImputed: Int,
    val dtiValuesAll: List<Double>,
    val elevatedRiskRate: Double
)

object LoanPreprocessing {

    val FEATURE_NAMES = listOf(
        "Annual Income",
        "Loan Amount",
        "Loan Term (mo)",
        "Credit History",
        "Monthly Debt",
        "Debt-to-Income",
        "Loan-to-Income",
        "Employment Stability",
        "Property Ownership"
    )

    fun employmentRiskScore(type: EmploymentType): Double = when (type) {
        EmploymentType.SALARIED -> 0.0
        EmploymentType.SELF_EMPLOYED -> 1.0
        EmploymentType.CONTRACT -> 1.5
        EmploymentType.UNEMPLOYED -> 3.0
    }

    fun ownershipRiskScore(own: PropertyOwnership): Double = when (own) {
        PropertyOwnership.OWN -> 0.0
        PropertyOwnership.MORTGAGE -> 0.8
        PropertyOwnership.RENT -> 1.8
        PropertyOwnership.OTHER -> 2.0
    }

    fun estimateMonthlyPayment(principal: Double, termMonths: Int, annualRate: Double = 0.095): Double {
        val months = termMonths.coerceAtLeast(1)
        val r = annualRate / 12.0
        return if (r <= 0.0) principal / months
        else principal * (r * (1 + r).pow(months)) / ((1 + r).pow(months) - 1)
    }

    fun prepare(records: List<SyntheticLoanRecord>, testFraction: Double = 0.25): PreprocessedDataset {
        var missingCount = 0
        val incomeMedian = median(records.mapNotNull { it.annualIncome })
        val loanMedian = median(records.mapNotNull { it.requestedLoanAmount })
        val termMedian = median(records.mapNotNull { it.loanTermMonths })
        val debtMedian = median(records.mapNotNull { it.existingMonthlyDebt })
        val creditMode = if (records.mapNotNull { it.creditHistory }.average() >= 0.5) 1.0 else 0.0

        val rawRows = ArrayList<DoubleArray>(records.size)
        val labels = IntArray(records.size)
        val dtiList = ArrayList<Double>(records.size)

        records.forEachIndexed { idx, rec ->
            val inc = rec.annualIncome ?: run { missingCount++; incomeMedian }
            val loan = rec.requestedLoanAmount ?: run { missingCount++; loanMedian }
            val term = rec.loanTermMonths ?: run { missingCount++; termMedian }
            val credit = rec.creditHistory ?: run { missingCount++; creditMode }
            val debt = rec.existingMonthlyDebt ?: run { missingCount++; debtMedian }
            val emp = rec.employmentType ?: run { missingCount++; EmploymentType.SALARIED }
            val own = rec.propertyOwnership ?: run { missingCount++; PropertyOwnership.RENT }

            val dti = (debt / (inc / 12.0).coerceAtLeast(1.0)).coerceIn(0.0, 2.0)
            val lti = (loan / inc.coerceAtLeast(1.0)).coerceIn(0.0, 5.0)
            dtiList.add(dti * 100.0)

            rawRows.add(
                doubleArrayOf(
                    inc,
                    loan,
                    term,
                    credit,
                    debt,
                    dti,
                    lti,
                    employmentRiskScore(emp),
                    ownershipRiskScore(own)
                )
            )
            labels[idx] = rec.elevatedRiskLabel
        }

        // Deterministic stratified split so both train & test preserve risk ratio
        val rng = Random(42L)
        val positives = labels.indices.filter { labels[it] == 1 }.shuffled(rng)
        val negatives = labels.indices.filter { labels[it] == 0 }.shuffled(rng)

        val posTestCount = (positives.size * testFraction).toInt().coerceAtLeast(1)
        val negTestCount = (negatives.size * testFraction).toInt().coerceAtLeast(1)

        val testIndices = (positives.take(posTestCount) + negatives.take(negTestCount)).shuffled(rng)
        val trainIndices = (positives.drop(posTestCount) + negatives.drop(negTestCount)).shuffled(rng)

        val xTrainRaw = Array(trainIndices.size) { rawRows[trainIndices[it]] }
        val yTrain = IntArray(trainIndices.size) { labels[trainIndices[it]] }
        val xTestRaw = Array(testIndices.size) { rawRows[testIndices[it]] }
        val yTest = IntArray(testIndices.size) { labels[testIndices[it]] }

        // Fit StandardScaler ONLY on training split (prevents data leakage!)
        val dim = FEATURE_NAMES.size
        val means = DoubleArray(dim)
        val stds = DoubleArray(dim)
        for (c in 0 until dim) {
            val colMean = xTrainRaw.sumOf { it[c] } / xTrainRaw.size
            means[c] = colMean
            val variance = xTrainRaw.sumOf { (it[c] - colMean).pow(2) } / xTrainRaw.size
            stds[c] = sqrt(variance).let { if (it < 1e-8) 1.0 else it }
        }

        val xTrainScaled = Array(xTrainRaw.size) { r -> scaleRow(xTrainRaw[r], means, stds) }
        val xTestScaled = Array(xTestRaw.size) { r -> scaleRow(xTestRaw[r], means, stds) }

        return PreprocessedDataset(
            featureNames = FEATURE_NAMES,
            xTrainRaw = xTrainRaw,
            xTrainScaled = xTrainScaled,
            yTrain = yTrain,
            xTestRaw = xTestRaw,
            xTestScaled = xTestScaled,
            yTest = yTest,
            means = means,
            stds = stds,
            missingValuesImputed = missingCount,
            dtiValuesAll = dtiList,
            elevatedRiskRate = labels.average() * 100.0
        )
    }

    fun scaleRow(raw: DoubleArray, means: DoubleArray, stds: DoubleArray): DoubleArray =
        DoubleArray(raw.size) { c -> (raw[c] - means[c]) / stds[c] }

    fun encodeApplicant(
        annualIncome: Double,
        requestedLoanAmount: Double,
        loanTermMonths: Int,
        creditHistory: CreditHistoryStatus,
        existingMonthlyDebt: Double,
        employmentType: EmploymentType,
        propertyOwnership: PropertyOwnership
    ): DoubleArray {
        val dti = (existingMonthlyDebt / (annualIncome / 12.0).coerceAtLeast(1.0)).coerceIn(0.0, 2.0)
        val lti = (requestedLoanAmount / annualIncome.coerceAtLeast(1.0)).coerceIn(0.0, 5.0)
        return doubleArrayOf(
            annualIncome,
            requestedLoanAmount,
            loanTermMonths.toDouble(),
            creditHistory.code,
            existingMonthlyDebt,
            dti,
            lti,
            employmentRiskScore(employmentType),
            ownershipRiskScore(propertyOwnership)
        )
    }

    private fun median(values: List<Double>): Double {
        if (values.isEmpty()) return 0.0
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2.0
    }
}
