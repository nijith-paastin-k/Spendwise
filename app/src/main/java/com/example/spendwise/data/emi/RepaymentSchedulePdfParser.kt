package com.example.spendwise.data.emi

import android.content.Context
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.core.graphics.createBitmap
import com.example.spendwise.core.logging.AppLog
import com.example.spendwise.domain.emi.EmiPaidSuggestionSource
import com.example.spendwise.domain.emi.EmiScheduleCalculations
import com.example.spendwise.domain.emi.EmiScheduleDetails
import com.example.spendwise.domain.emi.EmiScheduleImportException
import com.example.spendwise.domain.emi.EmiScheduleImportFailure
import com.example.spendwise.domain.emi.EmiScheduleInstallment
import java.math.BigDecimal
import java.math.RoundingMode
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.text.PDFTextStripper
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RepaymentSchedulePdfParser @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val pdfBoxInitialized = AtomicBoolean(false)

    fun parse(bytes: ByteArray, password: String? = null): EmiScheduleDetails {
        if (pdfBoxInitialized.compareAndSet(false, true)) {
            PDFBoxResourceLoader.init(context.applicationContext)
        }

        val document = try {
            PDDocument.load(bytes, password.orEmpty())
        } catch (exception: InvalidPasswordException) {
            AppLog.e(TAG, "parse :: PDF is password-protected", exception)
            throw EmiScheduleImportException(
                EmiScheduleImportFailure.PASSWORD_PROTECTED,
                exception,
            )
        } catch (exception: IOException) {
            AppLog.e(TAG, "parse :: PDDocument.load failed", exception)
            throw EmiScheduleImportException(EmiScheduleImportFailure.UNSUPPORTED_PDF, exception)
        }

        val extracted = try {
            document.use { pdf ->
                val pages = pdf.numberOfPages
                if (pages < 1) {
                    throw EmiScheduleImportException(EmiScheduleImportFailure.UNSUPPORTED_PDF)
                }
                val encrypted = pdf.isEncrypted
                val maxEndPage = minOf(pages, MAX_PAGES)
                val sortedText = PDFTextStripper().apply {
                    sortByPosition = true
                    endPage = maxEndPage
                }.getText(pdf)
                val sortedDetails = EmiScheduleTextParser.parse(sortedText)
                val combinedTextDetails = if (sortedDetails.canSkipOcr()) {
                    sortedDetails
                } else {
                    val streamOrderText = PDFTextStripper().apply {
                        sortByPosition = false
                        endPage = maxEndPage
                    }.getText(pdf)
                    val streamDetails = EmiScheduleTextParser.parse(streamOrderText)
                    mergeMissingFields(sortedDetails, streamDetails)
                }
                AppLog.d(
                    TAG,
                    "parse :: PDF text extracted: pages=$pages encrypted=$encrypted textLen=${sortedText.length} matched=${combinedTextDetails.matchedFieldSummary()} canSkipOcr=${combinedTextDetails.canSkipOcr()}",
                )
                val pdfBytesForOcr = if (combinedTextDetails.canSkipOcr() || !encrypted) {
                    bytes
                } else {
                    try {
                        ByteArrayOutputStream().use { output ->
                            pdf.isAllSecurityToBeRemoved = true
                            pdf.save(output)
                            output.toByteArray()
                        }
                    } catch (exception: Exception) {
                        AppLog.e(
                            TAG,
                            "parse :: Unable to strip PDF security for OCR fallback",
                            exception,
                        )
                        null
                    }
                }
                ExtractedPdfData(combinedTextDetails, pdfBytesForOcr, encrypted, pages)
            }
        } catch (exception: EmiScheduleImportException) {
            throw exception
        } catch (exception: IOException) {
            AppLog.e(TAG, "parse :: PDFTextStripper failed", exception)
            throw EmiScheduleImportException(EmiScheduleImportFailure.UNSUPPORTED_PDF, exception)
        }

        val textDetails = extracted.details
        val ocrBytes = extracted.ocrBytes
        val details = if (textDetails.canSkipOcr() || (ocrBytes == null)) {
            textDetails
        } else {
            try {
                val ocrDetails = readWithOcr(ocrBytes)
                AppLog.d(
                    TAG,
                    "parse :: OCR parsed: pages=${extracted.pageCount} encrypted=${extracted.isEncrypted} matched=${ocrDetails.matchedFieldSummary()}",
                )
                mergeMissingFields(textDetails, ocrDetails)
            } catch (exception: Exception) {
                AppLog.e(
                    TAG,
                    "parse :: OCR fallback failed, keeping text details",
                    exception,
                )
                textDetails
            }
        }
        AppLog.d(
            TAG,
            "parse :: Final parsed fields: matched=${details.matchedFieldSummary()} hasRepaymentDetails=${details.hasRepaymentDetails()}",
        )
        if (!details.hasRepaymentDetails()) {
            throw EmiScheduleImportException(EmiScheduleImportFailure.UNSUPPORTED_PDF)
        }
        return details
    }

    fun parseTextOnly(bytes: ByteArray): EmiScheduleDetails? {
        if (pdfBoxInitialized.compareAndSet(false, true)) {
            PDFBoxResourceLoader.init(context.applicationContext)
        }
        val document = try {
            PDDocument.load(bytes, "")
        } catch (passwordException: InvalidPasswordException) {
            AppLog.e(TAG, "parseTextOnly :: PDF requires a password", passwordException)
            return null
        } catch (ioException: IOException) {
            AppLog.e(TAG, "parseTextOnly :: PDDocument.load failed", ioException)
            return null
        }
        return try {
            document.use { pdf ->
                val pages = pdf.numberOfPages
                if (pages < 1) return null
                val maxEndPage = minOf(pages, MAX_PAGES)
                val sortedText = PDFTextStripper().apply {
                    sortByPosition = true
                    endPage = maxEndPage
                }.getText(pdf)
                val sortedDetails = EmiScheduleTextParser.parse(sortedText)
                val combined = if (sortedDetails.scheduleInstallments.any(EmiScheduleInstallment::hasFullBreakdown)) {
                    sortedDetails
                } else {
                    val streamText = PDFTextStripper().apply {
                        sortByPosition = false
                        endPage = maxEndPage
                    }.getText(pdf)
                    val streamDetails = EmiScheduleTextParser.parse(streamText)
                    mergeMissingFields(sortedDetails, streamDetails)
                }
                combined.takeIf { it.hasRepaymentDetails() }
            }
        } catch (ioException: IOException) {
            AppLog.e(TAG, "parseTextOnly :: PDFTextStripper failed", ioException)
            null
        }
    }

    private class ExtractedPdfData(
        val details: EmiScheduleDetails,
        val ocrBytes: ByteArray?,
        val isEncrypted: Boolean,
        val pageCount: Int,
    )

    private fun readWithOcr(bytes: ByteArray): EmiScheduleDetails {
        val temporaryFile = File.createTempFile("emi_schedule_", ".pdf", context.cacheDir)
        var descriptor: ParcelFileDescriptor? = null
        try {
            temporaryFile.writeBytes(bytes)
            val extractedText = buildString {
                descriptor = ParcelFileDescriptor.open(
                    temporaryFile,
                    ParcelFileDescriptor.MODE_READ_ONLY,
                )
                PdfRenderer(descriptor).use { renderer ->
                    descriptor = null
                    TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).use { recognizer ->
                        for (pageIndex in 0 until minOf(renderer.pageCount, MAX_PAGES)) {
                            renderer.openPage(pageIndex).use { page ->
                                val scale = minOf(
                                    OCR_SCALE,
                                    MAX_OCR_DIMENSION.toFloat() / maxOf(page.width, page.height),
                                )
                                val bitmap = createBitmap(
                                    (page.width * scale).toInt().coerceAtLeast(1),
                                    (page.height * scale).toInt().coerceAtLeast(1),
                                )
                                try {
                                    bitmap.eraseColor(Color.WHITE)
                                    page.render(
                                        bitmap,
                                        null,
                                        null,
                                        PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY,
                                    )
                                    append(
                                        Tasks.await(
                                            recognizer.process(InputImage.fromBitmap(bitmap, 0)),
                                        ).text,
                                    )
                                    append('\n')
                                } finally {
                                    bitmap.recycle()
                                }
                            }
                        }
                    }
                }
            }
            AppLog.d(TAG, "readWithOcr :: OCR extracted textLen=${extractedText.length}")
            return EmiScheduleTextParser.parse(extractedText)
        } catch (exception: EmiScheduleImportException) {
            throw exception
        } catch (exception: Exception) {
            AppLog.e(TAG, "readWithOcr :: OCR processing failed", exception)
            throw EmiScheduleImportException(EmiScheduleImportFailure.UNSUPPORTED_PDF, exception)
        } finally {
            try {
                descriptor?.close()
            } catch (closeException: IOException) {
                AppLog.e(TAG, "readWithOcr :: Failed to close PDF descriptor", closeException)
            }
            temporaryFile.delete()
        }
    }

    private fun mergeMissingFields(
        primary: EmiScheduleDetails,
        secondary: EmiScheduleDetails,
    ): EmiScheduleDetails {
        val usePrimarySuggestion =
            (suggestionRank(primary.suggestedPaidSource) >=
                suggestionRank(secondary.suggestedPaidSource)) &&
                primary.suggestedPaidInstallments.isNotBlank()
        return EmiScheduleDetails(
            name = primary.name.ifBlank { secondary.name },
            emiType = primary.emiType.ifBlank { secondary.emiType },
            totalLoanAmount = primary.totalLoanAmount.ifBlank { secondary.totalLoanAmount },
            currentOutstanding = primary.currentOutstanding.ifBlank { secondary.currentOutstanding },
            monthlyAmount = primary.monthlyAmount.ifBlank { secondary.monthlyAmount },
            interestRatePerMonth = primary.interestRatePerMonth.ifBlank {
                secondary.interestRatePerMonth
            },
            interestRatePerAnnum = primary.interestRatePerAnnum.ifBlank {
                secondary.interestRatePerAnnum
            },
            totalInstallments = primary.totalInstallments.ifBlank { secondary.totalInstallments },
            paidInstallments = primary.paidInstallments.ifBlank { secondary.paidInstallments },
            startedDate = primary.startedDate.ifBlank { secondary.startedDate },
            suggestedPaidInstallments = if (usePrimarySuggestion) {
                primary.suggestedPaidInstallments
            } else {
                secondary.suggestedPaidInstallments.ifBlank { primary.suggestedPaidInstallments }
            },
            suggestedPaidSource = if (usePrimarySuggestion) {
                primary.suggestedPaidSource
            } else {
                secondary.suggestedPaidSource.takeIf { it != EmiPaidSuggestionSource.NONE }
                    ?: primary.suggestedPaidSource
            },
            scheduleRowsDetected = maxOf(primary.scheduleRowsDetected, secondary.scheduleRowsDetected),
            scheduleInstallments = selectBestSchedule(
                primary.scheduleInstallments,
                secondary.scheduleInstallments,
            ),
        )
    }

    private fun selectBestSchedule(
        primary: List<EmiScheduleInstallment>,
        secondary: List<EmiScheduleInstallment>,
    ): List<EmiScheduleInstallment> {
        val primaryScore = scheduleCompletenessScore(primary)
        val secondaryScore = scheduleCompletenessScore(secondary)
        return if (primaryScore >= secondaryScore) primary else secondary
    }

    private fun scheduleCompletenessScore(rows: List<EmiScheduleInstallment>): Int {
        if (rows.isEmpty()) return 0
        val breakdownCount = rows.count(EmiScheduleInstallment::hasFullBreakdown)
        val balanceCount = rows.count { it.remainingBalance != null }
        val paymentCount = rows.count { it.payment != null }
        return breakdownCount * 10000 + rows.size * 100 + balanceCount * 2 + paymentCount
    }

    private fun suggestionRank(source: EmiPaidSuggestionSource): Int = when (source) {
        EmiPaidSuggestionSource.SCHEDULE_OUTSTANDING_MATCH -> 4
        EmiPaidSuggestionSource.OUTSTANDING_FORMULA -> 3
        EmiPaidSuggestionSource.SCHEDULE_DATE_MATCH -> 2
        EmiPaidSuggestionSource.DUE_DATE_ESTIMATE -> 1
        EmiPaidSuggestionSource.NONE -> 0
    }

    private fun EmiScheduleDetails.hasRepaymentDetails(): Boolean =
        listOf(totalLoanAmount, currentOutstanding, monthlyAmount, totalInstallments)
            .count(String::isNotBlank) >= MINIMUM_REPAYMENT_FIELDS

    private fun EmiScheduleDetails.canSkipOcr(): Boolean =
        monthlyAmount.isNotBlank() &&
            (totalLoanAmount.isNotBlank() || totalInstallments.isNotBlank()) &&
            suggestedPaidSource == EmiPaidSuggestionSource.SCHEDULE_OUTSTANDING_MATCH &&
            scheduleInstallments.any(EmiScheduleInstallment::hasFullBreakdown)

    private fun EmiScheduleDetails.matchedFieldSummary(): String = buildList {
        if (name.isNotBlank()) add("name")
        if (emiType.isNotBlank()) add("emiType")
        if (totalLoanAmount.isNotBlank()) add("totalLoanAmount")
        if (currentOutstanding.isNotBlank()) add("currentOutstanding")
        if (monthlyAmount.isNotBlank()) add("monthlyAmount")
        if (interestRatePerMonth.isNotBlank()) add("interestRatePerMonth")
        if (interestRatePerAnnum.isNotBlank()) add("interestRatePerAnnum")
        if (totalInstallments.isNotBlank()) add("totalInstallments")
        if (paidInstallments.isNotBlank()) add("paidInstallments")
        if (startedDate.isNotBlank()) add("startedDate")
        if (scheduleRowsDetected > 0) add("scheduleRows=$scheduleRowsDetected")
        if (suggestedPaidSource != EmiPaidSuggestionSource.NONE) {
            add("suggestedPaid=$suggestedPaidSource")
        }
    }.joinToString(",").ifEmpty { "none" }

    private companion object {
        const val TAG = "EMI PDF PARSER"
        const val MAX_PAGES = 20
        const val MAX_OCR_DIMENSION = 2200
        const val OCR_SCALE = 2f
        const val MINIMUM_REPAYMENT_FIELDS = 2
    }
}

