package com.example.data.repository

import com.example.data.db.AssessmentDao
import com.example.data.db.AssessmentEntity
import com.example.data.remote.LoanWiseApiClient
import com.example.data.remote.RemotePredictRequest
import com.example.data.remote.RemotePredictResponse
import com.example.ml.LoanPreprocessing
import com.example.model.CreditHistoryStatus
import com.example.model.EmploymentType
import com.example.model.FeatureContribution
import com.example.model.MlModelType
import com.example.model.PropertyOwnership
import com.example.model.RiskAssessmentResult
import com.example.model.RiskBand
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class LoanWiseRepository(private val dao: AssessmentDao) {

    val historyFlow: Flow<List<AssessmentEntity>> = dao.observeAll()

    suspend fun saveAssessment(result: RiskAssessmentResult) = withContext(Dispatchers.IO) {
        val arr = JSONArray()
        result.contributions.forEach { c ->
            arr.put(JSONObject().apply {
                put("featureName", c.featureName)
                put("applicantValueDisplay", c.applicantValueDisplay)
                put("impactScore", c.impactScore)
                put("explanation", c.explanation)
            })
        }
        dao.insert(
            AssessmentEntity(
                id = result.id,
                timestampMillis = result.timestampMillis,
                applicantLabel = result.applicantLabel,
                annualIncome = result.annualIncome,
                requestedLoanAmount = result.requestedLoanAmount,
                loanTermMonths = result.loanTermMonths,
                creditHistoryCode = result.creditHistory.code,
                existingMonthlyDebt = result.existingMonthlyDebt,
                employmentType = result.employmentType.name,
                propertyOwnership = result.propertyOwnership.name,
                modelUsed = result.modelUsed.name,
                engineSource = result.engineSource,
                riskProbability = result.riskProbability,
                riskScore100 = result.riskScore100,
                riskBand = result.riskBand.name,
                debtToIncomeRatio = result.debtToIncomeRatio,
                loanToIncomeRatio = result.loanToIncomeRatio,
                estimatedMonthlyPayment = result.estimatedMonthlyPayment,
                contributionsJson = arr.toString()
            )
        )
    }

    suspend fun loadAssessment(id: String): RiskAssessmentResult? = withContext(Dispatchers.IO) {
        val entity = dao.getById(id) ?: return@withContext null
        val contribs = runCatching {
            val arr = JSONArray(entity.contributionsJson)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                FeatureContribution(
                    featureName = o.optString("featureName"),
                    applicantValueDisplay = o.optString("applicantValueDisplay"),
                    impactScore = o.optDouble("impactScore", 0.0),
                    explanation = o.optString("explanation")
                )
            }
        }.getOrDefault(emptyList())

        RiskAssessmentResult(
            id = entity.id,
            timestampMillis = entity.timestampMillis,
            applicantLabel = entity.applicantLabel,
            annualIncome = entity.annualIncome,
            requestedLoanAmount = entity.requestedLoanAmount,
            loanTermMonths = entity.loanTermMonths,
            creditHistory = if (entity.creditHistoryCode >= 0.5) CreditHistoryStatus.ESTABLISHED_GOOD else CreditHistoryStatus.LIMITED_OR_PAST_DELINQUENCY,
            existingMonthlyDebt = entity.existingMonthlyDebt,
            employmentType = runCatching { EmploymentType.valueOf(entity.employmentType) }.getOrDefault(EmploymentType.SALARIED),
            propertyOwnership = runCatching { PropertyOwnership.valueOf(entity.propertyOwnership) }.getOrDefault(PropertyOwnership.RENT),
            modelUsed = runCatching { MlModelType.valueOf(entity.modelUsed) }.getOrDefault(MlModelType.LOGISTIC_REGRESSION),
            engineSource = entity.engineSource,
            riskProbability = entity.riskProbability,
            riskScore100 = entity.riskScore100,
            riskBand = runCatching { RiskBand.valueOf(entity.riskBand) }.getOrDefault(RiskBand.MODERATE),
            debtToIncomeRatio = entity.debtToIncomeRatio,
            loanToIncomeRatio = entity.loanToIncomeRatio,
            estimatedMonthlyPayment = entity.estimatedMonthlyPayment.takeIf { it > 0 }
                ?: LoanPreprocessing.estimateMonthlyPayment(entity.requestedLoanAmount, entity.loanTermMonths),
            contributions = contribs,
            limitations = listOf(
                "Trained on synthetic demonstration records — never valid for real lending decisions.",
                "Outputs represent illustrative model alignment, not a loan approval or rejection.",
                "No regulatory, fairness, or independent validation audit has been conducted."
            )
        )
    }

    suspend fun deleteAssessment(id: String) = withContext(Dispatchers.IO) {
        dao.deleteById(id)
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        dao.clearAll()
    }

    suspend fun pingRemote(url: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val h = LoanWiseApiClient.create(url).health()
            "Connected: ${h.engine.ifBlank { "FastAPI" }} (${h.dataset_records} synthetic records)"
        }
    }

    suspend fun predictRemote(
        url: String,
        local: RiskAssessmentResult
    ): Result<RemotePredictResponse> = withContext(Dispatchers.IO) {
        runCatching {
            LoanWiseApiClient.create(url).predict(
                RemotePredictRequest(
                    applicant_label = local.applicantLabel,
                    annual_income = local.annualIncome,
                    requested_loan_amount = local.requestedLoanAmount,
                    loan_term_months = local.loanTermMonths,
                    credit_history = if (local.creditHistory == CreditHistoryStatus.ESTABLISHED_GOOD) 1 else 0,
                    existing_monthly_debt = local.existingMonthlyDebt,
                    employment_type = local.employmentType.name,
                    property_ownership = local.propertyOwnership.name,
                    model_type = if (local.modelUsed == MlModelType.LOGISTIC_REGRESSION) "logistic_regression" else "decision_tree"
                )
            )
        }
    }
}
