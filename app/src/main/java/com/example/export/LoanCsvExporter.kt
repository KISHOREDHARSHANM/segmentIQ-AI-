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
import com.example.data.db.AssessmentEntity
import com.example.model.TrainingSummary
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object LoanCsvExporter {

    private fun reportsDir(context: Context): File {
        val dir = File(context.cacheDir, "reports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun generateHistoryCsv(history: List<AssessmentEntity>): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val sb = StringBuilder()
        sb.appendLine("# EDUCATIONAL DEMONSTRATION ONLY - SYNTHETIC MODEL OUTPUTS ARE NOT REAL LENDING DECISIONS")
        sb.appendLine("AssessmentID,Timestamp,ApplicantLabel,AnnualIncome,RequestedLoanAmount,LoanTermMonths,CreditHistory,ExistingMonthlyDebt,EmploymentType,PropertyOwnership,ModelUsed,EngineSource,IllustrativeRiskScore100,RiskProbability,RiskBand,DebtToIncomePct,LoanToIncomeRatio")
        history.forEach { e ->
            val cols = listOf(
                e.id,
                fmt.format(Date(e.timestampMillis)),
                e.applicantLabel,
                String.format(Locale.US, "%.2f", e.annualIncome),
                String.format(Locale.US, "%.2f", e.requestedLoanAmount),
                e.loanTermMonths.toString(),
                if (e.creditHistoryCode >= 0.5) "Established" else "Limited/PastDelinquency",
                String.format(Locale.US, "%.2f", e.existingMonthlyDebt),
                e.employmentType,
                e.propertyOwnership,
                e.modelUsed,
                e.engineSource,
                e.riskScore100.toString(),
                String.format(Locale.US, "%.4f", e.riskProbability),
                e.riskBand,
                String.format(Locale.US, "%.2f", e.debtToIncomeRatio),
                String.format(Locale.US, "%.2f", e.loanToIncomeRatio)
            )
            sb.appendLine(cols.joinToString(",") { escape(it) })
        }
        return sb.toString()
    }

    fun generateModelReportCsv(summary: TrainingSummary): String {
        val sb = StringBuilder()
        sb.appendLine("# EDUCATIONAL DEMONSTRATION - EVALUATED ON 420 SYNTHETIC RECORDS")
        sb.appendLine("Model,Accuracy,Precision,Recall,F1Score,ROC_AUC,TN,FP,FN,TP,TrainSamples,TestSamples")
        listOf(summary.logisticRegression, summary.decisionTree).forEach { m ->
            val cm = m.confusionMatrix
            sb.appendLine(
                listOf(
                    m.modelType.label,
                    String.format(Locale.US, "%.4f", m.accuracy),
                    String.format(Locale.US, "%.4f", m.precision),
                    String.format(Locale.US, "%.4f", m.recall),
                    String.format(Locale.US, "%.4f", m.f1Score),
                    String.format(Locale.US, "%.4f", m.rocAuc),
                    cm.trueNegative.toString(),
                    cm.falsePositive.toString(),
                    cm.falseNegative.toString(),
                    cm.truePositive.toString(),
                    m.trainSamples.toString(),
                    m.testSamples.toString()
                ).joinToString(",") { escape(it) }
            )
        }
        return sb.toString()
    }

    fun generatePdfBytes(
        summary: TrainingSummary,
        history: List<AssessmentEntity>,
        currency: String
    ): ByteArray {
        val pdf = PdfDocument()
        val w = 595
        val h = 842
        val margin = 36f
        val contentW = w - margin * 2
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(w, h, 1).create())
        val c = page.canvas

        val navy = Paint().apply { color = AndroidColor.parseColor("#0F2742"); isAntiAlias = true }
        val teal = Paint().apply { color = AndroidColor.parseColor("#149A8E"); isAntiAlias = true }
        val cardBg = Paint().apply { color = AndroidColor.parseColor("#F5F7FA"); isAntiAlias = true }
        val border = Paint().apply { color = AndroidColor.parseColor("#E2E8F0"); style = Paint.Style.STROKE; strokeWidth = 1f }
        val whiteTitle = Paint().apply { color = AndroidColor.WHITE; textSize = 18f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); isAntiAlias = true }
        val whiteSub = Paint().apply { color = AndroidColor.parseColor("#CBD5E1"); textSize = 10f; isAntiAlias = true }
        val h2 = Paint().apply { color = AndroidColor.parseColor("#0F2742"); textSize = 13f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); isAntiAlias = true }
        val body = Paint().apply { color = AndroidColor.parseColor("#1C2430"); textSize = 9.5f; isAntiAlias = true }
        val muted = Paint().apply { color = AndroidColor.parseColor("#647080"); textSize = 8.5f; isAntiAlias = true }
        val warn = Paint().apply { color = AndroidColor.parseColor("#9A3412"); textSize = 8.5f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); isAntiAlias = true }

        var y = margin
        c.drawRoundRect(RectF(margin, y, w - margin, y + 68f), 8f, 8f, navy)
        c.drawText("LOANWISE AI — Educational Risk Analysis Report", margin + 16f, y + 28f, whiteTitle)
        c.drawText("Synthetic Dataset: ${summary.totalRecords} records  •  Engine: ${summary.engineSource}", margin + 16f, y + 48f, whiteSub)
        y += 84f

        c.drawRoundRect(RectF(margin, y, w - margin, y + 30f), 6f, 6f, Paint().apply { color = AndroidColor.parseColor("#FEF3C7") })
        c.drawText("DISCLAIMER: Educational demonstration only. Outputs are NOT actual loan approvals or rejections.", margin + 10f, y + 19f, warn)
        y += 48f

        c.drawText("1. Machine Learning Model Comparison (Test Set: ${summary.testRecords} records)", margin, y, h2)
        y += 16f
        listOf(summary.logisticRegression, summary.decisionTree).forEach { m ->
            c.drawRoundRect(RectF(margin, y, w - margin, y + 44f), 6f, 6f, cardBg)
            c.drawRoundRect(RectF(margin, y, w - margin, y + 44f), 6f, 6f, border)
            c.drawText(m.modelType.label, margin + 12f, y + 17f, Paint(body).apply { typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) })
            c.drawText(
                "Accuracy: ${"%.1f%%".format(m.accuracy * 100)}   |   Precision: ${"%.1f%%".format(m.precision * 100)}   |   Recall: ${"%.1f%%".format(m.recall * 100)}   |   ROC-AUC: ${"%.3f".format(m.rocAuc)}",
                margin + 12f, y + 33f, body
            )
            y += 54f
        }

        y += 8f
        c.drawText("2. Recent Saved Assessments (${history.size} total)", margin, y, h2)
        y += 16f
        if (history.isEmpty()) {
            c.drawText("No saved applicant assessments recorded yet.", margin, y, muted)
        } else {
            val fmt = SimpleDateFormat("dd MMM, HH:mm", Locale.US)
            history.take(18).forEach { e ->
                c.drawText(
                    "${e.applicantLabel.take(22)}  |  $currency${"%,.0f".format(e.requestedLoanAmount)}  |  ${e.modelUsed.take(12)}  |  Score: ${e.riskScore100}/100 (${e.riskBand})  |  ${fmt.format(Date(e.timestampMillis))}",
                    margin, y, body
                )
                y += 15f
            }
        }

        c.drawLine(margin, h - 38f, w - margin, h - 38f, teal)
        c.drawText("LoanWise AI  •  Synthetic Demonstration Output  •  Not For Real Lending Decisions", margin, h - 22f, muted)
        pdf.finishPage(page)
        val out = ByteArrayOutputStream()
        pdf.writeTo(out)
        pdf.close()
        return out.toByteArray()
    }

    fun writeTempFile(context: Context, fileName: String, bytes: ByteArray): File {
        val file = File(reportsDir(context), fileName)
        FileOutputStream(file).use { it.write(bytes) }
        return file
    }

    fun writeToUri(context: Context, uri: Uri, bytes: ByteArray): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { it.write(bytes); it.flush() }
            ?: throw IllegalStateException("Could not open destination file.")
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

    fun printPdf(context: Context, bytes: ByteArray) {
        val manager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        manager.print(
            "LoanWise_AI_Report",
            object : PrintDocumentAdapter() {
                override fun onLayout(
                    oldAttrs: PrintAttributes?, newAttrs: PrintAttributes?,
                    cancel: CancellationSignal?, cb: LayoutResultCallback?, extras: Bundle?
                ) {
                    if (cancel?.isCanceled == true) { cb?.onLayoutCancelled(); return }
                    cb?.onLayoutFinished(
                        PrintDocumentInfo.Builder("LoanWise_AI_Report.pdf")
                            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).build(),
                        true
                    )
                }

                override fun onWrite(
                    pages: Array<out PageRange>?, dest: ParcelFileDescriptor?,
                    cancel: CancellationSignal?, cb: WriteResultCallback?
                ) {
                    if (dest == null) { cb?.onWriteFailed("Missing descriptor"); return }
                    try {
                        FileOutputStream(dest.fileDescriptor).use { it.write(bytes) }
                        cb?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    } catch (e: Exception) { cb?.onWriteFailed(e.message) }
                }
            },
            null
        )
    }

    private fun escape(s: String): String =
        if (s.contains(',') || s.contains('"') || s.contains('\n')) "\"${s.replace("\"", "\"\"")}\"" else s
}
