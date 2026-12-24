package com.example.finvault.presentation.utils

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.finvault.domain.model.CurrencyFormatter
import com.example.finvault.domain.model.CurrencyPreferences
import com.example.finvault.domain.model.EmiPlan
import com.example.finvault.domain.model.ImportedTransaction
import com.example.finvault.domain.model.ImportedTransactionType
import com.example.finvault.domain.usecase.TransactionCategorizer
import com.example.finvault.domain.usecase.TransactionDescriptionCleaner
import java.io.OutputStream
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class FinVaultReportSummary(
    val totalIncome: BigDecimal,
    val totalExpense: BigDecimal,
    val netMovement: BigDecimal,
    val transactionCount: Int,
    val activeEmiCount: Int,
    val totalMonthlyEmi: BigDecimal,
)

object FinVaultDataExporter {
    fun buildTransactionsCsv(
        transactions: List<ImportedTransaction>,
        currencyPreferences: CurrencyPreferences,
    ): String {
        val builder = StringBuilder()
        builder.appendLine("Date,Description,Category,Type,Amount,Currency,Notes,Tags,Payment Method")
        val sorted = transactions.sortedByDescending { it.date }
        val currencyCode = currencyPreferences.currency.code
        for (transaction in sorted) {
            val cleanedDescription = TransactionDescriptionCleaner.clean(transaction.description)
            val category = TransactionCategorizer.categorize(transaction)
            val converted = currencyPreferences.convert(transaction.amount)
            val amountString = if (converted.compareTo(BigDecimal.ZERO) == 0) {
                "0"
            } else {
                converted.stripTrailingZeros().toPlainString()
            }
            builder.append(csvField(transaction.date))
                .append(',')
                .append(csvField(cleanedDescription))
                .append(',')
                .append(csvField(category))
                .append(',')
                .append(csvField(transaction.type.name))
                .append(',')
                .append(csvField(amountString))
                .append(',')
                .append(csvField(currencyCode))
                .append(',')
                .append(csvField(transaction.notes))
                .append(',')
                .append(csvField(transaction.tags.joinToString("; ")))
                .append(',')
                .append(csvField(transaction.paymentMethod.orEmpty()))
                .append('\n')
        }
        return builder.toString()
    }

    fun buildEmiCsv(
        plans: List<EmiPlan>,
        currencyPreferences: CurrencyPreferences,
    ): String {
        val builder = StringBuilder()
        builder.appendLine("Name,Lender,Monthly Amount,Total Installments,Paid Installments,Remaining Installments,Next Due Date,Status,Currency,Notes")
        val currencyCode = currencyPreferences.currency.code
        for (plan in plans) {
            val convertedMonthly = currencyPreferences.convert(plan.monthlyAmount)
            val status = if (plan.isCompleted) "COMPLETED" else "ACTIVE"
            builder.append(csvField(plan.name))
                .append(',')
                .append(csvField(plan.lender))
                .append(',')
                .append(csvField(convertedMonthly.stripTrailingZeros().toPlainString()))
                .append(',')
                .append(plan.totalInstallments)
                .append(',')
                .append(plan.paidInstallments)
                .append(',')
                .append(plan.remainingInstallments)
                .append(',')
                .append(csvField(plan.nextDueDate))
                .append(',')
                .append(csvField(status))
                .append(',')
                .append(csvField(currencyCode))
                .append(',')
                .append(csvField(plan.notes))
                .append('\n')
        }
        return builder.toString()
    }

    fun buildReportSummary(
        transactions: List<ImportedTransaction>,
        plans: List<EmiPlan>,
    ): FinVaultReportSummary {
        val income = transactions
            .filter { it.type == ImportedTransactionType.CREDIT }
            .fold(BigDecimal.ZERO) { acc, tx -> acc + tx.amount }
        val expense = transactions
            .filter { it.type == ImportedTransactionType.DEBIT }
            .fold(BigDecimal.ZERO) { acc, tx -> acc + tx.amount }
        val activePlans = plans.filterNot { it.isCompleted }
        val totalMonthlyEmi = activePlans.fold(BigDecimal.ZERO) { acc, plan -> acc + plan.monthlyAmount }
        return FinVaultReportSummary(
            totalIncome = income,
            totalExpense = expense,
            netMovement = income - expense,
            transactionCount = transactions.size,
            activeEmiCount = activePlans.size,
            totalMonthlyEmi = totalMonthlyEmi,
        )
    }

