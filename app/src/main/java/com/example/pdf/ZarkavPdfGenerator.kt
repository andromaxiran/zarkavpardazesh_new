package com.example.pdf

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.model.ExplorationReport
import com.example.data.model.TenderEvaluation
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ZarkavPdfGenerator {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f
    private const val CONTENT_WIDTH = (PAGE_WIDTH - 72)

    private fun loadPersianTypeface(context: Context): Typeface {
        return try {
            ResourcesCompat.getFont(context, R.font.vazirmatn) ?: Typeface.DEFAULT
        } catch (_: Exception) {
            Typeface.DEFAULT
        }
    }

    fun generateExplorationPdf(
        context: Context,
        report: ExplorationReport,
    ): Result<File> = runCatching {
        val typeface = loadPersianTypeface(context)
        val document = PdfDocument()
        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas

        val headerBgPaint = Paint().apply {
            color = Color.rgb(17, 24, 33)
            style = Paint.Style.FILL
        }
        val accentGoldPaint = Paint().apply {
            color = Color.rgb(234, 179, 8)
            style = Paint.Style.FILL
        }
        val cardPaint = Paint().apply {
            color = Color.rgb(244, 242, 234)
            style = Paint.Style.FILL
        }
        val dividerPaint = Paint().apply {
            color = Color.rgb(210, 204, 188)
            strokeWidth = 1f
        }

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = Typeface.create(typeface, Typeface.BOLD)
            color = Color.WHITE
            textSize = 16f
        }
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            color = Color.rgb(234, 179, 8)
            textSize = 10.5f
        }
        val sectionTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = Typeface.create(typeface, Typeface.BOLD)
            color = Color.rgb(15, 118, 110)
            textSize = 12f
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            color = Color.rgb(28, 36, 46)
            textSize = 10.5f
        }
        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            color = Color.rgb(78, 93, 108)
            textSize = 9.5f
        }

        // Top banner
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 86f, headerBgPaint)
        canvas.drawRect(0f, 82f, PAGE_WIDTH.toFloat(), 86f, accentGoldPaint)
        drawRtlBlock(
            canvas = canvas,
            text = "زرکاو | گزارش فنی اکتشاف هوشمند معدن",
            paint = titlePaint,
            x = MARGIN,
            y = 18f,
            width = CONTENT_WIDTH,
        )
        val dateText = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(
            report.createdAt?.toDate() ?: Date()
        )
        drawRtlBlock(
            canvas = canvas,
            text = "${report.title}  |  تاریخ: $dateText",
            paint = subtitlePaint,
            x = MARGIN,
            y = 46f,
            width = CONTENT_WIDTH,
        )

        var cursorY = 104f

        // Metadata summary box
        val metaBox = RectF(MARGIN, cursorY, PAGE_WIDTH - MARGIN, cursorY + 76f)
        canvas.drawRoundRect(metaBox, 8f, 8f, cardPaint)

        val metaLines = buildString {
            append("پهنه زمین‌شناسی: ${report.tectonicBelt}\n")
            append("مختصات مرکز: ${"%.4f".format(report.centerLat)}° N , ${"%.4f".format(report.centerLon)}° E  |  مساحت: ${"%.2f".format(report.areaKm2)} km²\n")
            append("امتیاز پتانسیل معدنی: ${report.mineralPotentialScore}/100  |  آلتراسیون غالب: ${report.dominantAlteration}")
        }
        drawRtlBlock(
            canvas = canvas,
            text = metaLines,
            paint = bodyPaint,
            x = MARGIN + 12f,
            y = cursorY + 10f,
            width = CONTENT_WIDTH - 24,
        )
        cursorY += 92f

        val sections = listOf(
            "۱. تحلیل زون‌های آلتراسیون گرمابی" to report.alterationsSummary,
            "۲. تحلیل گسل‌ها و ساختارهای تکتونیکی" to report.faultsSummary,
            "۳. اندیس‌های معدنی و کانی‌زایی هدف (${report.targetMinerals.joinToString("، ")})" to report.mineralIndicesSummary,
            "۴. وضعیت زمین‌شناسی و سنگ‌شناسی منطقه" to report.geologySummary,
            "۵. پیشنهاد مراحل بعدی عملیات اکتشاف" to report.recommendedNextSteps,
        )

        for ((heading, content) in sections) {
            val headingHeight = measureRtlHeight(heading, sectionTitlePaint, CONTENT_WIDTH)
            val contentHeight = measureRtlHeight(content, bodyPaint, CONTENT_WIDTH)
            val blockHeight = headingHeight + contentHeight + 22f

            if (cursorY + blockHeight > PAGE_HEIGHT - 56f) {
                drawFooter(canvas, metaPaint, pageNumber)
                document.finishPage(page)
                pageNumber += 1
                page = document.startPage(
                    PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                )
                canvas = page.canvas
                cursorY = MARGIN
            }

            drawRtlBlock(canvas, heading, sectionTitlePaint, MARGIN, cursorY, CONTENT_WIDTH)
            cursorY += headingHeight + 4f
            drawRtlBlock(canvas, content, bodyPaint, MARGIN, cursorY, CONTENT_WIDTH)
            cursorY += contentHeight + 10f
            canvas.drawLine(MARGIN, cursorY, PAGE_WIDTH - MARGIN, cursorY, dividerPaint)
            cursorY += 10f
        }

        drawFooter(canvas, metaPaint, pageNumber)
        document.finishPage(page)

        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(dir, "zarkav_exploration_${System.currentTimeMillis()}.pdf")
        FileOutputStream(file).use { out ->
            document.writeTo(out)
        }
        document.close()
        file
    }

    fun generateTenderPdf(
        context: Context,
        evaluation: TenderEvaluation,
    ): Result<File> = runCatching {
        val typeface = loadPersianTypeface(context)
        val document = PdfDocument()
        val page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create())
        val canvas = page.canvas

        val headerBgPaint = Paint().apply {
            color = Color.rgb(17, 24, 33)
            style = Paint.Style.FILL
        }
        val accentGoldPaint = Paint().apply {
            color = Color.rgb(234, 179, 8)
            style = Paint.Style.FILL
        }
        val cardPaint = Paint().apply {
            color = Color.rgb(244, 242, 234)
            style = Paint.Style.FILL
        }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = Typeface.create(typeface, Typeface.BOLD)
            color = Color.WHITE
            textSize = 15.5f
        }
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            color = Color.rgb(234, 179, 8)
            textSize = 10.5f
        }
        val sectionTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = Typeface.create(typeface, Typeface.BOLD)
            color = Color.rgb(180, 83, 9)
            textSize = 12f
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            color = Color.rgb(28, 36, 46)
            textSize = 10.5f
        }
        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            color = Color.rgb(78, 93, 108)
            textSize = 9.5f
        }

        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 86f, headerBgPaint)
        canvas.drawRect(0f, 82f, PAGE_WIDTH.toFloat(), 86f, accentGoldPaint)
        drawRtlBlock(
            canvas = canvas,
            text = "زرکاو | گزارش ارزیابی فنی محدوده مزایده‌ای",
            paint = titlePaint,
            x = MARGIN,
            y = 18f,
            width = CONTENT_WIDTH,
        )
        drawRtlBlock(
            canvas = canvas,
            text = "کد آگهی: ${evaluation.tenderCode}  |  ${evaluation.title}",
            paint = subtitlePaint,
            x = MARGIN,
            y = 46f,
            width = CONTENT_WIDTH,
        )

        var cursorY = 104f
        val metaBox = RectF(MARGIN, cursorY, PAGE_WIDTH - MARGIN, cursorY + 72f)
        canvas.drawRoundRect(metaBox, 8f, 8f, cardPaint)
        val metaText = buildString {
            append("استان: ${evaluation.province}  |  ماده معدنی: ${evaluation.targetMineral}\n")
            append("مختصات: ${"%.4f".format(evaluation.centerLat)}° N , ${"%.4f".format(evaluation.centerLon)}° E  |  مساحت: ${"%.1f".format(evaluation.areaHectares)} هکتار\n")
            append("امتیاز جذابیت فنی و اقتصادی: ${evaluation.feasibilityScore}/100")
        }
        drawRtlBlock(canvas, metaText, bodyPaint, MARGIN + 12f, cursorY + 10f, CONTENT_WIDTH - 24)
        cursorY += 88f

        val sections = listOf(
            "۱. انطباق زمین‌شناسی با آلتراسیون و گسل‌ها" to evaluation.geologicalMatch,
            "۲. ارزیابی ریسک‌های اکتشافی و فنی" to evaluation.riskAssessment,
            "۳. پیشنهاد فنی پیش از شرکت در مزایده" to evaluation.biddingRecommendation,
        )

        for ((heading, content) in sections) {
            val h1 = measureRtlHeight(heading, sectionTitlePaint, CONTENT_WIDTH)
            val h2 = measureRtlHeight(content, bodyPaint, CONTENT_WIDTH)
            drawRtlBlock(canvas, heading, sectionTitlePaint, MARGIN, cursorY, CONTENT_WIDTH)
            cursorY += h1 + 4f
            drawRtlBlock(canvas, content, bodyPaint, MARGIN, cursorY, CONTENT_WIDTH)
            cursorY += h2 + 16f
        }

        drawFooter(canvas, metaPaint, 1)
        document.finishPage(page)

        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(dir, "zarkav_tender_${System.currentTimeMillis()}.pdf")
        FileOutputStream(file).use { out ->
            document.writeTo(out)
        }
        document.close()
        file
    }

    fun sharePdf(context: Context, pdfFile: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "گزارش اکتشاف هوشمند زرکاو")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "اشتراک‌گذاری یا ذخیره گزارش PDF"))
    }

    private fun buildLayout(text: String, paint: TextPaint, width: Int): StaticLayout {
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(TextDirectionHeuristics.ANYRTL_LTR)
            .setLineSpacing(2f, 1.15f)
            .setIncludePad(false)
            .build()
    }

    private fun measureRtlHeight(text: String, paint: TextPaint, width: Int): Float {
        return buildLayout(text, paint, width).height.toFloat()
    }

    private fun drawRtlBlock(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        width: Int,
    ) {
        val layout = buildLayout(text, paint, width)
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun drawFooter(canvas: Canvas, paint: TextPaint, pageNumber: Int) {
        val footer = "تولیدشده توسط سامانه اکتشاف هوشمند زرکاو (Zarkav)  |  صفحه $pageNumber"
        drawRtlBlock(canvas, footer, paint, MARGIN, PAGE_HEIGHT - 30f, CONTENT_WIDTH)
    }
}
