package com.example.engine

import com.example.model.CleanedDataset
import com.example.model.CleaningConfig
import com.example.model.CleaningOperationLog
import com.example.model.DataType
import com.example.model.MissingValueStrategy
import com.example.model.OutlierStrategy
import com.example.model.ParsedDataset
import java.util.Locale
import kotlin.math.pow
import kotlin.math.sqrt

object DataCleaningEngine {

    private val nullTokens = setOf("", "null", "na", "n/a", "nan", "none", "-", "?")

    /**
     * Runs a reproducible, non-destructive preprocessing pipeline on [dataset].
     * Never mutates the original [ParsedDataset.rawRows].
     */
    fun clean(dataset: ParsedDataset, config: CleaningConfig): CleanedDataset {
        val logs = mutableListOf<CleaningOperationLog>()
        val originalCount = dataset.rawRows.size
        val headers = dataset.headers
        val headerIndexMap = headers.withIndex().associate { it.value to it.index }

        val targetFeatures = config.selectedFeatures
            .filter { it in headerIndexMap }
            .ifEmpty { dataset.numericColumns.take(4) }

        if (targetFeatures.isEmpty()) {
            throw IllegalArgumentException("Please select at least one numeric feature column for analysis.")
        }

        // Step 1: Copy rows (preserve original dataset immutably)
        var workingRows = dataset.rawRows.map { it.toMutableList() }.toMutableList()

        // Step 2: Deduplicate rows
        var duplicatesRemoved = 0
        if (config.removeDuplicates) {
            val seen = mutableSetOf<String>()
            val deduped = mutableListOf<MutableList<String>>()
            for (row in workingRows) {
                val key = row.joinToString("\u001F") { it.trim().lowercase(Locale.US) }
                if (seen.add(key)) {
                    deduped.add(row)
                } else {
                    duplicatesRemoved++
                }
            }
            workingRows = deduped
            logs.add(
                CleaningOperationLog(
                    step = "Duplicate Removal",
                    detail = if (duplicatesRemoved > 0) "Removed $duplicatesRemoved exact duplicate customer records." else "No duplicate rows detected.",
                    rowsAffected = duplicatesRemoved
                )
            )
        }

        // Step 3: Detect missing / invalid numeric cells in target features
        val featureIndices = targetFeatures.map { headerIndexMap.getValue(it) }
        var missingHandled = 0
        var invalidFixed = 0

        // Gather valid values per feature for mean/median computation
        val featureValidValues = featureIndices.map { colIdx ->
            workingRows.mapNotNull { row ->
                val raw = row.getOrElse(colIdx) { "" }.trim()
                if (raw.lowercase(Locale.US) in nullTokens) null else DatasetParser.parseCleanDouble(raw)
            }.sorted()
        }

        val featureFillValues = featureValidValues.map { sorted ->
            when {
                sorted.isEmpty() -> 0.0
                config.missingStrategy == MissingValueStrategy.MEAN -> sorted.average()
                config.missingStrategy == MissingValueStrategy.ZERO -> 0.0
                else -> DatasetParser.percentile(sorted, 50.0)
            }
        }

        val imputedRows = mutableListOf<MutableList<String>>()
        for (row in workingRows) {
            var dropRow = false
            featureIndices.forEachIndexed { fIdx, colIdx ->
                val raw = row.getOrElse(colIdx) { "" }.trim()
                val isNullToken = raw.lowercase(Locale.US) in nullTokens
                val parsed = if (isNullToken) null else DatasetParser.parseCleanDouble(raw)

                if (parsed == null) {
                    if (isNullToken) missingHandled++ else invalidFixed++
                    if (config.missingStrategy == MissingValueStrategy.DROP_ROW) {
                        dropRow = true
                    } else {
                        val replacement = featureFillValues[fIdx]
                        row[colIdx] = formatCleanNumber(replacement)
                    }
                } else {
                    // Canonical numeric string (strips currency symbols/commas)
                    if (raw != parsed.toString() && (raw.contains('$') || raw.contains(',') || raw.contains('%') || raw.contains('€') || raw.contains('₹'))) {
                        invalidFixed++
                    }
                    row[colIdx] = formatCleanNumber(parsed)
                }
            }
            if (!dropRow) imputedRows.add(row)
        }
        workingRows = imputedRows

        logs.add(
            CleaningOperationLog(
                step = "Missing & Type Handling (${config.missingStrategy.label})",
                detail = "Processed $missingHandled missing cells and normalized/fixed $invalidFixed non-standard numeric entries.",
                rowsAffected = missingHandled + invalidFixed
            )
        )

        if (workingRows.size < 3) {
            throw IllegalArgumentException("At least 3 valid customer rows remain required after cleaning to run clustering.")
        }

        // Step 4: Outlier inspection & handling via IQR fences
        var outliersHandled = 0
        if (config.outlierStrategy != OutlierStrategy.KEEP) {
            val fences = featureIndices.map { colIdx ->
                val vals = workingRows.mapNotNull { DatasetParser.parseCleanDouble(it.getOrElse(colIdx) { "" }) }.sorted()
                val q1 = DatasetParser.percentile(vals, 25.0)
                val q3 = DatasetParser.percentile(vals, 75.0)
                val iqr = q3 - q1
                if (iqr > 0.0) (q1 - 1.5 * iqr) to (q3 + 1.5 * iqr) else null
            }

            val afterOutlierRows = mutableListOf<MutableList<String>>()
            for (row in workingRows) {
                var isExtremeRow = false
                featureIndices.forEachIndexed { fIdx, colIdx ->
                    val fence = fences[fIdx] ?: return@forEachIndexed
                    val v = DatasetParser.parseCleanDouble(row[colIdx]) ?: return@forEachIndexed
                    if (v < fence.first || v > fence.second) {
                        outliersHandled++
                        when (config.outlierStrategy) {
                            OutlierStrategy.CAP_IQR -> {
                                val capped = v.coerceIn(fence.first, fence.second)
                                row[colIdx] = formatCleanNumber(capped)
                            }
                            OutlierStrategy.REMOVE_IQR -> isExtremeRow = true
                            OutlierStrategy.KEEP -> Unit
                        }
                    }
                }
                if (!isExtremeRow) afterOutlierRows.add(row)
            }
            if (afterOutlierRows.size >= 3) {
                workingRows = afterOutlierRows
            }
            logs.add(
                CleaningOperationLog(
                    step = "Outlier Handling (${config.outlierStrategy.label})",
                    detail = if (outliersHandled > 0) "Handled $outliersHandled IQR outlier values." else "No statistical IQR outliers triggered.",
                    rowsAffected = outliersHandled
                )
            )
        } else {
            logs.add(
                CleaningOperationLog(
                    step = "Outlier Inspection",
                    detail = "Preserved all valid outliers (keep strategy).",
                    rowsAffected = 0
                )
            )
        }

        // Step 5: Build numeric feature matrix
        val nRows = workingRows.size
        val nCols = featureIndices.size
        val numericMatrix = Array(nRows) { r ->
            DoubleArray(nCols) { c ->
                DatasetParser.parseCleanDouble(workingRows[r][featureIndices[c]]) ?: featureFillValues[c]
            }
        }

        // Step 6: StandardScaler z-score normalization
        val means = DoubleArray(nCols)
        val stds = DoubleArray(nCols)
        for (c in 0 until nCols) {
            var sum = 0.0
            for (r in 0 until nRows) sum += numericMatrix[r][c]
            val mean = sum / nRows
            means[c] = mean

            var varSum = 0.0
            for (r in 0 until nRows) varSum += (numericMatrix[r][c] - mean).pow(2)
            val std = sqrt(varSum / nRows)
            stds[c] = if (std < 1e-9) 1.0 else std
        }

        val scaledMatrix = Array(nRows) { r ->
            DoubleArray(nCols) { c ->
                if (config.normalizeWithStandardScaler) {
                    (numericMatrix[r][c] - means[c]) / stds[c]
                } else {
                    numericMatrix[r][c]
                }
            }
        }

        logs.add(
            CleaningOperationLog(
                step = "Feature Scaling",
                detail = if (config.normalizeWithStandardScaler) {
                    "Applied StandardScaler z-score normalization (mean = 0, std = 1) across $nCols features."
                } else {
                    "Scaling disabled; raw cleaned feature units retained."
                },
                rowsAffected = if (config.normalizeWithStandardScaler) nRows else 0
            )
        )

        // Re-profile cleaned dataset
        val cleanedStringRows = workingRows.map { it.toList() }
        val newProfiles = headers.mapIndexed { idx, colName ->
            DatasetParser.profileColumn(colName, idx, cleanedStringRows.map { it.getOrElse(idx) { "" } })
        }

        return CleanedDataset(
            sourceFileName = dataset.fileName,
            headers = headers,
            rows = cleanedStringRows,
            numericMatrix = numericMatrix,
            scaledMatrix = scaledMatrix,
            featureNames = targetFeatures,
            featureMeans = means,
            featureStds = stds,
            columnProfiles = newProfiles,
            originalRowCount = originalCount,
            duplicatesRemoved = duplicatesRemoved,
            missingCellsHandled = missingHandled,
            outliersHandled = outliersHandled,
            invalidCellsFixed = invalidFixed,
            isNormalized = config.normalizeWithStandardScaler,
            logs = logs
        )
    }

    private fun formatCleanNumber(value: Double): String {
        return if (value % 1.0 == 0.0 && kotlin.math.abs(value) < 1e12) {
            value.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", value)
        }
    }

    fun getNumericFeatureStats(dataset: ParsedDataset) =
        dataset.columnProfiles.filter { it.dataType == DataType.NUMERIC }
}