internal object EmiScheduleTextParser {
    private enum class ScheduleColumnRole {
        OPENING_BALANCE,
        CLOSING_BALANCE,
        PRINCIPAL,
        INTEREST,
        PAYMENT,
    }

    private data class RawScheduleRow(
        val lineIndex: Int,
        val installmentNumber: Int,
        val billingDate: String,
        val amounts: List<BigDecimal>,
        val isPaid: Boolean?,
    )

    private class PaidSuggestion(
        val installments: String,
        val source: EmiPaidSuggestionSource,
    )

    fun parse(
        text: String,
        todayDate: String = EmiScheduleCalculations.todayIsoDate(),
    ): EmiScheduleDetails {
        val lines = text.replace('\u00A0', ' ').lines()
        val emiType = findValue(
            lines,
            """(?:loan|facility|product) type""",
        )
        val values = listOf(
            findLoanName(lines, emiType),
            emiType,
            findNumber(
                lines,
                """(?:total loan amount|sanctioned (?:loan )?amount|loan amount|principal amount|amount financed|amount)""",
            ),
            findNumber(lines, """(?:current outstanding|outstanding balance|current balance)"""),
            findNumber(
                lines,
                """(?:monthly emi|emi amount|emi|monthly installment|monthly instalment|installment amount|instalment amount|epi)""",
            ),
            findInterestRate(lines, monthly = true),
            findInterestRate(lines, monthly = false),
            findTenure(lines),
            findNumber(
                lines,
                """(?:$EMI_OR_EMIS completed|$EMI_OR_EMIS paid|installments completed|instalments completed|installments paid|instalments paid)""",
            ),
            findMonthYear(lines),
            findNumber(
                lines,
                """(?:$EMI_OR_EMIS pending|installments remaining|instalments remaining|remaining installments|remaining instalments)""",
            ),
        )
        var totalInstallments = values[7]
        var paidInstallments = values[8]
        val pendingInstallments = values[10]
        if (totalInstallments.isBlank() && paidInstallments.isNotBlank() && pendingInstallments.isNotBlank()) {
            val paid = paidInstallments.toIntOrNull()
            val pending = pendingInstallments.toIntOrNull()
            if (paid != null && pending != null) {
                totalInstallments = (paid + pending).toString()
            }
        }
        if (totalInstallments.isNotBlank() && paidInstallments.isBlank() && pendingInstallments.isNotBlank()) {
            val total = totalInstallments.toIntOrNull()
            val pending = pendingInstallments.toIntOrNull()
            if (total != null && pending != null) {
                paidInstallments = (total - pending).coerceAtLeast(0).toString()
            }
        }

        val scheduleRows = findScheduleRows(lines)
        val totalInt = totalInstallments.toIntOrNull()
            ?: scheduleRows.maxOfOrNull(EmiScheduleInstallment::number)
            ?: 0
        if (totalInstallments.isBlank() && totalInt > 0) {
            totalInstallments = totalInt.toString()
        }
        val suggestion = detectPaidSuggestion(
            totalLoanAmount = values[2],
            currentOutstanding = values[3],
            monthlyAmount = values[4],
            monthlyInterestRate = values[5],
            annualInterestRate = values[6],
            startedDate = values[9],
            totalInstallments = totalInt,
            scheduleRows = scheduleRows,
            todayDate = todayDate,
        )

        return EmiScheduleDetails(
            name = values[0],
            emiType = values[1],
            totalLoanAmount = values[2],
            currentOutstanding = values[3],
            monthlyAmount = values[4],
            interestRatePerMonth = values[5],
            interestRatePerAnnum = values[6],
            totalInstallments = totalInstallments,
            paidInstallments = paidInstallments,
            startedDate = values[9],
            suggestedPaidInstallments = suggestion.installments,
            suggestedPaidSource = suggestion.source,
            scheduleRowsDetected = scheduleRows.size,
            scheduleInstallments = scheduleRows,
        )
    }

