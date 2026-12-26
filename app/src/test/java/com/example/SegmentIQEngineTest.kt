package com.example

import com.example.engine.DataCleaningEngine
import com.example.engine.DatasetParser
import com.example.engine.KMeansEngine
import com.example.engine.SampleDatasetGenerator
import com.example.export.ReportExporter
import com.example.model.CleaningConfig
import com.example.model.MissingValueStrategy
import com.example.model.OutlierStrategy
import com.example.model.SemanticField
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SegmentIQEngineTest {

    @Test
    fun parseCleanClusterAndExportPipeline_runsEndToEnd() {
        val parsed = DatasetParser.parseCsvString(
            csvContent = SampleDatasetGenerator.sampleCsv,
            fileName = "retail_customers_sample.csv",
            isSample = true
        )
        assertEquals(80, parsed.rowCount)
        assertEquals(9, parsed.columnCount)
        assertTrue("Expected intentional missing cells detected", parsed.totalMissingCells >= 2)
        assertTrue("Expected duplicate row detected", parsed.duplicateRowCount >= 1)
        assertTrue("Expected AnnualIncome auto-mapped", SemanticField.ANNUAL_INCOME in parsed.columnMapping)
        assertTrue("Expected SpendingScore auto-mapped", SemanticField.SPENDING_SCORE in parsed.columnMapping)

        val cleaned = DataCleaningEngine.clean(
            dataset = parsed,
            config = CleaningConfig(
                removeDuplicates = true,
                missingStrategy = MissingValueStrategy.MEDIAN,
                outlierStrategy = OutlierStrategy.KEEP,
                normalizeWithStandardScaler = true,
                selectedFeatures = listOf("AnnualIncome", "SpendingScore", "PurchaseFrequency")
            )
        )
        assertTrue("Duplicate should be removed", cleaned.duplicatesRemoved >= 1)
        assertTrue("Missing values should be imputed", cleaned.missingCellsHandled >= 2)
        assertTrue("Scaled feature mean should be near zero", abs(cleaned.scaledMatrix.map { it[0] }.average()) < 1e-6)

        val result = KMeansEngine.runSegmentation(
            cleaned = cleaned,
            k = 4,
            columnMapping = parsed.columnMapping,
            analysisName = "Unit Test Run"
        )
        assertEquals(4, result.k)
        assertEquals(cleaned.rowCount, result.totalCustomers)
        assertEquals(cleaned.rowCount, result.points.size)
        assertTrue("Silhouette should be valid in [-1, 1]", result.silhouetteScore in -1.0..1.0)
        assertTrue("Elbow curve should be computed", result.elbowCurve.size >= 3)
        assertTrue("High-value segments should have marketing actions", result.segments.all { it.marketingActions.isNotEmpty() })

        val csvAssignments = ReportExporter.generateAssignmentsCsv(result)
        assertTrue(csvAssignments.contains("CustomerID,ClusterID,SegmentName"))
        val csvSummary = ReportExporter.generateSegmentSummaryCsv(result)
        assertTrue(csvSummary.contains("RuleExplanation"))
    }
}
