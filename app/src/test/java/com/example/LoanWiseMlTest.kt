package com.example

import com.example.export.LoanCsvExporter
import com.example.ml.LoanMlEngine
import com.example.model.CreditHistoryStatus
import com.example.model.EmploymentType
import com.example.model.MlModelType
import com.example.model.PropertyOwnership
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LoanWiseMlTest {

    @Test
    fun trainEvaluateCompareAndPredict_behavesRealistically() {
        val engine = LoanMlEngine()
        val summary = engine.trainAndEvaluate()

        assertEquals(420, summary.totalRecords)
        assertTrue("Missing values should be detected and imputed", summary.missingValuesImputed > 0)
        assertTrue("LogReg accuracy should beat random", summary.logisticRegression.accuracy > 0.65)
        assertTrue("LogReg ROC-AUC should be strong", summary.logisticRegression.rocAuc > 0.70)
        assertTrue("Decision Tree accuracy should beat random", summary.decisionTree.accuracy > 0.60)
        assertTrue("Decision Tree ROC-AUC should be solid", summary.decisionTree.rocAuc > 0.65)

        val lowRisk = engine.predict(
            applicantLabel = "Maya Lin (Demo)",
            annualIncome = 92000.0,
            requestedLoanAmount = 18000.0,
            loanTermMonths = 36,
            creditHistory = CreditHistoryStatus.ESTABLISHED_GOOD,
            existingMonthlyDebt = 650.0,
            employmentType = EmploymentType.SALARIED,
            propertyOwnership = PropertyOwnership.MORTGAGE,
            modelType = MlModelType.LOGISTIC_REGRESSION
        )

        val highRisk = engine.predict(
            applicantLabel = "Alex Rivera (Demo)",
            annualIncome = 38000.0,
            requestedLoanAmount = 26000.0,
            loanTermMonths = 60,
            creditHistory = CreditHistoryStatus.LIMITED_OR_PAST_DELINQUENCY,
            existingMonthlyDebt = 1380.0,
            employmentType = EmploymentType.CONTRACT,
            propertyOwnership = PropertyOwnership.RENT,
            modelType = MlModelType.LOGISTIC_REGRESSION
        )

        assertTrue(
            "Low-debt salaried applicant (${lowRisk.riskScore100}) should score lower than high-debt delinquent (${highRisk.riskScore100})",
            lowRisk.riskScore100 < highRisk.riskScore100
        )
        assertTrue(lowRisk.contributions.isNotEmpty())
        assertTrue(highRisk.limitations.isNotEmpty())

        val treePred = engine.predict(
            applicantLabel = "David Okafor (Demo)",
            annualIncome = 64000.0,
            requestedLoanAmount = 28000.0,
            loanTermMonths = 48,
            creditHistory = CreditHistoryStatus.ESTABLISHED_GOOD,
            existingMonthlyDebt = 1450.0,
            employmentType = EmploymentType.SELF_EMPLOYED,
            propertyOwnership = PropertyOwnership.RENT,
            modelType = MlModelType.DECISION_TREE
        )
        assertTrue(treePred.riskScore100 in 1..99)

        val modelsCsv = LoanCsvExporter.generateModelReportCsv(summary)
        assertTrue(modelsCsv.contains("EDUCATIONAL DEMONSTRATION"))
        assertTrue(modelsCsv.contains("Logistic Regression"))
        assertTrue(modelsCsv.contains("Decision Tree Classifier"))
    }
}