    private fun detectPaidSuggestion(
        totalLoanAmount: String,
        currentOutstanding: String,
        monthlyAmount: String,
        monthlyInterestRate: String,
        annualInterestRate: String,
        startedDate: String,
        totalInstallments: Int,
        scheduleRows: List<EmiScheduleInstallment>,
        todayDate: String,
    ): PaidSuggestion {
        val outstandingValue = currentOutstanding.toBigDecimalOrNull()
        if (outstandingValue != null && scheduleRows.isNotEmpty()) {
            val matchedRow = scheduleRows.firstOrNull { row ->
                row.remainingBalance != null &&
                    (row.remainingBalance.subtract(outstandingValue)).abs() <= OUTSTANDING_TOLERANCE
            }
            matchedRow?.let {
                return PaidSuggestion(
                    it.number.toString(),
                    EmiPaidSuggestionSource.SCHEDULE_OUTSTANDING_MATCH,
                )
            }
        }
        val loanValue = totalLoanAmount.toBigDecimalOrNull()
        val emiValue = monthlyAmount.toBigDecimalOrNull()
        if (outstandingValue != null && loanValue != null && emiValue != null && totalInstallments > 0) {
            val calculated = EmiScheduleCalculations.estimateCompletedFromOutstanding(
                totalLoanAmount = loanValue,
                currentOutstanding = outstandingValue,
                monthlyAmount = emiValue,
                monthlyInterestRatePercent = monthlyInterestRate.toBigDecimalOrNull() ?: BigDecimal.ZERO,
                annualInterestRatePercent = annualInterestRate.toBigDecimalOrNull() ?: BigDecimal.ZERO,
                totalInstallments = totalInstallments,
            )
            if (calculated != null && calculated > 0) {
                return PaidSuggestion(
                    calculated.toString(),
                    EmiPaidSuggestionSource.OUTSTANDING_FORMULA,
                )
            }
        }
        if (scheduleRows.any { it.isPaid == true }) {
            val paidCount = scheduleRows.count { it.isPaid == true }
            val clamped = if (totalInstallments > 0) paidCount.coerceAtMost(totalInstallments) else paidCount
            if (clamped > 0) {
                return PaidSuggestion(
                    clamped.toString(),
                    EmiPaidSuggestionSource.SCHEDULE_OUTSTANDING_MATCH,
                )
            }
        }
        if (scheduleRows.isNotEmpty() && EmiScheduleCalculations.isValidDate(todayDate)) {
            val passedCount = scheduleRows.count { it.dueDate <= todayDate }
            if (passedCount > 0) {
                val clamped = if (totalInstallments > 0) passedCount.coerceAtMost(totalInstallments) else passedCount
                return PaidSuggestion(
                    clamped.toString(),
                    EmiPaidSuggestionSource.SCHEDULE_DATE_MATCH,
                )
            }
        }
        if (totalInstallments > 0 && EmiScheduleCalculations.isValidDate(startedDate)) {
            val estimatedDue = EmiScheduleCalculations.estimateDueInstallments(
                firstDueDate = startedDate,
                totalInstallments = totalInstallments,
                asOfDate = todayDate,
            )
            if (estimatedDue > 0) {
                return PaidSuggestion(
                    estimatedDue.toString(),
                    EmiPaidSuggestionSource.DUE_DATE_ESTIMATE,
                )
            }
        }
        return PaidSuggestion("", EmiPaidSuggestionSource.NONE)
    }

