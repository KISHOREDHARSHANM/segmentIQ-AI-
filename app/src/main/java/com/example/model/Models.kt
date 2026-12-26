package com.example.model

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.SegmentPalette

enum class AppRoute(val title: String, val shortTitle: String, val stepNumber: Int? = null) {
    OVERVIEW("Overview", "Overview"),
    CUSTOMER_ANALYTICS("Customer Analytics", "Analytics"),
    UPLOAD_DATASET("Upload Dataset", "Upload", 1),
    DATA_CLEANING("Data Cleaning", "Clean", 3),
    SEGMENTATION("Segmentation", "Segment", 5),
    SEGMENT_INSIGHTS("Segment Insights", "Insights", 7),
    MARKETING_INTELLIGENCE("Marketing Intelligence", "Marketing", 8),
    REPORTS("Reports", "Reports", 9),
    ANALYSIS_HISTORY("Analysis History", "History"),
    SETTINGS("Settings", "Settings")
}

enum class DataType(val label: String) {
    NUMERIC("Numeric"),
    CATEGORICAL("Categorical"),
    DATE("Date"),
    IDENTIFIER("ID"),
    BOOLEAN("Boolean"),
    UNKNOWN("Mixed")
}

enum class SemanticField(val displayName: String, val aliases: List<String>, val requiredForClustering: Boolean) {
    CUSTOMER_ID("Customer ID", listOf("customerid", "customer_id", "custid", "cust_id", "id", "client_id", "user_id"), false),
    AGE("Age", listOf("age", "customer_age", "years"), false),
    GENDER("Gender", listOf("gender", "sex"), false),
    ANNUAL_INCOME("Annual Income", listOf("annualincome", "annual_income", "income", "salary", "yearly_income", "annual income (k$)"), true),
    SPENDING_SCORE("Spending Score", listOf("spendingscore", "spending_score", "spending score (1-100)", "spend_score", "score"), true),
    PURCHASE_FREQUENCY("Purchase Frequency", listOf("purchasefrequency", "purchase_frequency", "frequency", "orders", "num_purchases", "visits", "purchase_count"), false),
    TOTAL_PURCHASE_AMOUNT("Total Purchase Amount", listOf("totalpurchaseamount", "total_purchase_amount", "total_spend", "total_spent", "monetary", "revenue", "amount", "spend"), false),
    LAST_PURCHASE_DATE("Last Purchase Date", listOf("lastpurchasedate", "last_purchase_date", "recency_date", "last_order_date", "purchase_date"), false),
    PRODUCT_CATEGORY("Product Category", listOf("productcategory", "product_category", "category", "preferred_category", "department"), false)
}

data class ColumnProfile(
    val name: String,
    val index: Int,
    val dataType: DataType,
    val missingCount: Int,
    val invalidNumericCount: Int,
    val uniqueCount: Int,
    val min: Double? = null,
    val max: Double? = null,
    val mean: Double? = null,
    val median: Double? = null,
    val stdDev: Double? = null,
    val q1: Double? = null,
    val q3: Double? = null,
    val outlierCount: Int = 0,
    val sampleValues: List<String> = emptyList()
)

data class ParsedDataset(
    val fileName: String,
    val fileFormat: String,
    val fileSizeBytes: Long,
    val headers: List<String>,
    val rawRows: List<List<String>>,
    val columnProfiles: List<ColumnProfile>,
    val duplicateRowCount: Int,
    val columnMapping: Map<SemanticField, String>,
    val isSampleDataset: Boolean = false
) {
    val rowCount: Int get() = rawRows.size
    val columnCount: Int get() = headers.size
    val totalMissingCells: Int get() = columnProfiles.sumOf { it.missingCount }
    val numericColumns: List<String>
        get() = columnProfiles.filter { it.dataType == DataType.NUMERIC }.map { it.name }
}

enum class MissingValueStrategy(val label: String, val description: String) {
    MEDIAN("Impute Median", "Fill missing numeric cells with column median (robust to outliers)"),
    MEAN("Impute Mean", "Fill missing numeric cells with column average"),
    DROP_ROW("Drop Incomplete Rows", "Remove rows that contain missing values in numeric columns"),
    ZERO("Fill with Zero", "Replace missing numeric entries with 0.0")
}

enum class OutlierStrategy(val label: String, val description: String) {
    KEEP("Keep All Outliers", "Preserve valid extreme values in clustering"),
    CAP_IQR("Cap via IQR Fences", "Winsorize values beyond Q1 - 1.5*IQR and Q3 + 1.5*IQR"),
    REMOVE_IQR("Remove Extreme Outliers", "Exclude rows exceeding IQR fences")
}