    internal fun csvField(value: String): String {
        val sanitized = value.replace("\r", " ").replace("\n", " ")
        val needsQuoting = sanitized.contains(',') || sanitized.contains('"')
        return if (needsQuoting) {
            "\"${sanitized.replace("\"", "\"\"")}\""
        } else {
            sanitized
        }
    }
}

@Singleton
class FinVaultPdfReportWriter @Inject constructor() {
    fun writeReport(
        outputStream: OutputStream,
        transactions: List<ImportedTransaction>,
        plans: List<EmiPlan>,
        currencyPreferences: CurrencyPreferences,
    ) {
        val document = PdfDocument()
        try {
            val summary = FinVaultDataExporter.buildReportSummary(transactions, plans)
            val generatedAt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ENGLISH).format(Date())

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(20, 32, 56)
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(20, 32, 56)
                textSize = 12f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(42, 48, 60)
                textSize = 9.5f
            }
            val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(100, 112, 130)
                textSize = 9f
            }
            val linePaint = Paint().apply {
                color = Color.rgb(218, 224, 232)
                strokeWidth = 0.8f
            }
            val creditPaint = Paint(bodyPaint).apply {
                color = Color.rgb(16, 128, 72)
                textAlign = Paint.Align.RIGHT
            }
            val debitPaint = Paint(bodyPaint).apply {
                color = Color.rgb(185, 45, 45)
                textAlign = Paint.Align.RIGHT
            }
            val rightHeaderPaint = Paint(sectionPaint).apply {
                textSize = 9.5f
                textAlign = Paint.Align.RIGHT
            }

            var pageNumber = 1
            var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            var canvas = page.canvas
            var y = MARGIN_TOP

            fun ensureSpace(requiredHeight: Float) {
                if (y + requiredHeight > PAGE_HEIGHT - MARGIN_BOTTOM) {
                    document.finishPage(page)
                    pageNumber++
                    page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                    canvas = page.canvas
                    y = MARGIN_TOP
                    canvas.drawText("FinVault Financial Report (Page $pageNumber)", MARGIN_LEFT, y, mutedPaint)
                    y += 18f
                    canvas.drawLine(MARGIN_LEFT, y, PAGE_WIDTH - MARGIN_RIGHT, y, linePaint)
                    y += 14f
                }
            }

            canvas.drawText("FinVault Financial Report", MARGIN_LEFT, y, titlePaint)
            y += 16f
            canvas.drawText(
                "Generated $generatedAt  |  Currency: ${currencyPreferences.currency.code}",
                MARGIN_LEFT,
                y,
                mutedPaint,
            )
            y += 16f
            canvas.drawLine(MARGIN_LEFT, y, PAGE_WIDTH - MARGIN_RIGHT, y, linePaint)
            y += 18f

            canvas.drawText("Summary", MARGIN_LEFT, y, sectionPaint)
            y += 16f
            canvas.drawText(
                "Total Spent: ${CurrencyFormatter.format(summary.totalExpense, currencyPreferences)}",
                MARGIN_LEFT,
                y,
                bodyPaint,
            )
            canvas.drawText(
                "Total Received: ${CurrencyFormatter.format(summary.totalIncome, currencyPreferences)}",
                MARGIN_LEFT + 200f,
                y,
                bodyPaint,
            )
            y += 14f
            canvas.drawText(
                "Net Movement: ${CurrencyFormatter.formatSigned(summary.netMovement, currencyPreferences)}",
                MARGIN_LEFT,
                y,
                bodyPaint,
            )
            canvas.drawText(
                "Entries: ${summary.transactionCount}  |  Active EMIs: ${summary.activeEmiCount}",
                MARGIN_LEFT + 200f,
                y,
                bodyPaint,
            )
            y += 14f
            if (summary.activeEmiCount > 0) {
                canvas.drawText(
                    "Monthly EMI Commitment: ${CurrencyFormatter.format(summary.totalMonthlyEmi, currencyPreferences)}",
                    MARGIN_LEFT,
                    y,
                    bodyPaint,
                )
                y += 14f
            }
            y += 8f
            canvas.drawLine(MARGIN_LEFT, y, PAGE_WIDTH - MARGIN_RIGHT, y, linePaint)
            y += 18f

            if (transactions.isNotEmpty()) {
                canvas.drawText("Entries (${transactions.size})", MARGIN_LEFT, y, sectionPaint)
                y += 16f
                val headerPaint = Paint(sectionPaint).apply { textSize = 9.5f }
                canvas.drawText("Date", COL_DATE, y, headerPaint)
                canvas.drawText("Description", COL_DESC, y, headerPaint)
                canvas.drawText("Category", COL_CATEGORY, y, headerPaint)
                canvas.drawText("Amount", COL_AMOUNT, y, rightHeaderPaint)
                y += 6f
                canvas.drawLine(MARGIN_LEFT, y, PAGE_WIDTH - MARGIN_RIGHT, y, linePaint)
                y += 14f

                val sorted = transactions.sortedByDescending { it.date }
                for (tx in sorted) {
                    ensureSpace(ROW_HEIGHT)
                    val cleanDesc = TransactionDescriptionCleaner.clean(tx.description).take(34)
                    val category = TransactionCategorizer.categorize(tx).take(22)
                    val formattedAmount = CurrencyFormatter.format(tx.amount, currencyPreferences)
                    val amountText = if (tx.type == ImportedTransactionType.CREDIT) {
                        "+$formattedAmount"
                    } else {
                        "-$formattedAmount"
                    }
                    canvas.drawText(tx.date, COL_DATE, y, bodyPaint)
                    canvas.drawText(cleanDesc, COL_DESC, y, bodyPaint)
                    canvas.drawText(category, COL_CATEGORY, y, mutedPaint)
                    canvas.drawText(
                        amountText,
                        COL_AMOUNT,
                        y,
                        if (tx.type == ImportedTransactionType.CREDIT) creditPaint else debitPaint,
                    )
                    y += ROW_HEIGHT
                }
                y += 10f
            }

            if (plans.isNotEmpty()) {
                ensureSpace(50f)
                canvas.drawLine(MARGIN_LEFT, y, PAGE_WIDTH - MARGIN_RIGHT, y, linePaint)
                y += 18f
                canvas.drawText("EMI Plans (${plans.size})", MARGIN_LEFT, y, sectionPaint)
                y += 16f
                val headerPaint = Paint(sectionPaint).apply { textSize = 9.5f }
                canvas.drawText("Loan", COL_DATE, y, headerPaint)
                canvas.drawText("Lender", COL_DESC, y, headerPaint)
                canvas.drawText("Progress", COL_CATEGORY, y, headerPaint)
                canvas.drawText("Monthly", COL_AMOUNT, y, rightHeaderPaint)
                y += 6f
                canvas.drawLine(MARGIN_LEFT, y, PAGE_WIDTH - MARGIN_RIGHT, y, linePaint)
                y += 14f
                for ([_, name, lender, monthlyAmount, totalInstallments, paidInstallments] in plans) {
                    ensureSpace(ROW_HEIGHT)
                    canvas.drawText(name.take(20), COL_DATE, y, bodyPaint)
                    canvas.drawText(lender.take(28), COL_DESC, y, bodyPaint)
                    canvas.drawText(
                        "$paidInstallments/$totalInstallments",
                        COL_CATEGORY,
                        y,
                        mutedPaint,
                    )
                    canvas.drawText(
                        CurrencyFormatter.format(monthlyAmount, currencyPreferences),
                        COL_AMOUNT,
                        y,
                        debitPaint,
                    )
                    y += ROW_HEIGHT
                }
            }

            document.finishPage(page)
            document.writeTo(outputStream)
        } finally {
            document.close()
        }
    }

    private companion object {
        const val PAGE_WIDTH = 595
        const val PAGE_HEIGHT = 842
        const val MARGIN_LEFT = 36f
        const val MARGIN_RIGHT = 36f
        const val MARGIN_TOP = 44f
        const val MARGIN_BOTTOM = 44f
        const val ROW_HEIGHT = 15f
        const val COL_DATE = 36f
        const val COL_DESC = 112f
        const val COL_CATEGORY = 310f
        const val COL_AMOUNT = 559f
    }
}