    private fun findScheduleRows(lines: List<String>): List<EmiScheduleInstallment> {
        val rawRowsByNumber = LinkedHashMap<Int, RawScheduleRow>()
        lines.forEachIndexed { index, rawLine ->
            val parsed = parseRawScheduleRow(index, rawLine) ?: return@forEachIndexed
            rawRowsByNumber.putIfAbsent(parsed.installmentNumber, parsed)
        }
        val rawRows = rawRowsByNumber.values.sortedBy(RawScheduleRow::installmentNumber)
        if (rawRows.isEmpty()) return emptyList()

        val dominantColumnCount = rawRows
            .groupingBy { it.amounts.size }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key ?: return emptyList()
        val consistentRows = rawRows.filter { it.amounts.size == dominantColumnCount }
        val firstLineIndex = consistentRows.minOf(RawScheduleRow::lineIndex)

        val headerRoles = detectHeaderColumnRoles(lines, firstLineIndex, dominantColumnCount)
            ?.takeIf { isMappingConsistent(consistentRows, it) }
        val columnRoles = headerRoles ?: inferColumnRoles(consistentRows, dominantColumnCount)

        return consistentRows.map { row ->
            var payment: BigDecimal? = null
            var principal: BigDecimal? = null
            var interest: BigDecimal? = null
            var closingBalance: BigDecimal? = null
            columnRoles.forEachIndexed { colIndex, role ->
                val value = row.amounts.getOrNull(colIndex) ?: return@forEachIndexed
                when (role) {
                    ScheduleColumnRole.PAYMENT -> payment = value
                    ScheduleColumnRole.PRINCIPAL -> principal = value
                    ScheduleColumnRole.INTEREST -> interest = value
                    ScheduleColumnRole.CLOSING_BALANCE -> closingBalance = value
                    ScheduleColumnRole.OPENING_BALANCE -> Unit
                    null -> Unit
                }
            }
            EmiScheduleInstallment(
                number = row.installmentNumber,
                dueDate = row.billingDate,
                payment = payment?.setScale(2, RoundingMode.HALF_UP),
                principal = principal?.setScale(2, RoundingMode.HALF_UP),
                interest = interest?.setScale(2, RoundingMode.HALF_UP),
                remainingBalance = closingBalance?.setScale(2, RoundingMode.HALF_UP),
                isPaid = row.isPaid,
            )
        }
    }

    private fun parseRawScheduleRow(lineIndex: Int, rawLine: String): RawScheduleRow? {
        val line = rawLine.trim()
        val prefixMatch = SCHEDULE_ROW_PREFIX_PATTERN.matchEntire(line) ?: return null
        val number = prefixMatch.groupValues[1].toIntOrNull() ?: return null
        if (number !in 1..MAX_INSTALLMENTS) return null
        val date = findDate(prefixMatch.groupValues[2])
        if (date.isBlank()) return null

        var remainder = prefixMatch.groupValues[3].trim()
        val amounts = mutableListOf<BigDecimal>()
        while (remainder.isNotEmpty() && amounts.size < MAX_SCHEDULE_COLUMNS) {
            val tokenMatch = SCHEDULE_AMOUNT_TOKEN_PATTERN.find(remainder) ?: break
            val rawValue = tokenMatch.groupValues[1].replace(",", "")
            val parsedAmount = rawValue.toBigDecimalOrNull() ?: return null
            amounts.add(parsedAmount)
            remainder = remainder.substring(tokenMatch.range.last + 1).trimStart()
        }
        if (amounts.isEmpty()) return null
        val isPaid = if (remainder.isEmpty()) {
            null
        } else {
            val statusMatch = SCHEDULE_STATUS_TOKEN_PATTERN.matchEntire(remainder) ?: return null
            val statusText = statusMatch.groupValues[1].lowercase(Locale.ROOT)
            when (statusText) {
                in PAID_STATUS_KEYWORDS -> true
                in UNPAID_STATUS_KEYWORDS -> false
                else -> null
            }
        }
        return RawScheduleRow(
            lineIndex = lineIndex,
            installmentNumber = number,
            billingDate = date,
            amounts = amounts,
            isPaid = isPaid,
        )
    }

    private fun detectHeaderColumnRoles(
        lines: List<String>,
        firstRowLineIndex: Int,
        expectedCount: Int,
    ): List<ScheduleColumnRole?>? {
        val start = (firstRowLineIndex - HEADER_LOOKBACK_LINES).coerceAtLeast(0)
        val headerLines = lines.subList(start, firstRowLineIndex)
            .map(String::trim)
            .filter(String::isNotEmpty)
        if (headerLines.isEmpty()) return null

        for (line in headerLines.asReversed()) {
            val multiLineRoles = extractInlineHeaderRoles(line)
            if (multiLineRoles.size == expectedCount) {
                return multiLineRoles
            }
        }

        val stackedRoles = mutableListOf<ScheduleColumnRole>()
        for (line in headerLines) {
            val lower = line.lowercase(Locale.ROOT)
            if (lower.contains("details")) continue
            val role = classifyHeaderCell(lower)
            if (role != null) {
                stackedRoles.add(role)
            }
        }
        return stackedRoles.takeLast(expectedCount).takeIf { it.size == expectedCount }
    }