data class CleaningConfig(
    val removeDuplicates: Boolean = true,
    val missingStrategy: MissingValueStrategy = MissingValueStrategy.MEDIAN,
    val outlierStrategy: OutlierStrategy = OutlierStrategy.KEEP,
    val normalizeWithStandardScaler: Boolean = true,
    val selectedFeatures: List<String> = emptyList()
)

data class CleaningOperationLog(
    val step: String,
    val detail: String,
    val rowsAffected: Int
)

data class CleanedDataset(
    val sourceFileName: String,
    val headers: List<String>,
    val rows: List<List<String>>,
    val numericMatrix: Array<DoubleArray>, // raw numeric values (after cleaning, before scaling)
    val scaledMatrix: Array<DoubleArray>,  // z-score normalized if enabled, else copy of numericMatrix
    val featureNames: List<String>,
    val featureMeans: DoubleArray,
    val featureStds: DoubleArray,
    val columnProfiles: List<ColumnProfile>,
    val originalRowCount: Int,
    val duplicatesRemoved: Int,
    val missingCellsHandled: Int,
    val outliersHandled: Int,
    val invalidCellsFixed: Int,
    val isNormalized: Boolean,
    val logs: List<CleaningOperationLog>
) {
    val rowCount: Int get() = rows.size
}

data class ElbowPoint(
    val k: Int,
    val inertia: Double,
    val silhouetteScore: Double
)

data class CustomerClusterPoint(
    val rowIndex: Int,
    val customerId: String,
    val clusterId: Int,
    val segmentName: String,
    val featureValues: Map<String, Double>,
    val rawAttributes: Map<String, String>,
    val distanceToCentroid: Double,
    val silhouetteValue: Double
)

data class MarketingAction(
    val title: String,
    val channel: String,
    val priority: String,
    val rationale: String,
    val actionItems: List<String>
)

data class SegmentProfile(
    val clusterId: Int,
    val name: String,
    val badgeTag: String,
    val colorHex: Long,
    val customerCount: Int,
    val percentage: Double,
    val avgIncome: Double?,
    val avgSpendingScore: Double?,
    val avgPurchaseFrequency: Double?,
    val avgTotalPurchase: Double?,
    val avgAge: Double?,
    val featureAverages: Map<String, Double>,
    val ruleExplanation: String,
    val characteristics: List<String>,
    val marketingActions: List<MarketingAction>
) {
    val color: Color get() = Color(colorHex)
}

data class SegmentationResult(
    val analysisId: String,
    val analysisName: String,
    val datasetName: String,
    val timestampMillis: Long,
    val k: Int,
    val recommendedK: Int,
    val inertia: Double,
    val silhouetteScore: Double,
    val iterationsRun: Int,
    val usedFeatures: List<String>,
    val normalized: Boolean,
    val totalCustomers: Int,
    val engineSource: String, // "On-Device Kotlin K-Means++" or "Remote FastAPI Scikit-learn"
    val elbowCurve: List<ElbowPoint>,
    val segments: List<SegmentProfile>,
    val points: List<CustomerClusterPoint>,
    val centroids: List<Map<String, Double>>,
    val highValuePercentage: Double
)

data class AnalysisNotification(
    val id: String,
    val title: String,
    val message: String,
    val timestampMillis: Long,
    val isWarning: Boolean = false
)

data class AiNarrativeResult(
    val isPlaceholder: Boolean,
    val headline: String,
    val executiveSummary: String,
    val priorityMoves: List<String>,
    val riskWatchout: String,
    val disclaimer: String
)

data class AppSettings(
    val darkMode: Boolean = false,
    val currencySymbol: String = "$",
    val defaultClusterCount: Int = 4,
    val maxUploadSizeMb: Int = 15,
    val useRemoteBackend: Boolean = false,
    val remoteBackendUrl: String = "http://10.0.2.2:8000/",
    val analystName: String = "Data Analyst",
    val analystEmail: String = "workspace@segmentiq.local"
)

sealed interface AsyncOperationState {
    data object Idle : AsyncOperationState
    data class Running(val message: String, val progress: Float = 0f) : AsyncOperationState
    data class Success(val message: String) : AsyncOperationState
    data class Error(val message: String) : AsyncOperationState
}

fun segmentColorLong(clusterId: Int): Long {
    val colors = listOf(
        0xFF168C87L, // Primary Teal
        0xFF4F75C2L, // Secondary Blue
        0xFF8270C9L, // Accent Purple
        0xFFDDA23AL, // Warning Amber
        0xFFD95C5CL, // Danger Coral
        0xFF193B55L, // Primary Navy
        0xFF23966AL, // Success Emerald
        0xFF3E92CCL  // Sky Blue
    )
    return colors[clusterId.mod(colors.size)]
}

fun segmentColorCompose(clusterId: Int): Color = SegmentPalette[clusterId.mod(SegmentPalette.size)]
