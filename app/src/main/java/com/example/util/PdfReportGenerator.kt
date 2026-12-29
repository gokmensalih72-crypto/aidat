package com.example.util

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.AidatFormatters
import com.example.data.BuildingSettings
import com.example.data.MONTHS_TR
import com.example.data.YearLedger
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfReportGenerator {

    private const val PAGE_WIDTH = 595 // A4 in points (72 dpi)
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2

    fun generateReportPdf(
        outputStream: OutputStream,
        settings: BuildingSettings,
        ledger: YearLedger,
        isMonthly: Boolean,
        monthIndex: Int
    ) {
        val doc = PdfDocument()
        val trLocale = Locale.forLanguageTag("tr-TR")
        val monthName = if (isMonthly && monthIndex in 0..11) MONTHS_TR[monthIndex] else ""

        // Compute rows
        var totalDuesIncome = 0.0
        val incomeRows: List<List<String>> = if (isMonthly) {
            ledger.apartments.map { apt ->
                val p = apt.payments.getOrNull(monthIndex)
                val amt = p?.amount ?: 0.0
                totalDuesIncome += amt
                listOf(
                    apt.no.toString(),
                    apt.name,
                    if (apt.exempt) "Muaf" else if (amt > 0.0) "Ödendi" else "Bekliyor",
                    p?.date?.ifBlank { "-" } ?: "-",
                    AidatFormatters.formatTL(amt)
                )
            }
        } else {
            ledger.apartments.map { apt ->
                val s = AidatFormatters.computeAptStats(apt, ledger.monthlyFee)
                totalDuesIncome += s.paid
                listOf(
                    apt.no.toString(),
                    apt.name,
                    when {
                        apt.exempt -> "Muaf"
                        s.remaining == 0.0 && ledger.monthlyFee > 0.0 -> "Tamamlandı"
                        else -> "Devam Ediyor"
                    },
                    AidatFormatters.formatTL(s.paid),
                    AidatFormatters.formatTL(s.remaining)
                )
            }
        }

        val filteredExtra = if (isMonthly) {
            ledger.extraIncomes.filter { AidatFormatters.expenseMatchesMonth(it.date, monthIndex) }
        } else ledger.extraIncomes
        val totalExtra = filteredExtra.sumOf { it.amount }
        val extraRows = filteredExtra.map {
            listOf(it.date.ifBlank { "-" }, it.title, it.category, AidatFormatters.formatTL(it.amount))
        }

        val filteredExpenses = if (isMonthly) {
            ledger.expenses.filter { AidatFormatters.expenseMatchesMonth(it.date, monthIndex) }
        } else ledger.expenses
        val totalExpense = filteredExpenses.sumOf { it.amount }
        val expenseRows = filteredExpenses.map {
            listOf(it.date.ifBlank { "-" }, it.title, it.category, AidatFormatters.formatTL(it.amount))
        }

        val totalAllIncome = totalDuesIncome + totalExtra
        val netBalance = totalAllIncome - totalExpense

        var pageNumber = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas

        fun nextPage(): Float {
            doc.finishPage(page)
            pageNumber++
            page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            canvas = page.canvas
            return MARGIN + 8f
        }

        // Paints
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
            strokeWidth = 0.8f
        }

        // Header banner
        bgPaint.color = Color.rgb(15, 23, 42)
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 84f, bgPaint)

        textPaint.color = Color.WHITE
        textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textPaint.textSize = 15f
        val titleSuffix = if (isMonthly) "$monthName Ayı Gelir & Gider Raporu" else "Yıllık Toplu Gelir & Gider Raporu"
        canvas.drawText(truncateText("${settings.apartmentName} - ${ledger.year} $titleSuffix", textPaint, CONTENT_WIDTH), MARGIN, 38f, textPaint)

        textPaint.color = Color.rgb(203, 213, 225)
        textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        textPaint.textSize = 9.5f
        val todayStr = SimpleDateFormat("dd.MM.yyyy", trLocale).format(Date())
        canvas.drawText("${settings.location}  |  Oluşturma Tarihi: $todayStr", MARGIN, 60f, textPaint)

        // 3 Summary KPI Cards
        var cursorY = 102f
        val cardGap = 10f
        val cardW = (CONTENT_WIDTH - cardGap * 2) / 3f
        val cardH = 48f

        drawSummaryBox(
            canvas, RectF(MARGIN, cursorY, MARGIN + cardW, cursorY + cardH),
            Color.rgb(236, 253, 245), Color.rgb(5, 150, 105),
            "TOPLAM GELİR (AİDAT+EK)", AidatFormatters.formatTL(totalAllIncome)
        )
        drawSummaryBox(
            canvas, RectF(MARGIN + cardW + cardGap, cursorY, MARGIN + cardW * 2 + cardGap, cursorY + cardH),
            Color.rgb(255, 241, 242), Color.rgb(225, 29, 72),
            "TOPLAM GİDER", AidatFormatters.formatTL(totalExpense)
        )
        drawSummaryBox(
            canvas, RectF(MARGIN + (cardW + cardGap) * 2, cursorY, MARGIN + CONTENT_WIDTH, cursorY + cardH),
            Color.rgb(241, 245, 249), if (netBalance < 0) Color.rgb(225, 29, 72) else Color.rgb(15, 23, 42),
            if (isMonthly) "AY NET FARKI" else "NET KASA", AidatFormatters.formatTL(netBalance)
        )
        cursorY += cardH + 22f

        fun drawTable(
            sectionTitle: String,
            headerBg: Int,
            headers: List<String>,
            colWeights: List<Float>,
            rows: List<List<String>>
        ) {
            if (cursorY > PAGE_HEIGHT - 90f) cursorY = nextPage()

            // Section Title
            textPaint.color = Color.rgb(15, 23, 42)
            textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textPaint.textSize = 11.5f
            canvas.drawText(sectionTitle, MARGIN, cursorY, textPaint)
            cursorY += 10f

            val rowHeight = 22f
            val colWidths = colWeights.map { it * CONTENT_WIDTH }

            fun drawHeaderRow() {
                bgPaint.color = headerBg
                canvas.drawRect(MARGIN, cursorY, MARGIN + CONTENT_WIDTH, cursorY + rowHeight, bgPaint)
                textPaint.color = Color.WHITE
                textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textPaint.textSize = 8.5f
                var x = MARGIN
                headers.forEachIndexed { idx, h ->
                    canvas.drawText(truncateText(h, textPaint, colWidths[idx] - 8f), x + 5f, cursorY + 14.5f, textPaint)
                    x += colWidths[idx]
                }
                cursorY += rowHeight
            }

            drawHeaderRow()

            val effectiveRows = rows.ifEmpty {
                listOf(List(headers.size) { i -> if (i == 1) "Kayıt bulunmuyor" else "-" })
            }

            effectiveRows.forEachIndexed { rowIdx, row ->
                if (cursorY + rowHeight > PAGE_HEIGHT - MARGIN) {
                    cursorY = nextPage()
                    drawHeaderRow()
                }
                if (rowIdx % 2 == 1) {
                    bgPaint.color = Color.rgb(248, 250, 252)
                    canvas.drawRect(MARGIN, cursorY, MARGIN + CONTENT_WIDTH, cursorY + rowHeight, bgPaint)
                }
                textPaint.color = Color.rgb(30, 41, 59)
                textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                textPaint.textSize = 8.5f
                var x = MARGIN
                row.forEachIndexed { idx, cell ->
                    canvas.drawText(truncateText(cell, textPaint, colWidths[idx] - 8f), x + 5f, cursorY + 14.5f, textPaint)
                    x += colWidths[idx]
                }
                canvas.drawLine(MARGIN, cursorY + rowHeight, MARGIN + CONTENT_WIDTH, cursorY + rowHeight, linePaint)
                cursorY += rowHeight
            }
            cursorY += 18f
        }

        // Table 1: Aidat Tahsilatı
        drawTable(
            sectionTitle = "1. Aidat Tahsilatı",
            headerBg = Color.rgb(15, 23, 42),
            headers = if (isMonthly) listOf("Daire", "Ad Soyad", "Durum", "Tarih", "Tutar")
            else listOf("Daire", "Ad Soyad", "Durum", "Ödenen", "Kalan"),
            colWeights = listOf(0.10f, 0.36f, 0.18f, 0.18f, 0.18f),
            rows = incomeRows
        )

        // Table 2: Ek Gelirler (optional)
        if (extraRows.isNotEmpty()) {
            drawTable(
                sectionTitle = if (isMonthly) "2. Ek Gelirler ($monthName ${ledger.year})" else "2. Ek Gelirler (${ledger.year})",
                headerBg = Color.rgb(13, 148, 136),
                headers = listOf("Tarih", "Açıklama", "Kategori", "Tutar"),
                colWeights = listOf(0.16f, 0.42f, 0.24f, 0.18f),
                rows = extraRows
            )
        }

        // Table 3: Giderler
        val expStep = if (extraRows.isNotEmpty()) "3." else "2."
        drawTable(
            sectionTitle = if (isMonthly) "$expStep Apartman Giderleri ($monthName ${ledger.year})" else "$expStep Apartman Giderleri (${ledger.year})",
            headerBg = Color.rgb(225, 29, 72),
            headers = listOf("Tarih", "Açıklama", "Kategori", "Tutar"),
            colWeights = listOf(0.16f, 0.42f, 0.24f, 0.18f),
            rows = expenseRows
        )

        doc.finishPage(page)
        try {
            doc.writeTo(outputStream)
        } finally {
            doc.close()
        }
    }

    private fun drawSummaryBox(
        canvas: Canvas,
        rect: RectF,
        bgColor: Int,
        accentColor: Int,
        label: String,
        value: String
    ) {
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
        canvas.drawRoundRect(rect, 8f, 8f, bg)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 7.5f
        }
        canvas.drawText(label, rect.left + 10f, rect.top + 17f, labelPaint)

        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 12.5f
        }
        canvas.drawText(value, rect.left + 10f, rect.top + 36f, valuePaint)
    }

    private fun truncateText(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, end) + "…"
    }
}