    private fun extractInlineHeaderRoles(line: String): List<ScheduleColumnRole> {
        val lower = line.lowercase(Locale.ROOT)
        if (lower.contains("details")) return emptyList()
        val roles = mutableListOf<ScheduleColumnRole>()
        INLINE_HEADER_TOKEN_PATTERN.findAll(lower).forEach { match ->
            val token = match.value
            val role = when {
                token.contains("opening") || token.contains("begin") ->
                    ScheduleColumnRole.OPENING_BALANCE
                token.contains("closing") || token.contains("ending") ||
                    token.contains("outstanding") || token.contains("remaining") ||
                    token.contains("o/s") || token.contains("balance") ->
                    ScheduleColumnRole.CLOSING_BALANCE
                token.contains("principal") -> ScheduleColumnRole.PRINCIPAL
                token.contains("interest") || token.startsWith("int") ->
                    ScheduleColumnRole.INTEREST
                token.contains("instalment") || token.contains("installment") ||
                    token.contains("emi") || token.contains("epi") ||
                    token.contains("payment") || token.contains("total") ->
                    ScheduleColumnRole.PAYMENT
                else -> null
            }
            if (role != null) roles.add(role)
        }
        return roles
    }

    private fun classifyHeaderCell(lower: String): ScheduleColumnRole? {
        if (lower.length > 60) return null
        if (HEADER_SKIP_PATTERN.containsMatchIn(lower) &&
            !lower.contains("principal") &&
            !lower.contains("interest") &&
            !lower.contains("balance") &&
            !lower.contains("outstanding") &&
            !lower.contains("closing") &&
            !lower.contains("opening")
        ) {
            return null
        }
        return when {
            lower.contains("opening") && (lower.contains("balance") || lower.contains("principal") || lower.contains("bal")) ->
                ScheduleColumnRole.OPENING_BALANCE
            (lower.contains("closing") || lower.contains("ending") || lower.contains("outstanding") || lower.contains("remaining") || lower.contains("o/s")) &&
                (lower.contains("balance") || lower.contains("principal") || lower.contains("bal") || lower.contains("amt") || lower.contains("amount") || lower.contains("rupees") || lower.contains("rs")) ->
                ScheduleColumnRole.CLOSING_BALANCE
            lower.contains("outstanding") || lower.contains("closing") || lower.contains("balance") ->
                ScheduleColumnRole.CLOSING_BALANCE
            lower.contains("principal") -> ScheduleColumnRole.PRINCIPAL
            lower.contains("interest") || HEADER_INT_ABBR_PATTERN.containsMatchIn(lower) ->
                ScheduleColumnRole.INTEREST
            lower.contains("instalment") || lower.contains("installment") ||
                lower.contains("emi") || lower.contains("epi") ||
                lower.contains("payment") || lower.contains("repayment") ->
                if (HEADER_NO_OR_DATE_PATTERN.containsMatchIn(lower)) null else ScheduleColumnRole.PAYMENT
            else -> null
        }
    }

    private fun isMappingConsistent(
        rows: List<RawScheduleRow>,
        roles: List<ScheduleColumnRole?>,
    ): Boolean {
        val principalIdx = roles.indexOf(ScheduleColumnRole.PRINCIPAL)
        val interestIdx = roles.indexOf(ScheduleColumnRole.INTEREST)
        val paymentIdx = roles.indexOf(ScheduleColumnRole.PAYMENT)
        if (principalIdx >= 0 && interestIdx >= 0 && paymentIdx >= 0) {
            val matches = rows.count { row ->
                val principal = row.amounts[principalIdx]
                val interest = row.amounts[interestIdx]
                val payment = row.amounts[paymentIdx]
                principal.add(interest).subtract(payment).abs() <= ROW_SUM_TOLERANCE
            }
            if (matches * 2 < rows.size) return false
        }
        val closingIdx = roles.indexOf(ScheduleColumnRole.CLOSING_BALANCE)
        if (closingIdx >= 0 && principalIdx >= 0 && rows.size >= 2) {
            var validTransitions = 0
            var totalTransitions = 0
            for (index in 1 until rows.size) {
                val prev = rows[index - 1]
                val curr = rows[index]
                if (curr.installmentNumber != prev.installmentNumber + 1) continue
                totalTransitions++
                val diff = prev.amounts[closingIdx]
                    .subtract(curr.amounts[principalIdx])
                    .subtract(curr.amounts[closingIdx])
                    .abs()
                if (diff <= ROW_SUM_TOLERANCE) validTransitions++
            }
            if (totalTransitions > 0 && validTransitions * 2 < totalTransitions) {
                return false
            }
        }
        return true
    }

    private fun inferColumnRoles(
        rows: List<RawScheduleRow>,
        columnCount: Int,
    ): List<ScheduleColumnRole?> = when (columnCount) {
        5 -> inferFiveColumnRoles(rows)
        4 -> inferFourColumnRoles(rows)
        3 -> inferThreeColumnRoles(rows)
        2 -> inferTwoColumnRoles(rows)
        1 -> listOf(ScheduleColumnRole.CLOSING_BALANCE)
        else -> {
            val fourRoles = inferFourColumnRoles(
                rows.map { it.copy(amounts = it.amounts.take(4)) },
            )
            fourRoles + List(columnCount - 4) { null }
        }
    }

    private fun inferFiveColumnRoles(rows: List<RawScheduleRow>): List<ScheduleColumnRole?> {
        if (matchesSum(rows, first = 2, second = 3, sum = 1) &&
            matchesBalanceTransition(rows, balance = 4, principal = 2)
        ) {
            return listOf(
                ScheduleColumnRole.OPENING_BALANCE,
                ScheduleColumnRole.PAYMENT,
                ScheduleColumnRole.PRINCIPAL,
                ScheduleColumnRole.INTEREST,
                ScheduleColumnRole.CLOSING_BALANCE,
            )
        }
        if (matchesSum(rows, first = 1, second = 2, sum = 3) &&
            matchesBalanceTransition(rows, balance = 4, principal = 1)
        ) {
            return listOf(
                ScheduleColumnRole.OPENING_BALANCE,
                ScheduleColumnRole.PRINCIPAL,
                ScheduleColumnRole.INTEREST,
                ScheduleColumnRole.PAYMENT,
                ScheduleColumnRole.CLOSING_BALANCE,
            )
        }
        if (matchesSum(rows, first = 1, second = 2, sum = 0) &&
            matchesBalanceTransition(rows, balance = 4, principal = 1)
        ) {
            return listOf(
                ScheduleColumnRole.PAYMENT,
                ScheduleColumnRole.PRINCIPAL,
                ScheduleColumnRole.INTEREST,
                ScheduleColumnRole.OPENING_BALANCE,
                ScheduleColumnRole.CLOSING_BALANCE,
            )
        }
        return listOf(
            ScheduleColumnRole.OPENING_BALANCE,
            ScheduleColumnRole.PAYMENT,
            ScheduleColumnRole.PRINCIPAL,
            ScheduleColumnRole.INTEREST,
            ScheduleColumnRole.CLOSING_BALANCE,
        )
    }

