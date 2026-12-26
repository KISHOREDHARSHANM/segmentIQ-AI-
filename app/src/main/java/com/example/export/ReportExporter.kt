package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.model.CleanedDataset
import com.example.model.SegmentationResult
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ReportExporter {

    private fun reportsDir(context: Context): File {
        val dir = File(context.cacheDir, "reports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun generateAssignmentsCsv(result: SegmentationResult): String {
        val sb = StringBuilder()
        val featureCols = result.usedFeatures
        val header = buildList {
            add("CustomerID")
            add("ClusterID")
            add("SegmentName")
            addAll(featureCols)
            add("DistanceToCentroid")
            add("SilhouetteValue")
        }
        sb.appendLine(header.joinToString(",") { escapeCsv(it) })
        result.points.forEach { pt ->
            val row = buildList {
                add(pt.customerId)
                add(pt.clusterId.toString())
                add(pt.segmentName)
                featureCols.forEach { f ->
                    val v = pt.featureValues[f]
                    add(if (v != null) String.format(Locale.US, "%.2f", v) else "")
                }
                add(String.format(Locale.US, "%.4f", pt.distanceToCentroid))
                add(String.format(Locale.US, "%.4f", pt.silhouetteValue))
            }
            sb.appendLine(row.joinToString(",") { escapeCsv(it) })
        }
        return sb.toString()
    }

    fun generateSegmentSummaryCsv(result: SegmentationResult): String {
        val sb = StringBuilder()
        sb.appendLine("ClusterID,SegmentName,CustomerCount,Percentage,AvgIncome,AvgSpendingScore,AvgPurchaseFrequency,AvgTotalPurchase,RuleExplanation")
        result.segments.forEach { seg ->
            val row = listOf(
                seg.clusterId.toString(),
                seg.name,
                seg.customerCount.toString(),
                String.format(Locale.US, "%.2f%%", seg.percentage),
                seg.avgIncome?.let { String.format(Locale.US, "%.2f", it) } ?: "",
                seg.avgSpendingScore?.let { String.format(Locale.US, "%.2f", it) } ?: "",
                seg.avgPurchaseFrequency?.let { String.format(Locale.US, "%.2f", it) } ?: "",
                seg.avgTotalPurchase?.let { String.format(Locale.US, "%.2f", it) } ?: "",
                seg.ruleExplanation
            )
            sb.appendLine(row.joinToString(",") { escapeCsv(it) })
        }
        return sb.toString()
    }

    fun writeCsvToFile(context: Context, fileName: String, content: String): File {
        val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val file = File(reportsDir(context), safeName)
        file.writeText(content, Charsets.UTF_8)
        return file
    }

    fun writeToUri(context: Context, uri: Uri, bytes: ByteArray): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(bytes)
            out.flush()
        } ?: throw IllegalStateException("Unable to write to the selected destination.")
    }

    fun generatePdfBytes(
        result: SegmentationResult,
        cleaned: CleanedDataset?,
        currencySymbol: String
    ): ByteArray {
        val pdf = buildPdfDocument(result, cleaned, currencySymbol)
        val bos = java.io.ByteArrayOutputStream()
        pdf.writeTo(bos)
        pdf.close()
        return bos.toByteArray()
    }

    fun writePdfToFile(
        context: Context,
        result: SegmentationResult,
        cleaned: CleanedDataset?,
        currencySymbol: String
    ): File {
        val bytes = generatePdfBytes(result, cleaned, currencySymbol)
        val file = File(reportsDir(context), "segmentiq_report_${result.k}_clusters.pdf")
        FileOutputStream(file).use { it.write(bytes) }
        return file
    }

    fun shareFile(context: Context, file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    fun printReport(
        context: Context,
        result: SegmentationResult,
        cleaned: CleanedDataset?,
        currencySymbol: String
    ) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val pdfBytes = generatePdfBytes(result, cleaned, currencySymbol)
        val jobName = "SegmentIQ_Report_${result.analysisName.take(24)}"
        printManager.print(
            jobName,
            object : PrintDocumentAdapter() {
                override fun onLayout(
                    oldAttributes: PrintAttributes?,
                    newAttributes: PrintAttributes?,
                    cancellationSignal: CancellationSignal?,
                    callback: LayoutResultCallback?,
                    extras: Bundle?
                ) {
                    if (cancellationSignal?.isCanceled == true) {
                        callback?.onLayoutCancelled()
                        return
                    }
                    val info = PrintDocumentInfo.Builder("$jobName.pdf")
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .build()
                    callback?.onLayoutFinished(info, true)
                }

                override fun onWrite(
                    pages: Array<out PageRange>?,
                    destination: ParcelFileDescriptor?,
                    cancellationSignal: CancellationSignal?,
                    callback: WriteResultCallback?
                ) {
                    if (destination == null) {
                        callback?.onWriteFailed("No destination file descriptor.")
                        return
                    }
                    try {
                        FileOutputStream(destination.fileDescriptor).use { out ->
                            out.write(pdfBytes)
                        }
                        callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    } catch (e: Exception) {
                        callback?.onWriteFailed(e.message)
                    }
                }
            },
            null
        )
    }

    private fun buildPdfDocument(
        result: SegmentationResult,
        cleaned: CleanedDataset?,
        currencySymbol: String
    ): PdfDocument {
        val pdf = PdfDocument()
        val pageWidth = 595 // A4 pt
        val pageHeight = 842
        val margin = 36f
        val contentWidth = pageWidth - margin * 2

        val navyPaint = Paint().apply { color = AndroidColor.parseColor("#193B55"); isAntiAlias = true }
        val tealPaint = Paint().apply { color = AndroidColor.parseColor("#168C87"); isAntiAlias = true }
        val borderPaint = Paint().apply {
            color = AndroidColor.parseColor("#E5EAF0")
            style = Paint.Style.STROKE
            strokeWidth = 1f
            isAntiAlias = true
        }
        val cardBgPaint = Paint().apply { color = AndroidColor.parseColor("#F7F9FC"); isAntiAlias = true }
        val titlePaint = Paint().apply {
            color = AndroidColor.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        }
        val subtitlePaint = Paint().apply {
            color = AndroidColor.parseColor("#D5E3EE")
            textSize = 10.5f
            isAntiAlias = true
        }
        val h2Paint = Paint().apply {
            color = AndroidColor.parseColor("#193B55")
            textSize = 13.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = AndroidColor.parseColor("#202B38")
            textSize = 9.5f
            isAntiAlias = true
        }
        val boldBodyPaint = Paint(bodyPaint).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val mutedPaint = Paint().apply {
            color = AndroidColor.parseColor("#778391")
            textSize = 8.5f
            isAntiAlias = true
        }

        val dateFormat = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US)

        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = margin

        fun finishAndStartNextPage() {
            canvas.drawText("SegmentIQ AI  •  Page $pageNum", margin, pageHeight - 20f, mutedPaint)
            pdf.finishPage(page)
            pageNum++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            canvas = page.canvas
            y = margin
        }

        fun ensureSpace(heightNeeded: Float) {
            if (y + heightNeeded > pageHeight - 48f) {
                finishAndStartNextPage()
            }
        }

        fun drawWrappedText(text: String, x: Float, maxWidth: Float, paint: Paint, lineHeight: Float = 13f) {
            val words = text.split(" ")
            val line = StringBuilder()
            for (word in words) {
                val candidate = if (line.isEmpty()) word else "$line $word"
                if (paint.measureText(candidate) > maxWidth && line.isNotEmpty()) {
                    ensureSpace(lineHeight)
                    canvas.drawText(line.toString(), x, y, paint)
                    y += lineHeight
                    line.setLength(0)
                    line.append(word)
                } else {
                    line.setLength(0)
                    line.append(candidate)
                }
            }
            if (line.isNotEmpty()) {
                ensureSpace(lineHeight)
                canvas.drawText(line.toString(), x, y, paint)
                y += lineHeight
            }
        }

        // Header banner
        canvas.drawRoundRect(RectF(margin, y, pageWidth - margin, y + 76f), 10f, 10f, navyPaint)
        canvas.drawText("SEGMENTIQ AI  —  Executive Segmentation Report", margin + 18f, y + 30f, titlePaint)
        canvas.drawText(
            "Dataset: ${result.datasetName}   •   Generated: ${dateFormat.format(Date(result.timestampMillis))}",
            margin + 18f, y + 50f, subtitlePaint
        )
        canvas.drawText(
            "Engine: ${result.engineSource}   •   Analysis: ${result.analysisName}",
            margin + 18f, y + 64f, subtitlePaint
        )
        y += 96f

        // KPI Summary Strip
        val kpis = listOf(
            "Customers" to "${result.totalCustomers}",
            "Clusters (K)" to "${result.k} (Rec: ${result.recommendedK})",
            "Silhouette" to String.format(Locale.US, "%.3f", result.silhouetteScore),
            "Inertia" to String.format(Locale.US, "%.1f", result.inertia)
        )
        val gap = 8f
        val boxW = (contentWidth - gap * 3) / 4f
        kpis.forEachIndexed { idx, (label, value) ->
            val left = margin + idx * (boxW + gap)
            val rect = RectF(left, y, left + boxW, y + 50f)
            canvas.drawRoundRect(rect, 8f, 8f, cardBgPaint)
            canvas.drawRoundRect(rect, 8f, 8f, borderPaint)
            canvas.drawText(label, left + 10f, y + 18f, mutedPaint)
            canvas.drawText(value, left + 10f, y + 37f, boldBodyPaint.apply { textSize = 11.5f })
        }
        boldBodyPaint.textSize = 9.5f
        y += 68f

        // Methodology & Preprocessing Summary
        canvas.drawText("1. Clustering Methodology & Preprocessing", margin, y, h2Paint)
        y += 16f
        drawWrappedText(
            "Algorithm: K-Means++ clustering with 8 deterministic restarts and up to 300 iterations. " +
                "Features used: ${result.usedFeatures.joinToString(", ")}. " +
                "StandardScaler Z-score normalization: ${if (result.normalized) "Enabled" else "Disabled"}. " +
                "Converged in ${result.iterationsRun} iterations with High-Value & Loyal share at ${String.format(Locale.US, "%.1f%%", result.highValuePercentage)}.",
            margin, contentWidth, bodyPaint
        )
        if (cleaned != null) {
            y += 4f
            drawWrappedText(
                "Cleaning Summary: Original rows ${cleaned.originalRowCount} -> Final rows ${cleaned.rowCount}. " +
                    "Duplicates removed: ${cleaned.duplicatesRemoved}, Missing cells handled: ${cleaned.missingCellsHandled}, " +
                    "Invalid entries normalized: ${cleaned.invalidCellsFixed}, Outliers handled: ${cleaned.outliersHandled}.",
                margin, contentWidth, mutedPaint
            )
        }
        y += 14f

        // Segment Distribution Bar Visualization
        ensureSpace(120f)
        canvas.drawText("2. Customer Distribution by Segment", margin, y, h2Paint)
        y += 16f
        result.segments.forEach { seg ->
            ensureSpace(22f)
            val colorPaint = Paint().apply { color = seg.colorHex.toInt(); isAntiAlias = true }
            canvas.drawText(seg.name.take(28), margin, y + 10f, boldBodyPaint)
            val barStart = margin + 150f
            val maxBarW = contentWidth - 235f
            val barW = ((seg.percentage / 100.0) * maxBarW).toFloat().coerceAtLeast(6f)
            canvas.drawRoundRect(RectF(barStart, y + 1f, barStart + maxBarW, y + 12f), 4f, 4f, cardBgPaint)
            canvas.drawRoundRect(RectF(barStart, y + 1f, barStart + barW, y + 12f), 4f, 4f, colorPaint)
            canvas.drawText(
                "${seg.customerCount} (${String.format(Locale.US, "%.1f%%", seg.percentage)})",
                barStart + maxBarW + 8f, y + 10f, mutedPaint
            )
            y += 18f
        }
        y += 14f

        // Detailed Segment Profiles
        ensureSpace(80f)
        canvas.drawText("3. Segment Profiles & Explainable Rules", margin, y, h2Paint)
        y += 16f
        result.segments.forEach { seg ->
            ensureSpace(95f)
            val topY = y
            val dotPaint = Paint().apply { color = seg.colorHex.toInt(); isAntiAlias = true }
            canvas.drawCircle(margin + 6f, y - 3f, 5f, dotPaint)
            canvas.drawText("${seg.name}  —  ${seg.customerCount} customers (${String.format(Locale.US, "%.1f%%", seg.percentage)})", margin + 18f, y, boldBodyPaint)
            y += 14f
            val metricsLine = buildList {
                seg.avgIncome?.let { add("Avg Income: $currencySymbol${String.format(Locale.US, "%.1f", it)}") }
                seg.avgSpendingScore?.let { add("Spend Score: ${String.format(Locale.US, "%.1f", it)}") }
                seg.avgPurchaseFrequency?.let { add("Freq: ${String.format(Locale.US, "%.1f", it)}") }
                seg.avgTotalPurchase?.let { add("Total Spend: $currencySymbol${String.format(Locale.US, "%.0f", it)}") }
            }.joinToString("   |   ").ifBlank {
                seg.featureAverages.entries.take(3).joinToString("   |   ") {
                    "${it.key}: ${String.format(Locale.US, "%.2f", it.value)}"
                }
            }
            drawWrappedText(metricsLine, margin + 18f, contentWidth - 20f, tealPaint.let {
                Paint(bodyPaint).apply { color = AndroidColor.parseColor("#168C87") }
            })
            drawWrappedText("Rule: ${seg.ruleExplanation}", margin + 18f, contentWidth - 20f, mutedPaint)
            y += 4f
            canvas.drawLine(margin, y, pageWidth - margin, y, borderPaint)
            y += 12f
            if (y - topY < 20f) y += 12f
        }

        // Marketing Recommendations
        ensureSpace(70f)
        canvas.drawText("4. Segment-Specific Marketing Recommendations", margin, y, h2Paint)
        y += 14f
        drawWrappedText(
            "Note: Recommendations are derived from observed cluster characteristics to guide testable campaigns; they do not guarantee sales lift.",
            margin, contentWidth, mutedPaint
        )
        y += 6f
        result.segments.forEach { seg ->
            seg.marketingActions.forEach { action ->
                ensureSpace(64f)
                canvas.drawText("${seg.name}: ${action.title} [${action.channel}]", margin + 8f, y, boldBodyPaint)
                y += 13f
                drawWrappedText("Why: ${action.rationale}", margin + 16f, contentWidth - 18f, mutedPaint, 11.5f)
                action.actionItems.forEach { item ->
                    drawWrappedText("• $item", margin + 20f, contentWidth - 22f, bodyPaint, 12f)
                }
                y += 6f
            }
        }

        canvas.drawText("SegmentIQ AI  •  Page $pageNum", margin, pageHeight - 20f, mutedPaint)
        pdf.finishPage(page)
        return pdf
    }

    private fun escapeCsv(value: String): String {
        return if (value.contains(',') || value.contains('"') || value.contains('\n')) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }
}
