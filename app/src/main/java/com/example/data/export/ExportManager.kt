package com.example.data.export

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.core.AppDateFormat
import com.example.core.CurrencyFormatter
import com.example.core.DateTimeUtils
import com.example.data.local.CategoryEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.data.local.WalletEntity
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ExportManager {

    fun exportCsv(
        outputStream: OutputStream,
        transactions: List<TransactionEntity>,
        wallets: Map<String, WalletEntity>,
        categories: Map<String, CategoryEntity>,
        currencySymbol: String,
        dateFormat: AppDateFormat,
        use12Hour: Boolean
    ) {
        outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
            // UTF-8 BOM for clean Bengali support in Excel
            writer.write("\uFEFF")
            writer.appendLine("ID,Date,Time,Type,Amount ($currencySymbol),Wallet,Target Wallet,Category,Description,Tags,Reference,Notes")
            for (tx in transactions) {
                val date = DateTimeUtils.formatDate(tx.timestamp, dateFormat)
                val time = DateTimeUtils.formatTime(tx.timestamp, use12Hour)
                val amount = CurrencyFormatter.poishaToEditableString(tx.amountPoisha)
                val walletName = wallets[tx.walletId]?.name ?: tx.walletId
                val targetName = tx.targetWalletId?.let { wallets[it]?.name ?: it } ?: ""
                val catName = tx.categoryId?.let { categories[it]?.nameEn ?: it } ?: ""
                val row = listOf(
                    tx.id,
                    date,
                    time,
                    tx.type.name,
                    amount,
                    walletName,
                    targetName,
                    catName,
                    tx.description,
                    tx.tags,
                    tx.referenceId ?: "",
                    tx.notes
                ).joinToString(",") { csvEscape(it) }
                writer.appendLine(row)
            }
        }
    }

    fun exportPdfStatement(
        context: Context,
        outputStream: OutputStream,
        transactions: List<TransactionEntity>,
        wallets: Map<String, WalletEntity>,
        categories: Map<String, CategoryEntity>,
        currencySymbol: String,
        dateFormat: AppDateFormat,
        use12Hour: Boolean,
        periodLabel: String
    ) {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 36f

        val titlePaint = Paint().apply {
            color = Color.rgb(13, 110, 78)
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subtitlePaint = Paint().apply {
            color = Color.DKGRAY
            textSize = 10f
            isAntiAlias = true
        }
        val headerPaint = Paint().apply {
            color = Color.BLACK
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.rgb(30, 41, 59)
            textSize = 9.5f
            isAntiAlias = true
        }
        val linePaint = Paint().apply {
            color = Color.LTGRAY
            strokeWidth = 1f
        }

        val totalIncome = transactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amountPoisha }
        val totalExpense = transactions.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountPoisha }

        var pageNumber = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas
        var y = 44f

        fun drawHeader() {
            canvas.drawText("FMA — Financial Statement", margin, y, titlePaint)
            y += 16f
            canvas.drawText("Period: $periodLabel  |  Generated: ${DateTimeUtils.formatDateTime(System.currentTimeMillis(), dateFormat, use12Hour)}", margin, y, subtitlePaint)
            y += 18f
            canvas.drawText(
                "Income: ${CurrencyFormatter.formatPoisha(totalIncome, currencySymbol)}   " +
                    "Expense: ${CurrencyFormatter.formatPoisha(totalExpense, currencySymbol)}   " +
                    "Net: ${CurrencyFormatter.formatPoisha(totalIncome - totalExpense, currencySymbol)}",
                margin,
                y,
                headerPaint
            )
            y += 12f
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 16f
            canvas.drawText("Date", margin, y, headerPaint)
            canvas.drawText("Type", margin + 80f, y, headerPaint)
            canvas.drawText("Wallet", margin + 155f, y, headerPaint)
            canvas.drawText("Description / Category", margin + 250f, y, headerPaint)
            canvas.drawText("Amount", pageWidth - margin - 75f, y, headerPaint)
            y += 8f
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 14f
        }

        drawHeader()

        for (tx in transactions) {
            if (y > pageHeight - 48f) {
                doc.finishPage(page)
                pageNumber++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = page.canvas
                y = 44f
                drawHeader()
            }
            val dateStr = DateTimeUtils.formatDate(tx.timestamp, dateFormat)
            val walletName = (wallets[tx.walletId]?.name ?: "-").take(14)
            val catName = tx.categoryId?.let { categories[it]?.nameEn } ?: ""
            val desc = (if (tx.description.isNotBlank()) tx.description else catName).take(28)
            val amt = CurrencyFormatter.formatPoisha(tx.amountPoisha, currencySymbol)

            canvas.drawText(dateStr, margin, y, bodyPaint)
            canvas.drawText(tx.type.name.take(10), margin + 80f, y, bodyPaint)
            canvas.drawText(walletName, margin + 155f, y, bodyPaint)
            canvas.drawText(desc, margin + 250f, y, bodyPaint)
            canvas.drawText(amt, pageWidth - margin - 75f, y, bodyPaint)
            y += 15f
        }

        doc.finishPage(page)
        doc.writeTo(outputStream)
        doc.close()
    }

    /**
     * Produces a valid OOXML Excel (.xlsx) workbook readable by Microsoft Excel, LibreOffice, and Google Sheets.
     */
    fun exportXlsx(
        outputStream: OutputStream,
        transactions: List<TransactionEntity>,
        wallets: Map<String, WalletEntity>,
        categories: Map<String, CategoryEntity>,
        currencySymbol: String,
        dateFormat: AppDateFormat,
        use12Hour: Boolean
    ) {
        val rowsXml = StringBuilder()
        val headers = listOf("ID", "Date", "Time", "Type", "Amount ($currencySymbol)", "Wallet", "Target Wallet", "Category", "Description", "Tags", "Reference", "Notes")
        rowsXml.append(buildXlsxRow(1, headers, isHeader = true))

        transactions.forEachIndexed { index, tx ->
            val rowNum = index + 2
            val values = listOf(
                tx.id,
                DateTimeUtils.formatDate(tx.timestamp, dateFormat),
                DateTimeUtils.formatTime(tx.timestamp, use12Hour),
                tx.type.name,
                CurrencyFormatter.poishaToEditableString(tx.amountPoisha),
                wallets[tx.walletId]?.name ?: tx.walletId,
                tx.targetWalletId?.let { wallets[it]?.name ?: it } ?: "",
                tx.categoryId?.let { categories[it]?.nameEn ?: it } ?: "",
                tx.description,
                tx.tags,
                tx.referenceId ?: "",
                tx.notes
            )
            rowsXml.append(buildXlsxRow(rowNum, values, isHeader = false))
        }

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""

        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

        val workbook = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="Transactions" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>"""

        val workbookRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>"""

        val sheet1 = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <sheetData>
    $rowsXml
  </sheetData>
</worksheet>"""

        ZipOutputStream(outputStream).use { zip ->
            writeZipEntry(zip, "[Content_Types].xml", contentTypes)
            writeZipEntry(zip, "_rels/.rels", rels)
            writeZipEntry(zip, "xl/workbook.xml", workbook)
            writeZipEntry(zip, "xl/_rels/workbook.xml.rels", workbookRels)
            writeZipEntry(zip, "xl/worksheets/sheet1.xml", sheet1)
        }
    }

    private fun buildXlsxRow(rowIndex: Int, cells: List<String>, isHeader: Boolean): String {
        val sb = StringBuilder("<row r=\"$rowIndex\">")
        cells.forEachIndexed { colIndex, value ->
            val colRef = "${colLetter(colIndex)}$rowIndex"
            val numeric = !isHeader && colIndex == 4 && value.toDoubleOrNull() != null
            if (numeric) {
                sb.append("<c r=\"$colRef\"><v>$value</v></c>")
            } else {
                sb.append("<c r=\"$colRef\" t=\"inlineStr\"><is><t>${xmlEscape(value)}</t></is></c>")
            }
        }
        sb.append("</row>")
        return sb.toString()
    }

    private fun colLetter(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.append(('A' + (n % 26)))
            n = n / 26 - 1
        }
        return sb.reverse().toString()
    }

    private fun writeZipEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun xmlEscape(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun csvEscape(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n')
        return if (needsQuotes) "\"${value.replace("\"", "\"\"")}\"" else value
    }
}