    private fun inferFourColumnRoles(rows: List<RawScheduleRow>): List<ScheduleColumnRole?> {
        if (matchesSum(rows, first = 1, second = 2, sum = 3)) {
            return listOf(
                ScheduleColumnRole.CLOSING_BALANCE,
                ScheduleColumnRole.PRINCIPAL,
                ScheduleColumnRole.INTEREST,
                ScheduleColumnRole.PAYMENT,
            )
        }
        if (matchesSum(rows, first = 1, second = 2, sum = 0)) {
            return listOf(
                ScheduleColumnRole.PAYMENT,
                ScheduleColumnRole.PRINCIPAL,
                ScheduleColumnRole.INTEREST,
                ScheduleColumnRole.CLOSING_BALANCE,
            )
        }
        if (matchesSum(rows, first = 0, second = 1, sum = 2)) {
            return listOf(
                ScheduleColumnRole.PRINCIPAL,
                ScheduleColumnRole.INTEREST,
                ScheduleColumnRole.PAYMENT,
                ScheduleColumnRole.CLOSING_BALANCE,
            )
        }
        if (matchesBalanceTransition(rows, balance = 0, principal = 1)) {
            return listOf(
                ScheduleColumnRole.CLOSING_BALANCE,
                ScheduleColumnRole.PRINCIPAL,
                ScheduleColumnRole.INTEREST,
                ScheduleColumnRole.PAYMENT,
            )
        }
        if (matchesBalanceTransition(rows, balance = 3, principal = 1)) {
            return listOf(
                ScheduleColumnRole.PAYMENT,
                ScheduleColumnRole.PRINCIPAL,
                ScheduleColumnRole.INTEREST,
                ScheduleColumnRole.CLOSING_BALANCE,
            )
        }
        if (matchesBalanceTransition(rows, balance = 3, principal = 0)) {
            return listOf(
                ScheduleColumnRole.PRINCIPAL,
                ScheduleColumnRole.INTEREST,
                ScheduleColumnRole.PAYMENT,
                ScheduleColumnRole.CLOSING_BALANCE,
            )
        }
        if (isStrictlyDecreasing(rows, 3) && !isStrictlyDecreasing(rows, 0)) {
            return listOf(
                ScheduleColumnRole.PAYMENT,
                ScheduleColumnRole.PRINCIPAL,
                ScheduleColumnRole.INTEREST,
                ScheduleColumnRole.CLOSING_BALANCE,
            )
        }
        return listOf(
            ScheduleColumnRole.CLOSING_BALANCE,
            ScheduleColumnRole.PRINCIPAL,
            ScheduleColumnRole.INTEREST,
            ScheduleColumnRole.PAYMENT,
        )
    }

    private fun inferThreeColumnRoles(rows: List<RawScheduleRow>): List<ScheduleColumnRole?> {
        if (matchesSum(rows, first = 1, second = 2, sum = 0)) {
            return listOf(
                ScheduleColumnRole.PAYMENT,
                ScheduleColumnRole.PRINCIPAL,
                ScheduleColumnRole.INTEREST,
            )
        }
        if (matchesSum(rows, first = 0, second = 1, sum = 2)) {
            return listOf(
                ScheduleColumnRole.PRINCIPAL,
                ScheduleColumnRole.INTEREST,
                ScheduleColumnRole.PAYMENT,
            )
        }
        if (matchesBalanceTransition(rows, balance = 2, principal = 0)) {
            return listOf(
                ScheduleColumnRole.PRINCIPAL,
                ScheduleColumnRole.INTEREST,
                ScheduleColumnRole.CLOSING_BALANCE,
            )
        }
        if (matchesBalanceTransition(rows, balance = 0, principal = 1)) {
            return listOf(
                ScheduleColumnRole.CLOSING_BALANCE,
                ScheduleColumnRole.PRINCIPAL,
                ScheduleColumnRole.INTEREST,
            )
        }
        return listOf(
            ScheduleColumnRole.CLOSING_BALANCE,
            ScheduleColumnRole.PRINCIPAL,
            ScheduleColumnRole.INTEREST,
        )
    }

    private fun inferTwoColumnRoles(rows: List<RawScheduleRow>): List<ScheduleColumnRole?> =
        if (isStrictlyDecreasing(rows, 1) && !isStrictlyDecreasing(rows, 0)) {
            listOf(ScheduleColumnRole.PAYMENT, ScheduleColumnRole.CLOSING_BALANCE)
        } else {
            listOf(ScheduleColumnRole.CLOSING_BALANCE, ScheduleColumnRole.PAYMENT)
        }

    private fun matchesSum(
        rows: List<RawScheduleRow>,
        first: Int,
        second: Int,
        sum: Int,
    ): Boolean {
        val matches = rows.count { row ->
            val a = row.amounts[first]
            val b = row.amounts[second]
            val s = row.amounts[sum]
            s > BigDecimal.ZERO && a.add(b).subtract(s).abs() <= ROW_SUM_TOLERANCE
        }
        return matches > 0 && matches * 2 >= rows.size
    }

    private fun matchesBalanceTransition(
        rows: List<RawScheduleRow>,
        balance: Int,
        principal: Int,
    ): Boolean {
        if (rows.size < 2) return false
        var matches = 0
        var pairs = 0
        for (index in 1 until rows.size) {
            val prev = rows[index - 1]
            val curr = rows[index]
            if (curr.installmentNumber != prev.installmentNumber + 1) continue
            pairs++
            val expected = prev.amounts[balance].subtract(curr.amounts[principal])
            if (expected.subtract(curr.amounts[balance]).abs() <= ROW_SUM_TOLERANCE) {
                matches++
            }
        }
        return pairs > 0 && matches * 2 >= pairs
    }

    private fun isStrictlyDecreasing(rows: List<RawScheduleRow>, colIndex: Int): Boolean {
        if (rows.size < 2) return false
        var decreases = 0
        var pairs = 0
        for (index in 1 until rows.size) {
            pairs++
            if (rows[index].amounts[colIndex] < rows[index - 1].amounts[colIndex]) {
                decreases++
            }
        }
        return pairs > 0 && decreases * 2 >= pairs
    }

    private fun findLoanName(lines: List<String>, emiType: String): String {
        val subject = lines.firstNotNullOfOrNull { line ->
            SUBJECT_LABEL_PATTERN.find(line)?.groupValues?.get(1)?.trim()
                ?.takeIf { it.isNotBlank() && !isDisclaimerClause(it) }
        }.orEmpty()
        if (subject.isNotBlank()) {
            val accountIndex = subject.indexOf("account", ignoreCase = true)
            val cleaned = (if (accountIndex >= 0) subject.substring(0, accountIndex) else subject)
                .trim()
                .trimEnd(':', '-', ' ')
            if (cleaned.isNotBlank() && !isDisclaimerClause(cleaned)) {
                return cleaned
            }
        }
        return findValue(lines, """(?:borrower|customer|applicant|loan account) name""")
            .takeUnless(::isDisclaimerClause)
            .orEmpty()
            .ifBlank { emiType }
    }

