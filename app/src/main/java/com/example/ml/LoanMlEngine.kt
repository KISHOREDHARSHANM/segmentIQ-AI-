package com.example.ml

import com.example.model.ConfusionMatrix
import com.example.model.CreditHistoryStatus
import com.example.model.EmploymentType
import com.example.model.FeatureContribution
import com.example.model.FeatureImportanceItem
import com.example.model.MlModelType
import com.example.model.ModelMetrics
import com.example.model.PropertyOwnership
import com.example.model.RiskAssessmentResult
import com.example.model.RiskBand
import com.example.model.RocPoint
import com.example.model.TrainingSummary
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

class LoanMlEngine {

    private var prepared: PreprocessedDataset? = null
    private val logReg = LogisticRegressionModel()
    private val decisionTree = DecisionTreeModel()

    var latestSummary: TrainingSummary? = null
        private set

    fun trainAndEvaluate(): TrainingSummary {
        val records = SyntheticDataset.generate()
        val data = LoanPreprocessing.prepare(records, testFraction = 0.25)
        prepared = data

        logReg.fit(data.xTrainScaled, data.yTrain)
        val lrProbs = logReg.predictBatch(data.xTestScaled)
        val lrImportance = data.featureNames.mapIndexed { idx, name ->
            FeatureImportanceItem(name, logReg.weights[idx], isSigned = true)
        }.sortedByDescending { abs(it.score) }
        val lrMetrics = evaluateModel(
            modelType = MlModelType.LOGISTIC_REGRESSION,
            yTrue = data.yTest,
            yProb = lrProbs,
            importances = lrImportance,
            trainCount = data.yTrain.size
        )

        decisionTree.fit(data.xTrainRaw, data.yTrain)
        val dtProbs = decisionTree.predictBatch(data.xTestRaw)
        val dtImportance = data.featureNames.mapIndexed { idx, name ->
            FeatureImportanceItem(name, decisionTree.normalizedImportances[idx] * 100.0, isSigned = false)
        }.sortedByDescending { it.score }
        val dtMetrics = evaluateModel(
            modelType = MlModelType.DECISION_TREE,
            yTrue = data.yTest,
            yProb = dtProbs,
            importances = dtImportance,
            trainCount = data.yTrain.size
        )

        val summary = TrainingSummary(
            totalRecords = records.size,
            trainRecords = data.yTrain.size,
            testRecords = data.yTest.size,
            missingValuesImputed = data.missingValuesImputed,
            elevatedRiskRate = data.elevatedRiskRate,
            dtiDistribution = data.dtiValuesAll,
            riskProbabilityHistogramLogReg = lrProbs.map { it * 100.0 },
            engineSource = "On-Device Kotlin ML (L2 LogReg + CART Tree)",
            trainedAtMillis = System.currentTimeMillis(),
            logisticRegression = lrMetrics,
            decisionTree = dtMetrics
        )
        latestSummary = summary
        return summary
    }

    fun predict(
        applicantLabel: String,
        annualIncome: Double,
        requestedLoanAmount: Double,
        loanTermMonths: Int,
        creditHistory: CreditHistoryStatus,
        existingMonthlyDebt: Double,
        employmentType: EmploymentType,
        propertyOwnership: PropertyOwnership,
        modelType: MlModelType,
        currencySymbol: String = "$"
    ): RiskAssessmentResult {
        val data = prepared ?: run {
            trainAndEvaluate()
            prepared!!
        }

        val rawVec = LoanPreprocessing.encodeApplicant(
            annualIncome = annualIncome,
            requestedLoanAmount = requestedLoanAmount,
            loanTermMonths = loanTermMonths,
            creditHistory = creditHistory,
            existingMonthlyDebt = existingMonthlyDebt,
            employmentType = employmentType,
            propertyOwnership = propertyOwnership
        )
        val scaledVec = LoanPreprocessing.scaleRow(rawVec, data.means, data.stds)

        val prob = when (modelType) {
            MlModelType.LOGISTIC_REGRESSION -> logReg.predictProbability(scaledVec)
            MlModelType.DECISION_TREE -> decisionTree.predictProbability(rawVec)
        }.coerceIn(0.01, 0.99)

        val score100 = (prob * 100.0).roundToInt().coerceIn(1, 99)
        val band = when {
            score100 < 38 -> RiskBand.LOW
            score100 < 66 -> RiskBand.MODERATE
            else -> RiskBand.HIGH
        }

        val dti = (existingMonthlyDebt / (annualIncome / 12.0).coerceAtLeast(1.0)) * 100.0
        val lti = requestedLoanAmount / annualIncome.coerceAtLeast(1.0)
        val emi = LoanPreprocessing.estimateMonthlyPayment(requestedLoanAmount, loanTermMonths)

        val contributions = buildExplanations(
            scaledVec = scaledVec,
            annualIncome = annualIncome,
            requestedLoanAmount = requestedLoanAmount,
            loanTermMonths = loanTermMonths,
            creditHistory = creditHistory,
            existingMonthlyDebt = existingMonthlyDebt,
            dti = dti,
            lti = lti,
            employmentType = employmentType,
            propertyOwnership = propertyOwnership,
            currency = currencySymbol,
            modelType = modelType
        )

        val limitations = listOf(
            "Trained on 420 synthetic demonstration records — does not reflect real-world default distributions.",
            "Outputs represent illustrative statistical alignment, never a real loan approval, denial, or credit offer.",
            "Fairness, disparate-impact auditing, regulatory compliance, and out-of-time validation are not performed.",
            "Interest-rate estimate for monthly payment (${"%.1f".format(9.5)}%) is illustrative only."
        )

        return RiskAssessmentResult(
            id = UUID.randomUUID().toString(),
            timestampMillis = System.currentTimeMillis(),
            applicantLabel = applicantLabel.ifBlank { "Fictional Applicant" },
            annualIncome = annualIncome,
            requestedLoanAmount = requestedLoanAmount,
            loanTermMonths = loanTermMonths,
            creditHistory = creditHistory,
            existingMonthlyDebt = existingMonthlyDebt,
            employmentType = employmentType,
            propertyOwnership = propertyOwnership,
            modelUsed = modelType,
            engineSource = latestSummary?.engineSource ?: "On-Device Kotlin ML",
            riskProbability = prob,
            riskScore100 = score100,
            riskBand = band,
            debtToIncomeRatio = dti,
            loanToIncomeRatio = lti,
            estimatedMonthlyPayment = emi,
            contributions = contributions,
            limitations = limitations
        )
    }

