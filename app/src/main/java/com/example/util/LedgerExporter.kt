package com.example.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.model.LedgerEntry
import com.example.data.model.TransactionType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object LedgerExporter {

    private fun csvEscape(value: String): String {
        val clean = value.replace("\r", " ").replace("\n", " ")
        return if (clean.contains(",") || clean.contains("\"") || clean.contains(";")) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else {
            clean
        }
    }

    fun buildCsvContent(
        entries: List<LedgerEntry>,
        useBengaliDigits: Boolean
    ): String {
        val sorted = entries.sortedWith(
            compareByDescending<LedgerEntry> { it.dateKey }
                .thenByDescending { it.dateEpochMillis }
        )
        return buildString {
            // UTF-8 BOM so Excel / Google Sheets renders Bengali text cleanly
            append('\uFEFF')
            appendLine("তারিখ,ধরন,বিবরণ,বিভাগ,পেমেন্ট মাধ্যম,পরিমাণ (টাকা),নোট")
            sorted.forEach { entry ->
                val date = entry.dateKey
                val type = entry.parsedType.labelBn
                val title = entry.title.ifBlank { entry.parsedCategory.labelBn }
                val category = entry.parsedCategory.labelBn
                val payment = entry.parsedPayment.labelBn
                val amountStr = BengaliFormat.formatNumber(entry.amount, useBengali = false, decimals = true)
                    .replace(",", "")
                val note = entry.note.orEmpty()
                append(csvEscape(if (useBengaliDigits) BengaliFormat.toBengaliDigits(date) else date))
                append(',')
                append(csvEscape(type))
                append(',')
                append(csvEscape(title))
                append(',')
                append(csvEscape(category))
                append(',')
                append(csvEscape(payment))
                append(',')
                append(csvEscape(amountStr))
                append(',')
                append(csvEscape(note))
                appendLine()
            }
        }
    }

    suspend fun writeCsvToUri(
        context: Context,
        uri: Uri,
        entries: List<LedgerEntry>,
        useBengaliDigits: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val csv = buildCsvContent(entries, useBengaliDigits)
            val stream = context.contentResolver.openOutputStream(uri)
                ?: throw IllegalStateException("ফাইল তৈরি করা যায়নি।")
            stream.use { out ->
                out.write(csv.toByteArray(Charsets.UTF_8))
                out.flush()
            }
        }
    }

    suspend fun writePdfToUri(
        context: Context,
        uri: Uri,
        title: String,
        periodLabel: String,
        entries: List<LedgerEntry>,
        useBengaliDigits: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val sorted = entries.sortedWith(
                compareByDescending<LedgerEntry> { it.dateKey }
                    .thenByDescending { it.dateEpochMillis }
            )
            val income = sorted.filter { it.parsedType == TransactionType.INCOME }.sumOf { it.amount }
            val expense = sorted.filter { it.parsedType == TransactionType.EXPENSE }.sumOf { it.amount }
            val balance = income - expense

            val displayFont = ResourcesCompat.getFont(context, R.font.hind_siliguri) ?: Typeface.DEFAULT
            val bodyFont = ResourcesCompat.getFont(context, R.font.noto_sans_bengali) ?: Typeface.DEFAULT

            val emerald = Color.rgb(15, 107, 81)
            val emeraldSoft = Color.rgb(228, 244, 238)
            val terracotta = Color.rgb(200, 75, 49)
            val terracottaSoft = Color.rgb(252, 234, 230)
            val alabaster = Color.rgb(247, 245, 240)
            val ink = Color.rgb(27, 36, 32)
            val muted = Color.rgb(90, 101, 96)
            val line = Color.rgb(226, 220, 208)

            // Standard A4 size in PDF points (72 dpi)
            val pageWidth = 595
            val pageHeight = 842
            val margin = 36f
            val contentWidth = pageWidth - margin * 2

            val pdf = PdfDocument()
            var pageNumber = 1
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            var canvas = page.canvas

            fun drawStaticText(
                c: Canvas,
                text: String,
                x: Float,
                y: Float,
                width: Int,
                paint: TextPaint,
                alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
            ): Float {
                val layout = StaticLayout.Builder
                    .obtain(text, 0, text.length, paint, width.coerceAtLeast(10))
                    .setAlignment(alignment)
                    .setIncludePad(false)
                    .build()
                c.save()
                c.translate(x, y)
                layout.draw(c)
                c.restore()
                return layout.height.toFloat()
            }

            fun drawPageFooter(c: Canvas, num: Int) {
                val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = muted
                    textSize = 9f
                    typeface = bodyFont
                }
                val pageLabel = "পৃষ্ঠা ${BengaliFormat.localizeDigits(num.toString(), useBengaliDigits)}"
                drawStaticText(c, "হিসাব খাতা • $periodLabel", margin, pageHeight - 28f, (contentWidth / 2).toInt(), footerPaint)
                drawStaticText(c, pageLabel, margin + contentWidth / 2f, pageHeight - 28f, (contentWidth / 2).toInt(), footerPaint, Layout.Alignment.ALIGN_OPPOSITE)
            }

            val headerTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 22f
                typeface = Typeface.create(displayFont, Typeface.BOLD)
            }
            val headerSubPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(220, 245, 235)
                textSize = 11.5f
                typeface = bodyFont
            }
            val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = muted
                textSize = 9.5f
                typeface = bodyFont
            }
            val valuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ink
                textSize = 13.5f
                typeface = Typeface.create(displayFont, Typeface.BOLD)
            }
            val rowTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ink
                textSize = 10f
                typeface = bodyFont
            }
            val rowMutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = muted
                textSize = 8.5f
                typeface = bodyFont
            }
            val rowAmountPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 10.5f
                typeface = Typeface.create(displayFont, Typeface.BOLD)
            }
            val tableHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = emerald
                textSize = 10f
                typeface = Typeface.create(displayFont, Typeface.BOLD)
            }
            val rectPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = line
                strokeWidth = 0.8f
                style = Paint.Style.STROKE
            }

            // Header banner on page 1
            rectPaint.color = emerald
            val headerRect = RectF(margin, margin, pageWidth - margin, margin + 74f)
            canvas.drawRoundRect(headerRect, 12f, 12f, rectPaint)

            drawStaticText(canvas, title, margin + 18f, margin + 14f, (contentWidth - 36f).toInt(), headerTitlePaint)
            drawStaticText(canvas, periodLabel, margin + 18f, margin + 45f, (contentWidth - 36f).toInt(), headerSubPaint)

            var cursorY = margin + 92f

            // Summary 3 cards
            val cardGap = 10f
            val cardW = (contentWidth - cardGap * 2) / 3f
            val cardH = 54f
            val summaryItems = listOf(
                Triple("মোট আয়", BengaliFormat.formatTaka(income, useBengaliDigits), Pair(emeraldSoft, emerald)),
                Triple("মোট খরচ", BengaliFormat.formatTaka(expense, useBengaliDigits), Pair(terracottaSoft, terracotta)),
                Triple("নিট ব্যালেন্স", BengaliFormat.formatTaka(balance, useBengaliDigits), Pair(alabaster, if (balance >= 0) emerald else terracotta))
            )
            summaryItems.forEachIndexed { idx, (lbl, amountText, colors) ->
                val x = margin + idx * (cardW + cardGap)
                rectPaint.color = colors.first
                val r = RectF(x, cursorY, x + cardW, cursorY + cardH)
                canvas.drawRoundRect(r, 8f, 8f, rectPaint)
                canvas.drawRoundRect(r, 8f, 8f, borderPaint)
                drawStaticText(canvas, lbl, x + 10f, cursorY + 9f, (cardW - 20f).toInt(), labelPaint)
                valuePaint.color = colors.second
                drawStaticText(canvas, amountText, x + 10f, cursorY + 26f, (cardW - 20f).toInt(), valuePaint)
            }

            cursorY += cardH + 22f

            // Column positions
            val colDateX = margin + 8f
            val colDateW = 72
            val colDescX = colDateX + colDateW + 8f
            val colDescW = 205
            val colMethodX = colDescX + colDescW + 8f
            val colMethodW = 100
            val colAmtX = colMethodX + colMethodW + 6f
            val colAmtW = (pageWidth - margin - 8f - colAmtX).toInt()

            fun drawTableHeader() {
                rectPaint.color = emeraldSoft
                canvas.drawRoundRect(RectF(margin, cursorY, pageWidth - margin, cursorY + 26f), 6f, 6f, rectPaint)
                drawStaticText(canvas, "তারিখ", colDateX, cursorY + 6f, colDateW, tableHeaderPaint)
                drawStaticText(canvas, "বিবরণ ও বিভাগ", colDescX, cursorY + 6f, colDescW, tableHeaderPaint)
                drawStaticText(canvas, "মাধ্যম", colMethodX, cursorY + 6f, colMethodW, tableHeaderPaint)
                drawStaticText(canvas, "পরিমাণ", colAmtX, cursorY + 6f, colAmtW, tableHeaderPaint, Layout.Alignment.ALIGN_OPPOSITE)
                cursorY += 32f
            }

            drawTableHeader()

            if (sorted.isEmpty()) {
                drawStaticText(
                    canvas,
                    "এই সময়ের মধ্যে কোনো হিসাব পাওয়া যায়নি।",
                    margin + 12f,
                    cursorY + 12f,
                    (contentWidth - 24f).toInt(),
                    rowMutedPaint
                )
            } else {
                sorted.forEachIndexed { index, entry ->
                    val descLine = entry.title.ifBlank { entry.parsedCategory.labelBn }
                    val subLine = buildString {
                        append(entry.parsedCategory.labelBn)
                        if (!entry.note.isNullOrBlank()) {
                            append(" • ")
                            append(entry.note)
                        }
                    }

                    val rowEstimatedHeight = if (subLine.length > 36) 46f else 36f
                    if (cursorY + rowEstimatedHeight > pageHeight - 48f) {
                        drawPageFooter(canvas, pageNumber)
                        pdf.finishPage(page)
                        pageNumber += 1
                        page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                        canvas = page.canvas
                        cursorY = margin
                        drawTableHeader()
                    }

                    if (index % 2 == 1) {
                        rectPaint.color = alabaster
                        canvas.drawRect(margin, cursorY - 2f, pageWidth - margin, cursorY + rowEstimatedHeight - 4f, rectPaint)
                    }

                    val dateDisplay = if (useBengaliDigits) BengaliFormat.toBengaliDigits(entry.dateKey) else entry.dateKey
                    val isExpense = entry.parsedType == TransactionType.EXPENSE
                    val amtDisplay = BengaliFormat.formatTaka(
                        amount = entry.amount,
                        useBengali = useBengaliDigits,
                        includeSign = true,
                        isExpense = isExpense
                    )

                    drawStaticText(canvas, dateDisplay, colDateX, cursorY + 4f, colDateW, rowTextPaint)
                    val titleH = drawStaticText(canvas, descLine, colDescX, cursorY + 2f, colDescW, rowTextPaint)
                    drawStaticText(canvas, subLine, colDescX, cursorY + titleH + 3f, colDescW, rowMutedPaint)
                    drawStaticText(canvas, entry.parsedPayment.labelBn, colMethodX, cursorY + 4f, colMethodW, rowTextPaint)
                    rowAmountPaint.color = if (isExpense) terracotta else emerald
                    drawStaticText(canvas, amtDisplay, colAmtX, cursorY + 4f, colAmtW, rowAmountPaint, Layout.Alignment.ALIGN_OPPOSITE)

                    cursorY += rowEstimatedHeight
                    canvas.drawLine(margin, cursorY - 2f, pageWidth - margin, cursorY - 2f, borderPaint)
                }
            }

            drawPageFooter(canvas, pageNumber)
            pdf.finishPage(page)

            val stream = context.contentResolver.openOutputStream(uri)
                ?: throw IllegalStateException("PDF ফাইল তৈরি করা যায়নি।")
            stream.use { out ->
                pdf.writeTo(out)
                out.flush()
            }
            pdf.close()
        }
    }
}