    private fun isDisclaimerClause(value: String): Boolean {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return false
        val lower = trimmed.lowercase(Locale.ROOT)
        return (trimmed.first().isLowerCase() && lower.startsWith("to ")) ||
            DISCLAIMER_KEYWORDS.any(lower::contains)
    }

    private fun findValue(lines: List<String>, labels: String): String {
        val labelPattern = Regex(
            """(?:^|\b)$labels\b\s*[:-]?\s*(.*)$""",
            RegexOption.IGNORE_CASE,
        )
        lines.forEachIndexed { index, line ->
            val match = labelPattern.find(line) ?: return@forEachIndexed
            match.groupValues[1].trim().takeIf(String::isNotBlank)?.let { return it }
            lines.asSequence().drop(index + 1).firstOrNull(String::isNotBlank)?.let { return it.trim() }
        }
        return ""
    }

    private fun findNumber(lines: List<String>, labels: String): String {
        val labelPattern = Regex(
            """(?:^|\b)$labels\b\s*[:-]?\s*(.*)$""",
            RegexOption.IGNORE_CASE,
        )
        lines.forEachIndexed { index, line ->
            val match = labelPattern.find(line) ?: return@forEachIndexed
            val inlineValue = match.groupValues[1]
            NUMBER_PATTERN.find(inlineValue)?.value?.replace(",", "")?.let { return it }
            if (inlineValue.isNotBlank() && !VALUE_QUALIFIER_PATTERN.matches(inlineValue)) {
                return@forEachIndexed
            }
            lines.asSequence().drop(index + 1).take(NUMBER_LOOKAHEAD_LINES).forEach { candidate ->
                NUMBER_PATTERN.find(candidate)?.value?.replace(",", "")?.let { return it }
                if (candidate.isNotBlank() && !VALUE_QUALIFIER_PATTERN.matches(candidate)) {
                    return@forEachIndexed
                }
            }
        }
        return ""
    }

    private fun findInterestRate(lines: List<String>, monthly: Boolean): String {
        val ratePattern = Regex(
            """(monthly interest rate|interest rate per month|rate per month|annual interest rate|interest rate per annum|rate per annum|rate of interest|interest rate|roi)\s*[:\-]?\s*(.*)$""",
            RegexOption.IGNORE_CASE,
        )
        lines.forEachIndexed { index, line ->
            val match = ratePattern.find(line) ?: return@forEachIndexed
            val label = match.groupValues[1].lowercase(Locale.ROOT)
            val inlineValue = match.groupValues[2]
            val value = if (NUMBER_PATTERN.containsMatchIn(inlineValue)) {
                inlineValue
            } else {
                (sequenceOf(inlineValue) +
                    lines.asSequence().drop(index + 1).take(RATE_LOOKAHEAD_LINES))
                    .joinToString(" ")
            }
            val isMonthlyLabel = label.contains("month")
            val isAnnualLabel = label.contains("annual") ||
                label.contains("annum") ||
                label.contains("year")
            val isMonthlyUnit = MONTHLY_UNIT_PATTERN.containsMatchIn(value)
            val isAnnualUnit = ANNUAL_UNIT_PATTERN.containsMatchIn(value)
            val isMonthly = isMonthlyLabel || (isMonthlyUnit && !isAnnualLabel && !isAnnualUnit)
            val isAnnual = isAnnualLabel || isAnnualUnit
            if ((monthly && isMonthly) || (!monthly && (isAnnual || !isMonthly))) {
                NUMBER_PATTERN.find(value)?.value?.replace(",", "")?.let { return it }
            }
        }
        return ""
    }

    private fun findTenure(lines: List<String>): String {
        val labelPattern = Regex(
            """(?:^|\b)(?:total tenure|loan tenure|tenure|loan term|total (?:number of )?(?:installments|instalments|$EMI_OR_EMIS))\b\s*[:-]?\s*(.*)$""",
            RegexOption.IGNORE_CASE,
        )
        lines.forEachIndexed { index, line ->
            val match = labelPattern.find(line) ?: return@forEachIndexed
            val inlineValue = match.groupValues[1]
            parseTenureValue(inlineValue)?.let { return it }
            if (inlineValue.isNotBlank() && !VALUE_QUALIFIER_PATTERN.matches(inlineValue)) {
                return@forEachIndexed
            }
            val inlineIsYears = inlineValue.contains("year", ignoreCase = true)
            lines.asSequence().drop(index + 1).take(NUMBER_LOOKAHEAD_LINES).forEach { candidate ->
                parseTenureValue(candidate, forceYears = inlineIsYears)?.let { return it }
                if (candidate.isNotBlank() && !VALUE_QUALIFIER_PATTERN.matches(candidate)) {
                    return@forEachIndexed
                }
            }
        }
        return ""
    }

    private fun parseTenureValue(raw: String, forceYears: Boolean = false): String? {
        val number = NUMBER_PATTERN.find(raw)?.value?.replace(",", "")?.toIntOrNull() ?: return null
        val isYears = forceYears || raw.contains("year", ignoreCase = true)
        return if (isYears) (number * 12).toString() else number.toString()
    }

    private fun findMonthYear(lines: List<String>): String {
        val dateLabelPattern = Regex(
            """(?:emi start date|first emi date|first installment date|first instalment date|first payment date|emi due date|commencement of(?:\s+repayment)?(?:,\s*post sanction)?|due date of payment of instalment and interest)\b\s*[:-]?\s*(.*)$""",
            RegexOption.IGNORE_CASE,
        )
        val raw = lines.asSequence().mapIndexedNotNull { index, line ->
            dateLabelPattern.find(line)?.let { match ->
                (sequenceOf(match.groupValues[1]) +
                    lines.asSequence().drop(index + 1).take(DATE_LOOKAHEAD_LINES))
                    .joinToString(" ")
            }
        }.firstOrNull { findDate(it).isNotBlank() }.orEmpty()
        if (raw.isBlank()) return ""
        return findDate(raw)
    }

    private fun findDate(raw: String): String {
        val numericDayMonthYear = DAY_MONTH_YEAR_PATTERN.find(raw)
        val namedDayMonthYear = NAMED_DAY_MONTH_YEAR_PATTERN.find(raw)
        val isoYearMonthDay = ISO_DATE_PATTERN.find(raw)
        val monthYear = MONTH_YEAR_PATTERN.find(raw)
        val day = when {
            numericDayMonthYear != null ->
                numericDayMonthYear.groupValues[1].toIntOrNull() ?: return ""
            namedDayMonthYear != null ->
                namedDayMonthYear.groupValues[1].toIntOrNull() ?: return ""
            isoYearMonthDay != null -> isoYearMonthDay.groupValues[3].toIntOrNull() ?: return ""
            else -> 1
        }
        val month = when {
            numericDayMonthYear != null -> numericDayMonthYear.groupValues[2].toIntOrNull()
            namedDayMonthYear != null -> monthNumber(namedDayMonthYear.groupValues[2])
            isoYearMonthDay != null -> isoYearMonthDay.groupValues[2].toIntOrNull()
            monthYear != null -> monthYear.groupValues[1].toIntOrNull()
            else -> return parseNamedMonthYear(raw)
        } ?: return ""
        val year = when {
            numericDayMonthYear != null -> numericDayMonthYear.groupValues[3].toIntOrNull()
            namedDayMonthYear != null -> namedDayMonthYear.groupValues[3].toIntOrNull()
            isoYearMonthDay != null -> isoYearMonthDay.groupValues[1].toIntOrNull()
            monthYear != null -> monthYear.groupValues[2].toIntOrNull()
            else -> null
        } ?: return ""
        if (year <= 0 || month !in 1..12 || day !in 1..31) return ""
        return "%04d-%02d-%02d".format(Locale.ROOT, year, month, day)
            .takeIf(EmiScheduleCalculations::isValidDate)
            .orEmpty()
    }