    private fun buildExplanations(
        scaledVec: DoubleArray,
        annualIncome: Double,
        requestedLoanAmount: Double,
        loanTermMonths: Int,
        creditHistory: CreditHistoryStatus,
        existingMonthlyDebt: Double,
        dti: Double,
        lti: Double,
        employmentType: EmploymentType,
        propertyOwnership: PropertyOwnership,
        currency: String,
        modelType: MlModelType
    ): List<FeatureContribution> {
        val displayValues = listOf(
            "$currency${String.format(Locale.US, "%,.0f", annualIncome)}",
            "$currency${String.format(Locale.US, "%,.0f", requestedLoanAmount)}",
            "$loanTermMonths months",
            if (creditHistory == CreditHistoryStatus.ESTABLISHED_GOOD) "No prior defaults" else "Past delinquency / limited",
            "$currency${String.format(Locale.US, "%,.0f", existingMonthlyDebt)}/mo",
            String.format(Locale.US, "%.1f%%", dti),
            String.format(Locale.US, "%.2fx", lti),
            employmentType.label,
            propertyOwnership.label
        )

        return LoanPreprocessing.FEATURE_NAMES.mapIndexed { idx, name ->
            val impact = if (modelType == MlModelType.LOGISTIC_REGRESSION) {
                logReg.weights[idx] * scaledVec[idx]
            } else {
                // Combine tree importance sign with linear direction for clear educational interpretation
                val sign = if (logReg.weights[idx] * scaledVec[idx] >= 0) 1.0 else -1.0
                sign * decisionTree.normalizedImportances[idx] * 3.0
            }
            val directionText = when {
                impact > 0.25 -> "Raises illustrative risk relative to synthetic training mean"
                impact < -0.25 -> "Lowers illustrative risk relative to synthetic training mean"
                else -> "Near neutral impact against synthetic baseline"
            }
            FeatureContribution(
                featureName = name,
                applicantValueDisplay = displayValues[idx],
                impactScore = impact,
                explanation = directionText
            )
        }.sortedByDescending { abs(it.impactScore) }.take(6)
    }

    private fun evaluateModel(
        modelType: MlModelType,
        yTrue: IntArray,
        yProb: DoubleArray,
        importances: List<FeatureImportanceItem>,
        trainCount: Int
    ): ModelMetrics {
        var tp = 0; var tn = 0; var fp = 0; var fn = 0
        for (i in yTrue.indices) {
            val pred = if (yProb[i] >= 0.5) 1 else 0
            when {
                pred == 1 && yTrue[i] == 1 -> tp++
                pred == 0 && yTrue[i] == 0 -> tn++
                pred == 1 && yTrue[i] == 0 -> fp++
                else -> fn++
            }
        }
        val total = (tp + tn + fp + fn).coerceAtLeast(1)
        val acc = (tp + tn).toDouble() / total
        val prec = if (tp + fp > 0) tp.toDouble() / (tp + fp) else 0.0
        val rec = if (tp + fn > 0) tp.toDouble() / (tp + fn) else 0.0
        val f1 = if (prec + rec > 0) 2 * prec * rec / (prec + rec) else 0.0

        val rocCurve = computeRocCurve(yTrue, yProb)
        val auc = computeAuc(rocCurve)

        return ModelMetrics(
            modelType = modelType,
            accuracy = acc,
            precision = prec,
            recall = rec,
            f1Score = f1,
            rocAuc = auc,
            confusionMatrix = ConfusionMatrix(tn, fp, fn, tp),
            rocCurve = rocCurve,
            featureImportances = importances,
            trainSamples = trainCount,
            testSamples = yTrue.size
        )
    }

    private fun computeRocCurve(yTrue: IntArray, yProb: DoubleArray): List<RocPoint> {
        val totalPos = yTrue.count { it == 1 }.coerceAtLeast(1)
        val totalNeg = yTrue.count { it == 0 }.coerceAtLeast(1)
        val thresholds = (0..25).map { 1.0 - it / 25.0 }
        return thresholds.map { th ->
            var tp = 0; var fp = 0
            for (i in yTrue.indices) {
                if (yProb[i] >= th) {
                    if (yTrue[i] == 1) tp++ else fp++
                }
            }
            RocPoint(fpr = fp.toDouble() / totalNeg, tpr = tp.toDouble() / totalPos)
        }.sortedBy { it.fpr }
    }

    private fun computeAuc(roc: List<RocPoint>): Double {
        var auc = 0.0
        for (i in 1 until roc.size) {
            val dx = (roc[i].fpr - roc[i - 1].fpr).coerceAtLeast(0.0)
            val avgY = (roc[i].tpr + roc[i - 1].tpr) / 2.0
            auc += dx * avgY
        }
        return auc.coerceIn(0.0, 1.0)
    }
}
