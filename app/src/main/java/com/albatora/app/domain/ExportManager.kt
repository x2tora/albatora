package com.albatora.app.domain

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.albatora.app.model.Job
import com.albatora.app.model.TaxMode
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToLong

object ExportManager {

    private const val BRAND_ACCENT_HEX = "#6038FF"
    private const val BRAND_SUBTITLE_HEX = "#EDE9FE"
    private const val MAX_PNG_HEIGHT = 4096
    private const val MAX_PDF_PAGES = 50
    private const val MAX_QR_SIZE_PX = 1024
    private const val EXPORT_RETENTION_MS = 24L * 60L * 60L * 1000L
    private const val MAX_CACHED_EXPORT_FILES = 10
    private val CSV_FORMULA_PREFIXES = charArrayOf('=', '+', '-', '@', '\t', '\r')

    fun cleanupOldExports(
        context: Context,
        nowMillis: Long = System.currentTimeMillis(),
        maxAgeMillis: Long = EXPORT_RETENTION_MS,
        keepLatest: Int = MAX_CACHED_EXPORT_FILES
    ) {
        runCatching {
            val exportDir = File(context.cacheDir, "exports")
            if (!exportDir.exists()) return@runCatching
            val files = exportDir.listFiles()?.filter { it.isFile }?.sortedByDescending { it.lastModified() }
                ?: return@runCatching
            val cutoff = nowMillis - maxAgeMillis
            files.forEachIndexed { index, file ->
                if (file.lastModified() < cutoff || index >= keepLatest.coerceAtLeast(1)) {
                    file.delete()
                }
            }
        }
    }

    fun buildCsvContent(
        items: List<ResolvedRecordItem>,
        includeBom: Boolean = true,
        weeklyHolidaySummary: List<WeeklyHolidaySummary> = emptyList(),
        jobs: List<Job> = emptyList()
    ): String {
        val jobsById = jobs.associateBy { it.id }
        val sb = StringBuilder()
        if (includeBom) sb.append('\uFEFF')
        sb.appendLine("날짜,근무지,구분,시작,종료,인정시간(분),기본급,수당합계,지원금,비과세지급,세금,수수료,경비,추가공제,실수령액,입금상태,태그,메모")
        for (item in items) {
            val rec = item.record
            val br = item.breakdown
            val row = listOf(
                rec.date,
                rec.title,
                rec.status.label,
                PayrollCalculator.formatMinutes(rec.startMinute),
                PayrollCalculator.formatMinutes(rec.endMinute),
                br.paidWorkMinutes.toString(),
                br.basePay.toString(),
                br.allowancePay.toString(),
                br.siteBonus.toString(),
                br.nonTaxableAllowance.toString(),
                br.taxAmount.toString(),
                br.agencyFee.toString(),
                (br.transportExpense + br.mealExpense).toString(),
                br.extraDeduction.toString(),
                br.netPay.toString(),
                if (item.isVirtualSchedule) "예정" else rec.paymentStatus.label,
                rec.tags.joinToString(" ") { "#$it" },
                rec.memo
            ).joinToString(",") { escapeCsvCell(it) }
            sb.appendLine(row)
        }
        val payableWeeklies = weeklyHolidaySummary.filter { it.weeklyHolidayPay > 0L }
        for (wh in payableWeeklies) {
            val job = wh.jobId?.let { jobsById[it] }
            val whTax = if (job != null && job.taxMode != TaxMode.NONE) {
                if (job.taxMode == TaxMode.DAILY_WORKER) {
                    val rate = if (job.dailyWorkerIncludeLocalTax) 0.0297 else 0.027
                    (wh.weeklyHolidayPay * rate).roundToLong()
                } else {
                    PayrollCalculator.computeTaxAmount(
                        taxableGross = wh.weeklyHolidayPay,
                        taxMode = job.taxMode,
                        customTaxRatePercent = job.customTaxRatePercent,
                        dailyWorkerIncludeLocalTax = job.dailyWorkerIncludeLocalTax,
                        insuranceComponents = job.insuranceComponents
                    )
                }
            } else {
                0L
            }
            val whNet = wh.weeklyHolidayPay - whTax
            val row = listOf(
                PayrollCalculator.formatDate(wh.weekEndDate),
                "주휴수당 (${wh.weekStartDate}~${wh.weekEndDate})",
                "주휴수당",
                "",
                "",
                wh.paidRegularMinutes.toString(),
                "0",
                wh.weeklyHolidayPay.toString(),
                "0",
                "0",
                whTax.toString(),
                "0",
                "0",
                "0",
                whNet.toString(),
                "정산포함",
                "",
                ""
            ).joinToString(",") { escapeCsvCell(it) }
            sb.appendLine(row)
        }
        return sb.toString()
    }