    private fun monthNumber(value: String): Int? =
        value.toIntOrNull() ?: MONTH_NAMES[value.lowercase(Locale.ROOT)]

    private fun parseNamedMonthYear(value: String): String {
        listOf("MMM yyyy", "MMMM yyyy").forEach { pattern ->
            val parser = SimpleDateFormat(pattern, Locale.ENGLISH).apply { isLenient = false }
            val position = ParsePosition(0)
            val date = parser.parse(value.trim(), position)
            if (date != null && position.index == value.trim().length) {
                return SimpleDateFormat("yyyy-MM-'01'", Locale.ROOT).format(date)
            }
        }
        return ""
    }

    private val NUMBER_PATTERN = Regex("""\d[\d,]*(?:\.\d+)?""")
    private val SUBJECT_LABEL_PATTERN = Regex("""^\s*subject\s*[:\-]\s*(.+)$""", RegexOption.IGNORE_CASE)
    private val MONTHLY_UNIT_PATTERN = Regex("""\bp\.?\s*m\.?\b|\bper\s+month\b""", RegexOption.IGNORE_CASE)
    private val ANNUAL_UNIT_PATTERN = Regex("""\bp\.?\s*a\.?\b|\bper\s+annum\b|\bper\s+year\b""", RegexOption.IGNORE_CASE)
    private val DAY_MONTH_YEAR_PATTERN = Regex("""\b(\d{1,2})[/.-](\d{1,2})[/.-](\d{4})\b""")
    private val NAMED_DAY_MONTH_YEAR_PATTERN =
        Regex("""\b(\d{1,2})[- ]([A-Za-z]{3,9})[- ](\d{4})\b""")
    private val ISO_DATE_PATTERN = Regex("""\b(\d{4})-(\d{1,2})-(\d{1,2})\b""")
    private val MONTH_YEAR_PATTERN = Regex("""\b(\d{1,2})[/.-](\d{4})\b""")
    private val VALUE_QUALIFIER_PATTERN =
        Regex(
            """[\s()₹.,:%-]*(?:in\s+)?(?:rupees?|rs\.?|inr|amount|amt\.?|only|months?|years?|per\s+month)?[\s()₹.,:%-]*""",
            RegexOption.IGNORE_CASE,
        )
    private val MONTH_NAMES = mapOf(
        "jan" to 1, "january" to 1,
        "feb" to 2, "february" to 2,
        "mar" to 3, "march" to 3,
        "apr" to 4, "april" to 4,
        "may" to 5,
        "jun" to 6, "june" to 6,
        "jul" to 7, "july" to 7,
        "aug" to 8, "august" to 8,
        "sep" to 9, "sept" to 9, "september" to 9,
        "oct" to 10, "october" to 10,
        "nov" to 11, "november" to 11,
        "dec" to 12, "december" to 12,
    )
    private val SCHEDULE_ROW_PREFIX_PATTERN = Regex(
        """^(\d{1,3})\s+(\d{1,2}[/.-]\d{1,2}[/.-]\d{4}|\d{1,2}[- ][A-Za-z]{3,9}[- ]\d{4}|\d{4}-\d{1,2}-\d{1,2})\s+(.+)$""",
        RegexOption.IGNORE_CASE,
    )
    private val SCHEDULE_AMOUNT_TOKEN_PATTERN = Regex(
        """^(?:₹|Rs\.?|INR)?\s*(\d[\d,]*(?:\.\d+)?)(?=\s|$)""",
        RegexOption.IGNORE_CASE,
    )
    private val SCHEDULE_STATUS_TOKEN_PATTERN = Regex(
        """^(paid|completed|settled|cleared|pending|due|upcoming|unpaid|scheduled|auto\s*debit|ecs|nach)$""",
        RegexOption.IGNORE_CASE,
    )
    private val INLINE_HEADER_TOKEN_PATTERN = Regex(
        """opening\s+(?:principal|balance|bal\.?)|closing\s+(?:principal|balance|bal\.?)|ending\s+(?:principal|balance|bal\.?)|outstanding\s+(?:principal|balance|bal\.?)|remaining\s+(?:principal|balance|bal\.?)|o/s\s+(?:principal|balance|bal\.?)|principal|interest|\bint\.?\b|instal+ment(?:\s+amount|\s+amt\.?)?|emi(?:\s+amount|\s+amt\.?)?|epi(?:\s+amount|\s+amt\.?)?|payment|balance|total""",
        RegexOption.IGNORE_CASE,
    )
    private val HEADER_NO_OR_DATE_PATTERN = Regex(
        """\b(?:no\.?|number|sr\.?|sl\.?|date|billing|due\s+date|status)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val HEADER_SKIP_PATTERN = Regex(
        """\b(?:sr\.?\s*no\.?|sl\.?\s*no\.?|s\.?\s*no\.?|inst(?:al+ment)?\.?\s*no\.?|date|status|particulars|remarks)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val HEADER_INT_ABBR_PATTERN = Regex("""\bint\.?\b""", RegexOption.IGNORE_CASE)
    private val PAID_STATUS_KEYWORDS = setOf("paid", "completed", "settled", "cleared")
    private val UNPAID_STATUS_KEYWORDS = setOf("pending", "due", "upcoming", "unpaid", "scheduled")
    private val DISCLAIMER_KEYWORDS = listOf(
        "variables mentioned",
        "reserve bank",
        "rbi directives",
        "bank policies",
        "terms and conditions",
        "subject to change",
    )
    private val OUTSTANDING_TOLERANCE = BigDecimal("1.00")
    private val ROW_SUM_TOLERANCE = BigDecimal("2.00")
    private const val EMI_OR_EMIS = "emi" + "s?"
    private const val MAX_INSTALLMENTS = 600
    private const val MAX_SCHEDULE_COLUMNS = 7
    private const val HEADER_LOOKBACK_LINES = 15
    private const val NUMBER_LOOKAHEAD_LINES = 4
    private const val RATE_LOOKAHEAD_LINES = 2
    private const val DATE_LOOKAHEAD_LINES = 4
}
