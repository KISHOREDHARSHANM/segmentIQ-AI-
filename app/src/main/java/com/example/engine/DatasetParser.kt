package com.example.engine

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.model.ColumnProfile
import com.example.model.DataType
import com.example.model.ParsedDataset
import com.example.model.SemanticField
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.BufferedReader
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.zip.ZipInputStream
import kotlin.math.pow
import kotlin.math.sqrt

object DatasetParser {

    private const val MAX_PREVIEW_SAMPLES = 4

    fun resolveDisplayName(context: Context, uri: Uri): String {
        var name: String? = null
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) name = cursor.getString(idx)
            }
        }
        return name ?: uri.lastPathSegment?.substringAfterLast('/') ?: "uploaded_dataset.csv"
    }

    fun resolveFileSize(context: Context, uri: Uri): Long {
        var size = -1L
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (idx >= 0 && !cursor.isNull(idx)) size = cursor.getLong(idx)
            }
        }
        return size
    }

    fun parseFromUri(
        context: Context,
        uri: Uri,
        maxSizeMb: Int = 15
    ): Result<ParsedDataset> {
        return runCatching {
            val fileName = resolveDisplayName(context, uri)
            val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
            if (ext !in listOf("csv", "xlsx", "xls", "tsv", "txt")) {
                throw IllegalArgumentException(
                    "Unsupported file format '.$ext'. Please upload a CSV, XLSX, or XLS customer dataset."
                )
            }
            val reportedSize = resolveFileSize(context, uri)
            val maxBytes = maxSizeMb.toLong() * 1024L * 1024L
            if (reportedSize > maxBytes) {
                throw IllegalArgumentException(
                    "File size (${"%.1f".format(reportedSize / (1024.0 * 1024.0))} MB) exceeds the $maxSizeMb MB limit configured in Settings."
                )
            }

            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("Unable to open the selected file. Please check file access permissions.")

            if (bytes.isEmpty()) {
                throw IllegalArgumentException("The uploaded file is empty (0 bytes).")
            }
            if (bytes.size > maxBytes) {
                throw IllegalArgumentException(
                    "File size (${"%.1f".format(bytes.size / (1024.0 * 1024.0))} MB) exceeds the $maxSizeMb MB limit."
                )
            }

            when {
                isOle2LegacyXls(bytes) -> {
                    throw IllegalArgumentException(
                        "Legacy binary Excel (.xls) detected. On-device parsing supports .csv and .xlsx natively. Please re-save as .xlsx/.csv, or connect the companion Python FastAPI backend in Settings."
                    )
                }
                ext == "xlsx" || isZipMagic(bytes) -> {
                    val table = parseXlsx(ByteArrayInputStream(bytes))
                    buildParsedDataset(fileName, "XLSX", bytes.size.toLong(), table.first, table.second)
                }
                else -> {
                    val delimiter = if (ext == "tsv") '\t' else ','
                    val text = bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF")
                    val table = parseCsvText(text, delimiter)
                    buildParsedDataset(
                        fileName,
                        if (ext == "tsv") "TSV" else "CSV",
                        bytes.size.toLong(),
                        table.first,
                        table.second
                    )
                }
            }
        }
    }

    fun parseCsvString(
        csvContent: String,
        fileName: String,
        isSample: Boolean = false
    ): ParsedDataset {
        val cleanText = csvContent.removePrefix("\uFEFF")
        val table = parseCsvText(cleanText, ',')
        return buildParsedDataset(
            fileName = fileName,
            fileFormat = "CSV",
            fileSizeBytes = cleanText.toByteArray(Charsets.UTF_8).size.toLong(),
            headers = table.first,
            rawRows = table.second,
            isSample = isSample
        )
    }

    private fun isZipMagic(bytes: ByteArray): Boolean =
        bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()

    private fun isOle2LegacyXls(bytes: ByteArray): Boolean =
        bytes.size >= 8 &&
            bytes[0] == 0xD0.toByte() &&
            bytes[1] == 0xCF.toByte() &&
            bytes[2] == 0x11.toByte() &&
            bytes[3] == 0xE0.toByte()

    private fun parseCsvText(text: String, preferredDelimiter: Char): Pair<List<String>, List<List<String>>> {
        val allRows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        val length = text.length

        // Detect delimiter if comma isn't present in header line
        val firstLine = text.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty()
        val delimiter = when {
            preferredDelimiter == '\t' -> '\t'
            firstLine.count { it == ';' } > firstLine.count { it == ',' } -> ';'
            firstLine.count { it == '\t' } > firstLine.count { it == ',' } -> '\t'
            else -> ','
        }

        while (i < length) {
            val c = text[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < length && text[i + 1] == '"') {
                        field.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    field.append(c)
                }
            } else {
                when (c) {
                    '"' -> inQuotes = true
                    delimiter -> {
                        currentRow.add(field.toString().trim())
                        field.setLength(0)
                    }
                    '\r' -> {
                        currentRow.add(field.toString().trim())
                        field.setLength(0)
                        if (currentRow.any { it.isNotEmpty() }) allRows.add(currentRow.toList())
                        currentRow.clear()
                        if (i + 1 < length && text[i + 1] == '\n') i++
                    }
                    '\n' -> {
                        currentRow.add(field.toString().trim())
                        field.setLength(0)
                        if (currentRow.any { it.isNotEmpty() }) allRows.add(currentRow.toList())
                        currentRow.clear()
                    }
                    else -> field.append(c)
                }
            }
            i++
        }
        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString().trim())
            if (currentRow.any { it.isNotEmpty() }) allRows.add(currentRow.toList())
        }

        if (allRows.size < 2) {
            throw IllegalArgumentException("Dataset must include a header row and at least 1 data row.")
        }

        val headers = deduplicateHeaders(allRows.first().mapIndexed { idx, h ->
            h.ifBlank { "Column_${idx + 1}" }
        })
        val colCount = headers.size
        val rows = allRows.drop(1).map { row ->
            if (row.size >= colCount) row.take(colCount)
            else row + List(colCount - row.size) { "" }
        }
        return headers to rows
    }

    /**
     * Native lightweight XLSX (OpenXML ZIP) parser using Android's built-in ZipInputStream + XmlPullParser.
     * Supports sharedStrings, inlineStr, numeric, and boolean cells with proper column letter indexing.
     */
    private fun parseXlsx(inputStream: InputStream): Pair<List<String>, List<List<String>>> {
        val sharedStrings = mutableListOf<String>()
        var sheetXmlBytes: ByteArray? = null

        ZipInputStream(inputStream).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val entryName = entry.name.lowercase(Locale.US)
                when {
                    entryName == "xl/sharedstrings.xml" -> {
                        val content = zip.readBytes()
                        sharedStrings.addAll(parseSharedStringsXml(content))
                    }
                    entryName == "xl/worksheets/sheet1.xml" -> {
                        sheetXmlBytes = zip.readBytes()
                    }
                    sheetXmlBytes == null && entryName.startsWith("xl/worksheets/sheet") && entryName.endsWith(".xml") -> {
                        sheetXmlBytes = zip.readBytes()
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val sheetBytes = sheetXmlBytes
            ?: throw IllegalArgumentException("No worksheet found inside this .xlsx workbook.")

        val rawGrid = parseWorksheetXml(sheetBytes, sharedStrings)
        if (rawGrid.size < 2) {
            throw IllegalArgumentException("The Excel worksheet must contain a header row and at least 1 data row.")
        }

        val maxCols = rawGrid.maxOf { it.size }.coerceAtLeast(1)
        val normalizedRows = rawGrid.map { row ->
            if (row.size >= maxCols) row.take(maxCols)
            else row + List(maxCols - row.size) { "" }
        }
        val headers = deduplicateHeaders(normalizedRows.first().mapIndexed { idx, h ->
            h.trim().ifBlank { "Column_${idx + 1}" }
        })
        val rows = normalizedRows.drop(1).filter { r -> r.any { it.isNotBlank() } }
        if (rows.isEmpty()) {
            throw IllegalArgumentException("No customer records found below the header row.")
        }
        return headers to rows
    }

    private fun parseSharedStringsXml(bytes: ByteArray): List<String> {
        val list = mutableListOf<String>()
        val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }.newPullParser()
        parser.setInput(BufferedReader(InputStreamReader(ByteArrayInputStream(bytes), Charsets.UTF_8)))
        var inSi = false
        var inT = false
        val current = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name
                    if (tag == "si") {
                        inSi = true
                        current.setLength(0)
                    } else if (inSi && tag == "t") {
                        inT = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inSi && inT) current.append(parser.text)
                }
                XmlPullParser.END_TAG -> {
                    val tag = parser.name
                    if (tag == "t") inT = false
                    if (tag == "si") {
                        list.add(current.toString().trim())
                        inSi = false
                    }
                }
            }
            event = parser.next()
        }
        return list
    }

    private fun parseWorksheetXml(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }.newPullParser()
        parser.setInput(BufferedReader(InputStreamReader(ByteArrayInputStream(bytes), Charsets.UTF_8)))

        var currentRowMap = sortedMapOf<Int, String>()
        var currentColIdx = -1
        var currentCellType = ""
        var inValue = false
        var inInlineText = false
        val valueBuf = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "row" -> currentRowMap = sortedMapOf()
                        "c" -> {
                            val ref = parser.getAttributeValue(null, "r")
                            currentColIdx = if (ref != null) cellRefToColIndex(ref) else (currentRowMap.lastKeyOrDefault(-1) + 1)
                            currentCellType = parser.getAttributeValue(null, "t").orEmpty()
                            valueBuf.setLength(0)
                        }
                        "v" -> inValue = true
                        "t" -> if (currentCellType == "inlineStr") inInlineText = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inValue || inInlineText) valueBuf.append(parser.text)
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "v" -> inValue = false
                        "t" -> inInlineText = false
                        "c" -> {
                            val raw = valueBuf.toString().trim()
                            val decoded = when (currentCellType) {
                                "s" -> raw.toIntOrNull()?.let { sharedStrings.getOrNull(it) }.orEmpty()
                                "b" -> if (raw == "1") "true" else "false"
                                else -> raw
                            }
                            if (currentColIdx >= 0) currentRowMap[currentColIdx] = decoded
                            currentCellType = ""
                        }
                        "row" -> {
                            if (currentRowMap.isNotEmpty()) {
                                val lastIdx = currentRowMap.lastKey()
                                val rowList = MutableList(lastIdx + 1) { "" }
                                currentRowMap.forEach { (col, v) -> rowList[col] = v }
                                rows.add(rowList)
                            }
                        }
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun <K : Comparable<K>, V> java.util.SortedMap<K, V>.lastKeyOrDefault(default: K): K =
        if (isEmpty()) default else lastKey()

    private fun cellRefToColIndex(cellRef: String): Int {
        var col = 0
        for (ch in cellRef) {
            if (ch.isLetter()) {
                col = col * 26 + (ch.uppercaseChar() - 'A' + 1)
            } else {
                break
            }
        }
        return (col - 1).coerceAtLeast(0)
    }

    private fun deduplicateHeaders(headers: List<String>): List<String> {
        val counts = mutableMapOf<String, Int>()
        return headers.map { header ->
            val trimmed = header.trim()
            val c = counts.getOrDefault(trimmed, 0)
            counts[trimmed] = c + 1
            if (c == 0) trimmed else "${trimmed}_${c + 1}"
        }
    }

    fun buildParsedDataset(
        fileName: String,
        fileFormat: String,
        fileSizeBytes: Long,
        headers: List<String>,
        rawRows: List<List<String>>,
        isSample: Boolean = false
    ): ParsedDataset {
        val profiles = headers.mapIndexed { idx, colName ->
            profileColumn(colName, idx, rawRows.map { it.getOrElse(idx) { "" } })
        }
        val duplicateCount = rawRows.size - rawRows.map { r -> r.joinToString("\u001F") { it.trim().lowercase(Locale.US) } }.toSet().size
        val mapping = autoMapColumns(headers, profiles)
        return ParsedDataset(
            fileName = fileName,
            fileFormat = fileFormat,
            fileSizeBytes = fileSizeBytes,
            headers = headers,
            rawRows = rawRows,
            columnProfiles = profiles,
            duplicateRowCount = duplicateCount,
            columnMapping = mapping,
            isSampleDataset = isSample
        )
    }

    fun profileColumn(name: String, index: Int, values: List<String>): ColumnProfile {
        val nonMissing = mutableListOf<String>()
        var missingCount = 0
        val nullTokens = setOf("", "null", "na", "n/a", "nan", "none", "-", "?")

        values.forEach { v ->
            val trimmed = v.trim()
            if (trimmed.lowercase(Locale.US) in nullTokens) missingCount++
            else nonMissing.add(trimmed)
        }

        val parsedNumbers = nonMissing.mapNotNull { parseCleanDouble(it) }
        val uniqueCount = nonMissing.toSet().size
        val lowerName = name.lowercase(Locale.US)

        val isDateCol = nonMissing.isNotEmpty() && nonMissing.count { looksLikeDate(it) } >= nonMissing.size * 0.7
        val isNumericCol = !isDateCol && nonMissing.isNotEmpty() && parsedNumbers.size >= nonMissing.size * 0.65
        val isIdCol = (lowerName == "id" || lowerName.contains("customerid") || lowerName.contains("customer_id") || lowerName.contains("cust_id") || lowerName.contains("user_id")) &&
            uniqueCount >= (nonMissing.size * 0.85).toInt().coerceAtLeast(1)

        val dataType = when {
            isIdCol -> DataType.IDENTIFIER
            isDateCol -> DataType.DATE
            nonMissing.isNotEmpty() && nonMissing.all { it.lowercase(Locale.US) in setOf("true", "false", "0", "1", "yes", "no") } && uniqueCount <= 2 -> DataType.BOOLEAN
            isNumericCol -> DataType.NUMERIC
            nonMissing.isNotEmpty() -> DataType.CATEGORICAL
            else -> DataType.UNKNOWN
        }

        val invalidNumericCount = if (dataType == DataType.NUMERIC) {
            (nonMissing.size - parsedNumbers.size).coerceAtLeast(0)
        } else 0

        if (dataType == DataType.NUMERIC && parsedNumbers.isNotEmpty()) {
            val sorted = parsedNumbers.sorted()
            val mean = sorted.average()
            val median = percentile(sorted, 50.0)
            val q1 = percentile(sorted, 25.0)
            val q3 = percentile(sorted, 75.0)
            val iqr = q3 - q1
            val lowerFence = q1 - 1.5 * iqr
            val upperFence = q3 + 1.5 * iqr
            val outliers = if (iqr > 0.0) sorted.count { it < lowerFence || it > upperFence } else 0
            val variance = sorted.sumOf { (it - mean).pow(2) } / sorted.size.coerceAtLeast(1)
            val std = sqrt(variance)

            return ColumnProfile(
                name = name,
                index = index,
                dataType = dataType,
                missingCount = missingCount,
                invalidNumericCount = invalidNumericCount,
                uniqueCount = uniqueCount,
                min = sorted.first(),
                max = sorted.last(),
                mean = mean,
                median = median,
                stdDev = std,
                q1 = q1,
                q3 = q3,
                outlierCount = outliers,
                sampleValues = nonMissing.take(MAX_PREVIEW_SAMPLES)
            )
        }

        return ColumnProfile(
            name = name,
            index = index,
            dataType = dataType,
            missingCount = missingCount,
            invalidNumericCount = invalidNumericCount,
            uniqueCount = uniqueCount,
            sampleValues = nonMissing.take(MAX_PREVIEW_SAMPLES)
        )
    }

    fun parseCleanDouble(raw: String): Double? {
        val cleaned = raw.trim()
            .replace("$", "")
            .replace("€", "")
            .replace("£", "")
            .replace("₹", "")
            .replace(",", "")
            .replace("%", "")
            .trim()
        if (cleaned.isEmpty()) return null
        return cleaned.toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    private fun looksLikeDate(value: String): Boolean {
        val patterns = listOf("yyyy-MM-dd", "dd/MM/yyyy", "MM/dd/yyyy", "yyyy/MM/dd", "dd-MM-yyyy")
        return patterns.any { pattern ->
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
                sdf.parse(value.take(10)) != null
            } catch (_: Exception) {
                false
            }
        }
    }

    fun percentile(sortedValues: List<Double>, percent: Double): Double {
        if (sortedValues.isEmpty()) return 0.0
        if (sortedValues.size == 1) return sortedValues.first()
        val rank = (percent / 100.0) * (sortedValues.size - 1)
        val low = rank.toInt()
        val high = (low + 1).coerceAtMost(sortedValues.size - 1)
        val weight = rank - low
        return sortedValues[low] * (1.0 - weight) + sortedValues[high] * weight
    }

    private fun autoMapColumns(headers: List<String>, profiles: List<ColumnProfile>): Map<SemanticField, String> {
        val mapping = mutableMapOf<SemanticField, String>()
        val normalizedHeaders = headers.associateWith {
            it.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")
        }

        SemanticField.entries.forEach { field ->
            val match = normalizedHeaders.entries.firstOrNull { (header, norm) ->
                if (header in mapping.values) return@firstOrNull false
                field.aliases.any { alias ->
                    val normAlias = alias.replace(Regex("[^a-z0-9]"), "")
                    norm == normAlias || (normAlias.length >= 4 && norm.contains(normAlias))
                }
            }
            if (match != null) {
                mapping[field] = match.key
            }
        }

        // Extra safety: if Annual Income wasn't matched, check numeric column containing "income"
        if (SemanticField.ANNUAL_INCOME !in mapping) {
            profiles.firstOrNull { it.dataType == DataType.NUMERIC && it.name.contains("income", true) }
                ?.let { mapping[SemanticField.ANNUAL_INCOME] = it.name }
        }
        return mapping
    }
}
