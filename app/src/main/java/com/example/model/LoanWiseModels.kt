package com.example.model

enum class AppRoute(val title: String, val shortLabel: String) {
    DASHBOARD("Dashboard", "Dashboard"),
    APPLICANT_INFO("Applicant Information", "Applicant"),
    RISK_ANALYSIS("Loan Risk Analysis", "Results"),
    MODEL_COMPARISON("Model Comparison", "Models"),
    ANALYTICS("Analytics & Visualisation", "Analytics"),
    ASSESSMENT_HISTORY("Assessment History", "History"),
    REPORTS("Reports & CSV Export", "Reports"),
    SETTINGS_ABOUT("Settings & About", "Settings")
}

enum class EmploymentType(val label: String, val code: Int) {
    SALARIED("Salaried", 0),
    SELF_EMPLOYED("Self-Employed", 1),
    CONTRACT("Contract / Freelance", 2),
    UNEMPLOYED("Unemployed", 3)
}

enum class PropertyOwnership(val label: String, val code: Int) {
    OWN("Own Outright", 0),
    MORTGAGE("Mortgage", 1),
    RENT("Rent", 2),
    OTHER("Other", 3)
}

enum class CreditHistoryStatus(val label: String, val code: Double) {
    ESTABLISHED_GOOD("Established / No Prior Defaults", 1.0),
    LIMITED_OR_PAST_DELINQUENCY("Limited / Past Delinquencies", 0.0)
}

enum class MlModelType(val label: String, val shortName: String) {
    LOGISTIC_REGRESSION("Logistic Regression", "LogReg"),
    DECISION_TREE("Decision Tree Classifier", "Decision Tree")
}

enum class RiskBand(val label: String, val description: String) {
    LOW("Lower Illustrative Risk", "Synthetic profile aligns more closely with lower-risk demonstration records."),
    MODERATE("Moderate Illustrative Risk", "Mixed financial signals; educational models indicate balanced sensitivity."),
    HIGH("Elevated Illustrative Risk", "Synthetic profile aligns with higher-risk demonstration records. Not a lending decision.")
}

data class ApplicantInput(
    val applicantLabel: String = "",
    val annualIncome: String = "",
    val requestedLoanAmount: String = "",
    val loanTermMonths: String = "36",
    val creditHistory: CreditHistoryStatus = CreditHistoryStatus.ESTABLISHED_GOOD,
    val existingMonthlyDebt: String = "",
    val employmentType: EmploymentType = EmploymentType.SALARIED,
    val propertyOwnership: PropertyOwnership = PropertyOwnership.MORTGAGE
)

data class FormValidationErrors(
    val applicantLabel: String? = null,
    val annualIncome: String? = null,
    val requestedLoanAmount: String? = null,
    val loanTermMonths: String? = null,
    val existingMonthlyDebt: String? = null
) {
    val hasErrors: Boolean
        get() = listOf(applicantLabel, annualIncome, requestedLoanAmount, loanTermMonths, existingMonthlyDebt).any { it != null }
}

data class SyntheticLoanRecord(
    val recordId: String,
    val annualIncome: Double?,
    val requestedLoanAmount: Double?,
    val loanTermMonths: Double?,
    val creditHistory: Double?, // 1.0 good, 0.0 past delinquency
    val existingMonthlyDebt: Double?,
    val employmentType: EmploymentType?,
    val propertyOwnership: PropertyOwnership?,
    val elevatedRiskLabel: Int // 1 = Elevated synthetic risk, 0 = Lower synthetic risk
)

data class RocPoint(
    val fpr: Double,
    val tpr: Double
)

data class ConfusionMatrix(
    val trueNegative: Int,
    val falsePositive: Int,
    val falseNegative: Int,
    val truePositive: Int
)

data class FeatureImportanceItem(
    val featureName: String,
    val score: Double, // Signed coefficient (LogReg) or normalized Gini importance (Tree)
    val isSigned: Boolean
)

data class ModelMetrics(
    val modelType: MlModelType,
    val accuracy: Double,
    val precision: Double,
    val recall: Double,
    val f1Score: Double,
    val rocAuc: Double,
    val confusionMatrix: ConfusionMatrix,
    val rocCurve: List<RocPoint>,
    val featureImportances: List<FeatureImportanceItem>,
    val trainSamples: Int,
    val testSamples: Int
)

data class FeatureContribution(
    val featureName: String,
    val applicantValueDisplay: String,
    val impactScore: Double, // Positive = increases illustrative risk, Negative = decreases
    val explanation: String
)

data class RiskAssessmentResult(
    val id: String,
    val timestampMillis: Long,
    val applicantLabel: String,
    val annualIncome: Double,
    val requestedLoanAmount: Double,
    val loanTermMonths: Int,
    val creditHistory: CreditHistoryStatus,
    val existingMonthlyDebt: Double,
    val employmentType: EmploymentType,
    val propertyOwnership: PropertyOwnership,
    val modelUsed: MlModelType,
    val engineSource: String,
    val riskProbability: Double, // 0.0..1.0 illustrative probability of elevated risk
    val riskScore100: Int,       // 0..100 illustrative risk score
    val riskBand: RiskBand,
    val debtToIncomeRatio: Double,
    val loanToIncomeRatio: Double,
    val estimatedMonthlyPayment: Double,
    val contributions: List<FeatureContribution>,
    val limitations: List<String>
)

data class TrainingSummary(
    val totalRecords: Int,
    val trainRecords: Int,
    val testRecords: Int,
    val missingValuesImputed: Int,
    val elevatedRiskRate: Double,
    val dtiDistribution: List<Double>,
    val riskProbabilityHistogramLogReg: List<Double>,
    val engineSource: String,
    val trainedAtMillis: Long,
    val logisticRegression: ModelMetrics,
    val decisionTree: ModelMetrics
)

data class LoanWiseSettings(
    val darkMode: Boolean = false,
    val currencySymbol: String = "$",
    val defaultModel: MlModelType = MlModelType.LOGISTIC_REGRESSION,
    val useRemoteBackend: Boolean = false,
    val remoteBackendUrl: String = "http://10.0.2.2:8000/"
)
