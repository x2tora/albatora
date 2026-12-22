package com.albatora.app.domain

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
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import java.io.FileOutputStream

object ExportManager {

    fun buildCsvContent(
        items: List<ResolvedRecordItem>,
        includeBom: Boolean = true
    ): String {
        val sb = StringBuilder()
        if (includeBom) sb.append('\uFEFF')
        sb.appendLine("날짜,근무지,구분,시작,종료,인정시간(분),기본급,수당합계,지원금,세금,수수료,경비,추가공제,실수령액,입금상태,태그,메모")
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
        return sb.toString()
    }

    fun escapeCsvCell(raw: String): String {
        val needsQuote = raw.contains(',') || raw.contains('"') || raw.contains('\n') || raw.contains('\r')
        if (!needsQuote) return raw
        return "\"${raw.replace("\"", "\"\"")}\""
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
        val writer = QRCodeWriter()
        val hints = mapOf(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.MARGIN to 1
        )
        val matrix = writer.encode(payload, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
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
        canvas.drawText("AlbaTora · ToraDS 2.0", width / 2f, 956f, subPaint)
        qrBmp.recycle()

        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, "qr_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
        bmp.recycle()
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun renderWorkDetailCardPngUri(
        context: Context,
        item: ResolvedRecordItem
    ): Result<Uri> = runCatching {
        val rec = item.record
        val br = item.breakdown
        val width = 960
        val height = 1080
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
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2563EB") }
        canvas.drawRoundRect(RectF(56f, 56f, (width - 56).toFloat(), 236f), 44f, 44f, brandPaint)
        canvas.drawRect(56f, 180f, (width - 56).toFloat(), 236f, brandPaint)

        val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 44f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val whiteSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DBEAFE")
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
        val rows = buildList {
            add("인정 근무시간" to PayrollCalculator.formatDurationKorean(br.paidWorkMinutes))
            add("기본 급여" to PayrollCalculator.formatWon(br.basePay))
            if (br.allowancePay > 0L) add("가산 수당" to "+${PayrollCalculator.formatWon(br.allowancePay)}")
            if (br.siteBonus > 0L) add("지원금/보너스" to "+${PayrollCalculator.formatWon(br.siteBonus)}")
            if (br.taxAmount > 0L) add("세금 공제" to "-${PayrollCalculator.formatWon(br.taxAmount)}")
            if (br.agencyFee > 0L) add("소개 수수료" to "-${PayrollCalculator.formatWon(br.agencyFee)}")
            if (br.transportExpense + br.mealExpense > 0L) {
                add("교통/식비" to "-${PayrollCalculator.formatWon(br.transportExpense + br.mealExpense)}")
            }
            if (br.extraDeduction > 0L) add("추가 공제" to "-${PayrollCalculator.formatWon(br.extraDeduction)}")
            add("입금 상태" to if (item.isVirtualSchedule) "예정" else rec.paymentStatus.label)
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
        canvas.drawText("AlbaTora · ToraDS 2.0", width / 2f, (height - 96).toFloat(), footerPaint)

        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, "work_card_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 95, it) }
        bitmap.recycle()
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun renderPayslipPngUri(
        context: Context,
        title: String,
        summary: SettlementSummary
    ): Result<Uri> = runCatching {
        val lines = PayrollCalculator.buildPayslipText(title, summary).lines()
        val width = 1080
        val lineHeight = 52
        val headerHeight = 190
        val footerHeight = 96
        val height = (headerHeight + (lines.size * lineHeight) + footerHeight).coerceAtLeast(680)

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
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
            color = Color.parseColor("#2563EB")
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

        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, "payslip_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        bitmap.recycle()
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun renderPayslipPdfUri(
        context: Context,
        title: String,
        summary: SettlementSummary
    ): Result<Uri> = runCatching {
        val lines = PayrollCalculator.buildPayslipText(title, summary).lines()
        val pageWidth = 595
        val pageHeight = 842
        val pdf = PdfDocument()

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 11f
            typeface = Typeface.MONOSPACE
        }

        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
        var page = pdf.startPage(pageInfo)
        var canvas = page.canvas
        canvas.drawText("알바토라 급여 명세서 - $title", 40f, 52f, titlePaint)
        var y = 84f

        for (line in lines) {
            if (y > pageHeight - 48f) {
                pdf.finishPage(page)
                pageNumber++
                pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                page = pdf.startPage(pageInfo)
                canvas = page.canvas
                y = 48f
            }
            canvas.drawText(line, 40f, y, bodyPaint)
            y += 18f
        }
        pdf.finishPage(page)

        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, "payslip_${System.currentTimeMillis()}.pdf")
        FileOutputStream(file).use { out ->
            pdf.writeTo(out)
        }
        pdf.close()
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun shareUri(
        context: Context,
        uri: Uri,
        mimeType: String,
        chooserTitle: String
    ) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, chooserTitle))
    }
}