    fun escapeCsvCell(raw: String): String {
        val safe = if (raw.isNotEmpty() && raw[0] in CSV_FORMULA_PREFIXES) "'$raw" else raw
        val needsQuote = safe.contains(',') || safe.contains('"') || safe.contains('\n') || safe.contains('\r')
        if (!needsQuote) return safe
        return "\"${safe.replace("\"", "\"\"")}\""
    }

    fun buildWorkSharePayload(item: ResolvedRecordItem): String {
        val rec = item.record
        val br = item.breakdown
        return buildString {
            appendLine("[알바토라 근무 명세]")
            appendLine("근무지: ${rec.title}")
            appendLine("일시: ${rec.date} ${PayrollCalculator.formatMinutes(rec.startMinute)}-${PayrollCalculator.formatMinutes(rec.endMinute)}")
            appendLine("인정시간: ${PayrollCalculator.formatDurationKorean(br.paidWorkMinutes)}")
            appendLine("실수령액: ${PayrollCalculator.formatWon(br.netPay)}")
            appendLine("상태: ${if (item.isVirtualSchedule) "예정" else rec.paymentStatus.label}")
            if (rec.tags.isNotEmpty()) appendLine("태그: ${rec.tags.joinToString(" ") { "#$it" }}")
            if (rec.memo.isNotBlank()) append("메모: ${rec.memo}")
        }.trim()
    }

    fun generateQrBitMatrixGrid(payload: String, sizePx: Int = 512): Pair<Int, IntArray> {
        val safeSize = sizePx.coerceIn(128, MAX_QR_SIZE_PX)
        val writer = QRCodeWriter()
        val hints = mapOf(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.MARGIN to 1
        )
        val matrix = writer.encode(payload, BarcodeFormat.QR_CODE, safeSize, safeSize, hints)
        val w = matrix.width
        val h = matrix.height
        val pixels = IntArray(w * h)
        for (y in 0 until h) {
            val offset = y * w
            for (x in 0 until w) {
                pixels[offset + x] = if (matrix.get(x, y)) Color.parseColor("#111827") else Color.WHITE
            }
        }
        return w to pixels
    }

    fun generateQrBitmap(payload: String, sizePx: Int = 640): Bitmap {
        val (size, pixels) = generateQrBitMatrixGrid(payload, sizePx)
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    }

    fun renderQrPngUri(
        context: Context,
        title: String,
        payload: String
    ): Result<Uri> = runCatching {
        val qrSize = 680
        val qrBmp = generateQrBitmap(payload, qrSize)
        val width = 880
        val height = 1040
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.parseColor("#F2F4F6"))

        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawRoundRect(RectF(48f, 48f, (width - 48).toFloat(), (height - 48).toFloat()), 40f, 40f, cardPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            textSize = 40f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B7280")
            textSize = 26f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(title, width / 2f, 134f, titlePaint)
        canvas.drawText("알바토라 근무 명세 QR 카드", width / 2f, 178f, subPaint)
        canvas.drawBitmap(qrBmp, (width - qrSize) / 2f, 224f, null)
        canvas.drawText("AlbaTora", width / 2f, 956f, subPaint)
        qrBmp.recycle()

        cleanupOldExports(context)
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, "qr_${System.currentTimeMillis()}.png")
        try {
            FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
        } finally {
            bmp.recycle()
        }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun renderWorkDetailCardPngUri(
        context: Context,
        item: ResolvedRecordItem
    ): Result<Uri> = runCatching {
        val rec = item.record
        val br = item.breakdown
        val rows = buildList {
            add("인정 근무시간" to PayrollCalculator.formatDurationKorean(br.paidWorkMinutes))
            if (rec.overtimeMinutes > 0) add("연장 근무" to "+${PayrollCalculator.formatDurationKorean(rec.overtimeMinutes)}")
            if (rec.lateMinutes > 0) add("지각 차감" to "-${PayrollCalculator.formatDurationKorean(rec.lateMinutes)}")
            add("기본 급여" to PayrollCalculator.formatWon(br.basePay))
            if (br.allowancePay > 0L) add("가산 수당" to "+${PayrollCalculator.formatWon(br.allowancePay)}")
            if (br.siteBonus > 0L) add("지원금/보너스" to "+${PayrollCalculator.formatWon(br.siteBonus)}")
            if (br.nonTaxableAllowance > 0L) add("비과세 식대/교통비" to "+${PayrollCalculator.formatWon(br.nonTaxableAllowance)}")
            if (br.taxAmount > 0L) add("세금 공제" to "-${PayrollCalculator.formatWon(br.taxAmount)}")
            if (br.agencyFee > 0L) add("소개 수수료" to "-${PayrollCalculator.formatWon(br.agencyFee)}")
            if (br.transportExpense + br.mealExpense > 0L) {
                add("교통/식비" to "-${PayrollCalculator.formatWon(br.transportExpense + br.mealExpense)}")
            }
            if (br.extraDeduction > 0L) add("추가 공제" to "-${PayrollCalculator.formatWon(br.extraDeduction)}")
            add("입금 상태" to if (item.isVirtualSchedule) "예정" else rec.paymentStatus.label)
        }
        val width = 960
        // Dynamic height so 9+ itemized rows never clip or overlap the footer.
        val height = (536 + rows.size * 58 + 130).coerceIn(1080, MAX_PNG_HEIGHT)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.parseColor("#F2F4F6"))

        // Boarding pass outer card
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E5E7EB")
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        val cardRect = RectF(56f, 56f, (width - 56).toFloat(), (height - 56).toFloat())
        canvas.drawRoundRect(cardRect, 44f, 44f, cardPaint)
        canvas.drawRoundRect(cardRect, 44f, 44f, borderPaint)

        // Top brand bar
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(BRAND_ACCENT_HEX) }
        canvas.drawRoundRect(RectF(56f, 56f, (width - 56).toFloat(), 236f), 44f, 44f, brandPaint)
        canvas.drawRect(56f, 180f, (width - 56).toFloat(), 236f, brandPaint)

        val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 44f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val whiteSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(BRAND_SUBTITLE_HEX)
            textSize = 28f
        }
        canvas.drawText(rec.title, 108f, 140f, whiteBold)
        canvas.drawText(
            "${rec.date} · ${PayrollCalculator.formatMinutes(rec.startMinute)}-${PayrollCalculator.formatMinutes(rec.endMinute)}",
            108f,
            192f,
            whiteSub
        )

        // Net pay section
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B7280")
            textSize = 26f
        }
        val amountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            textSize = 64f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("실수령액", 108f, 326f, labelPaint)
        canvas.drawText(PayrollCalculator.formatWon(br.netPay), 108f, 404f, amountPaint)

        // Perforated ticket line
        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 3f
            pathEffect = DashPathEffect(floatArrayOf(14f, 12f), 0f)
        }
        canvas.drawLine(96f, 466f, (width - 96).toFloat(), 466f, dashPaint)

        // Itemized lines
        val rowLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4B5563")
            textSize = 30f
        }
        val rowValue = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        var y = 536f
        rows.forEach { (l, v) ->
            canvas.drawText(l, 108f, y, rowLabel)
            canvas.drawText(v, (width - 108).toFloat(), y, rowValue)
            y += 58f
        }

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9CA3AF")
            textSize = 24f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("AlbaTora", width / 2f, (height - 96).toFloat(), footerPaint)

        cleanupOldExports(context)
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, "work_card_${System.currentTimeMillis()}.png")
        try {
            FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 95, it) }
        } finally {
            bitmap.recycle()
        }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun renderPayslipPngUri(
        context: Context,
        title: String,
        summary: SettlementSummary
    ): Result<Uri> = runCatching {
        val allLines = PayrollCalculator.buildPayslipText(title, summary).lines()
        val width = 1080
        val lineHeight = 52
        val headerHeight = 190
        val footerHeight = 96
        val maxBodyLines = ((MAX_PNG_HEIGHT - headerHeight - footerHeight) / lineHeight).coerceAtLeast(1)
        val lines = if (allLines.size > maxBodyLines) {
            allLines.take(maxBodyLines - 1) + "... 외 ${allLines.size - (maxBodyLines - 1)}줄 생략 (PDF/CSV에서 전체 확인)"
        } else {
            allLines
        }
        val height = (headerHeight + (lines.size * lineHeight) + footerHeight)
            .coerceIn(680, MAX_PNG_HEIGHT)

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.parseColor("#F2F4F6"))
            val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            canvas.drawRoundRect(RectF(40f, 40f, (width - 40).toFloat(), (height - 40).toFloat()), 36f, 36f, cardPaint)

            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#111827")
                textSize = 42f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#6B7280")
                textSize = 26f
            }
            val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor(BRAND_ACCENT_HEX)
                strokeWidth = 5f
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1F2937")
                textSize = 28f
                typeface = Typeface.MONOSPACE
            }

            canvas.drawText("알바토라 급여 명세서", 84f, 110f, headerPaint)
            canvas.drawText("${summary.periodStart} ~ ${summary.periodEnd}", 84f, 152f, subPaint)
            canvas.drawLine(84f, 174f, (width - 84).toFloat(), 174f, accentPaint)

            var y = headerHeight + 48f
            for (line in lines) {
                canvas.drawText(line, 84f, y, bodyPaint)
                y += lineHeight
            }

            cleanupOldExports(context)
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(exportDir, "payslip_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        } finally {
            bitmap.recycle()
        }
    }

    private fun wrapTextLine(text: String, paint: Paint, maxWidth: Float): List<String> {
        if (text.isEmpty() || paint.measureText(text) <= maxWidth) return listOf(text)
        val result = mutableListOf<String>()
        var start = 0
        while (start < text.length) {
            val count = paint.breakText(text, start, text.length, true, maxWidth, null).coerceAtLeast(1)
            result += text.substring(start, start + count)
            start += count
        }
        return result
    }

    fun renderPayslipPdfUri(
        context: Context,
        title: String,
        summary: SettlementSummary
    ): Result<Uri> = renderLinesPdfUri(
        context = context,
        headerTitle = "알바토라 급여 명세서 - $title",
        rawLines = PayrollCalculator.buildPayslipText(title, summary).lines(),
        filePrefix = "payslip_"
    )

    private fun renderLinesPdfUri(
        context: Context,
        headerTitle: String,
        rawLines: List<String>,
        filePrefix: String
    ): Result<Uri> = runCatching {
        val pageWidth = 595
        val pageHeight = 842
        val maxContentWidth = (pageWidth - 80).toFloat()
        val pdf = PdfDocument()
        try {
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor(BRAND_ACCENT_HEX)
                textSize = 16f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val accentLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor(BRAND_ACCENT_HEX)
                strokeWidth = 2f
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.DKGRAY
                textSize = 10.5f
                typeface = Typeface.MONOSPACE
            }

            val lines = rawLines.flatMap { wrapTextLine(it, bodyPaint, maxContentWidth) }

            var pageNumber = 1
            var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            var page = pdf.startPage(pageInfo)
            var canvas = page.canvas
            val headerLines = wrapTextLine(headerTitle, titlePaint, maxContentWidth)
            var hy = 50f
            headerLines.forEach { hl ->
                canvas.drawText(hl, 40f, hy, titlePaint)
                hy += 20f
            }
            canvas.drawLine(40f, hy - 8f, (pageWidth - 40).toFloat(), hy - 8f, accentLinePaint)
            var y = hy + 14f

            for (i in lines.indices) {
                if (y > pageHeight - 48f) {
                    if (pageNumber >= MAX_PDF_PAGES) {
                        canvas.drawText("... 외 ${lines.size - i}줄 생략 (CSV로 전체 확인)", 40f, y, bodyPaint)
                        break
                    }
                    pdf.finishPage(page)
                    pageNumber++
                    pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                    page = pdf.startPage(pageInfo)
                    canvas = page.canvas
                    y = 48f
                }
                canvas.drawText(lines[i], 40f, y, bodyPaint)
                y += 17f
            }
            pdf.finishPage(page)

            cleanupOldExports(context)
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(exportDir, "$filePrefix${System.currentTimeMillis()}.pdf")
            FileOutputStream(file).use { out ->
                pdf.writeTo(out)
            }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        } finally {
            pdf.close()
        }
    }

    private fun buildDiscrepancyReportLines(report: SettlementDiscrepancyReport): List<String> = buildList {
        add("근무지/대상: ${report.title}")
        add("정산 기간: ${report.periodStartIso} ~ ${report.periodEndIso}")
        add("------------------------------")
        add("예상 실수령액: ${PayrollCalculator.formatWon(report.expectedNetPay)}")
        add("실제 입금액:   ${PayrollCalculator.formatWon(report.actualDepositedWon)}")
        val sign = if (report.differenceWon > 0L) "+" else ""
        add("차액:          $sign${PayrollCalculator.formatWon(report.differenceWon)}")
        add("진단 요약:     ${report.summary}")
        add("------------------------------")
        if (report.causes.isNotEmpty()) {
            add("[추정 원인 상세]")
            report.causes.forEachIndexed { idx, cause ->
                val estSign = if (cause.estimatedAmountWon > 0L) "+" else ""
                add("${idx + 1}. ${cause.kind.label} ($estSign${PayrollCalculator.formatWon(cause.estimatedAmountWon)})")
                add("   ${cause.explanation}")
            }
        }
    }

    fun renderDiscrepancyReportPngUri(
        context: Context,
        report: SettlementDiscrepancyReport
    ): Result<Uri> = runCatching {
        val width = 1080
        val lineHeight = 48
        val tempPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 26f
            typeface = Typeface.MONOSPACE
        }
        val wrapped = buildDiscrepancyReportLines(report).flatMap { wrapTextLine(it, tempPaint, 912f) }
        val headerHeight = 190
        val footerHeight = 96
        val height = (headerHeight + wrapped.size * lineHeight + footerHeight).coerceIn(680, MAX_PNG_HEIGHT)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.parseColor("#F2F4F6"))
            val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            canvas.drawRoundRect(RectF(40f, 40f, (width - 40).toFloat(), (height - 40).toFloat()), 36f, 36f, cardPaint)
            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#111827")
                textSize = 40f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#6B7280")
                textSize = 26f
            }
            val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor(BRAND_ACCENT_HEX)
                strokeWidth = 5f
            }
            canvas.drawText("알바토라 입금 대조 리포트", 84f, 110f, headerPaint)
            canvas.drawText("${report.periodStartIso} ~ ${report.periodEndIso}", 84f, 152f, subPaint)
            canvas.drawLine(84f, 174f, (width - 84).toFloat(), 174f, accentPaint)

            tempPaint.color = Color.parseColor("#1F2937")
            var y = headerHeight + 48f
            for (line in wrapped) {
                if (y > height - footerHeight) break
                canvas.drawText(line, 84f, y, tempPaint)
                y += lineHeight
            }
            cleanupOldExports(context)
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(exportDir, "discrepancy_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 95, it) }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        } finally {
            bitmap.recycle()
        }
    }

    fun renderDiscrepancyReportPdfUri(
        context: Context,
        report: SettlementDiscrepancyReport
    ): Result<Uri> = renderLinesPdfUri(
        context = context,
        headerTitle = "알바토라 입금 대조 리포트 - ${report.title}",
        rawLines = buildDiscrepancyReportLines(report),
        filePrefix = "discrepancy_"
    )

    fun shareUri(
        context: Context,
        uri: Uri,
        mimeType: String,
        chooserTitle: String
    ) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newUri(context.contentResolver, chooserTitle, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
    }
}
