package com.example.finvault.presentation.utils

import android.content.Context
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.core.graphics.createBitmap
import com.example.finvault.domain.model.EmiPaidSuggestionSource
import com.example.finvault.domain.model.EmiScheduleCalculations
import com.example.finvault.domain.model.EmiScheduleDetails
import com.example.finvault.domain.model.EmiScheduleImportException
import com.example.finvault.domain.model.EmiScheduleImportFailure
import com.example.finvault.domain.model.EmiScheduleInstallment
import com.example.finvault.domain.model.ImportedTransaction
import com.example.finvault.domain.model.ImportedTransactionType
import com.example.finvault.domain.usecase.TransactionDescriptionCleaner
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.text.PDFTextStripper
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.StringReader
import java.math.BigDecimal
import java.math.RoundingMode
import java.net.URI
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.ZipInputStream
import javax.inject.Inject
import javax.inject.Singleton
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.parsers.ParserConfigurationException
import org.w3c.dom.Element
import org.xml.sax.InputSource
import org.xml.sax.SAXException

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
                AppLog.e(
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
                AppLog.e(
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
        AppLog.e(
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
            AppLog.e(TAG, "readWithOcr :: OCR extracted textLen=${extractedText.length}")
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

internal class WorkbookFormatException(message: String, cause: Throwable? = null) :
    Exception(message, cause)

internal object XlsxWorkbookParser {
    fun parse(input: InputStream): List<ImportedTransaction> {
        val bytes = input.readBytes()
        if (isZipArchive(bytes)) {
            val entries = readWorkbookEntries(ByteArrayInputStream(bytes))
            val sharedStrings = entries["xl/sharedStrings.xml"]?.let(::readSharedStrings).orEmpty()
            val sheets = resolveSheets(entries)
            return parseBestWorksheet(entries, sharedStrings, sheets)
        }

        val rows = parseCsvRows(bytes)
        return parseTransactionRows(rows)
            ?: throw WorkbookFormatException("The worksheet does not contain recognizable transaction columns.")
    }

    private fun isZipArchive(bytes: ByteArray): Boolean {
        if (bytes.size < 4) return false
        if (bytes[0] != 0x50.toByte() || bytes[1] != 0x4B.toByte()) return false
        val b2 = bytes[2].toInt() and 0xFF
        val b3 = bytes[3].toInt() and 0xFF
        return (b2 == 0x03 && b3 == 0x04) ||
            (b2 == 0x05 && b3 == 0x06) ||
            (b2 == 0x07 && b3 == 0x08)
    }

    private fun parseBestWorksheet(
        entries: Map<String, ByteArray>,
        sharedStrings: List<String>,
        sheets: List<SheetRef>,
    ): List<ImportedTransaction> {
        val parsedSheets = sheets.mapNotNull { sheet ->
            val sheetBytes = entries[sheet.path] ?: return@mapNotNull null
            val rows = readRows(sheetBytes, sharedStrings)
            val transactions = parseTransactionRows(rows) ?: return@mapNotNull null
            if (transactions.isEmpty()) return@mapNotNull null
            sheet.name to transactions
        }
        if (parsedSheets.isEmpty()) {
            throw WorkbookFormatException("The worksheet does not contain recognizable transaction columns.")
        }
        val preferred = parsedSheets.firstOrNull { [name, _] ->
            val normalized = name.lowercase(Locale.ROOT)
            PREFERRED_SHEET_KEYWORDS.any(normalized::contains)
        }
        return (preferred ?: parsedSheets.first()).second
    }

    private fun parseTransactionRows(rows: List<SheetRow>): List<ImportedTransaction>? {
        val headerIndex = rows.indexOfFirst { row -> findColumns(row.values) != null }
        if (headerIndex < 0) return null

        val columns = findColumns(rows[headerIndex].values) ?: return null
        val transactions = mutableListOf<ImportedTransaction>()
        var activeSectionDate: String? = null
        val fallbackToday = ISO_DATE.format(Date())

        rows.drop(headerIndex + 1).forEachIndexed { index, row ->
            val hasPositiveAmount = hasPositiveAmount(row, columns)
            if (!hasPositiveAmount) {
                extractBannerDate(row, columns)?.let { bannerDate ->
                    activeSectionDate = bannerDate
                }
                return@forEachIndexed
            }

            val rowDate = if (columns.hasExplicitDateColumn) {
                row.values[columns.date]?.let(::parseDate)?.also { activeSectionDate = it }
                    ?: activeSectionDate
                    ?: fallbackToday
            } else {
                activeSectionDate ?: fallbackToday
            }
            transactions.addAll(row.toTransactions(index, columns, rowDate))
        }
        return transactions
    }

    private fun hasPositiveAmount(row: SheetRow, columns: TransactionColumns): Boolean {
        val creditAmt = columns.credit?.let { row.values[it] }?.let(::parseAmount)
        val debitAmt = columns.debit?.let { row.values[it] }?.let(::parseAmount)
        val genericAmt = columns.amount?.let { row.values[it] }?.let(::parseAmount)
        return (creditAmt != null && creditAmt.signum() > 0) ||
            (debitAmt != null && debitAmt.signum() > 0) ||
            (genericAmt != null && genericAmt.signum() > 0)
    }

    private fun extractBannerDate(row: SheetRow, columns: TransactionColumns): String? {
        row.values[columns.description]?.let(::parseDate)?.let { return it }
        if (columns.hasExplicitDateColumn) {
            row.values[columns.date]?.let(::parseDate)?.let { return it }
        }
        return row.values.entries
            .sortedBy { it.key }
            .firstNotNullOfOrNull { [_, value] ->
                if (value.isBlank()) null else parseDate(value)
            }
    }

    private fun parseCsvRows(bytes: ByteArray): List<SheetRow> {
        val content = decodeCsv(bytes)
        return splitCsvRecords(content)
            .filter { record -> record.isNotBlank() }
            .map { record ->
                val cells = parseCsvLine(record)
                SheetRow(cells.mapIndexed { index, value -> index to value.trim() }.toMap())
            }
    }

    private fun decodeCsv(bytes: ByteArray): String {
        val [charset, offset] = when {
            bytes.startsWith(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())) ->
                Charsets.UTF_8 to 3
            bytes.startsWith(byteArrayOf(0xFF.toByte(), 0xFE.toByte())) ->
                Charsets.UTF_16LE to 2
            bytes.startsWith(byteArrayOf(0xFE.toByte(), 0xFF.toByte())) ->
                Charsets.UTF_16BE to 2
            else -> detectUtf16WithoutBom(bytes)?.let { it to 0 } ?: (Charsets.UTF_8 to 0)
        }
        return try {
            charset.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes, offset, bytes.size - offset))
                .toString()
        } catch (exception: CharacterCodingException) {
            throw WorkbookFormatException(
                "The CSV text encoding is not supported. Re-save the file as UTF-8 CSV and import it again.",
                exception
            )
        }
    }

    private fun detectUtf16WithoutBom(bytes: ByteArray): Charset? {
        val sampleSize = minOf(bytes.size, 256)
        val pairCount = sampleSize / 2
        if (pairCount < 4) return null

        var evenNulls = 0
        var oddNulls = 0
        for (index in 0 until sampleSize) {
            if (bytes[index] == 0.toByte()) {
                if (index % 2 == 0) evenNulls++ else oddNulls++
            }
        }
        return when {
            oddNulls * 3 >= sampleSize -> Charsets.UTF_16LE
            evenNulls * 3 >= sampleSize -> Charsets.UTF_16BE
            else -> null
        }
    }

    private fun ByteArray.startsWith(prefix: ByteArray): Boolean =
        size >= prefix.size && prefix.indices.all { this[it] == prefix[it] }

    private fun splitCsvRecords(content: String): List<String> {
        val records = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        for (char in content) {
            when (char) {
                '"' -> {
                    inQuotes = !inQuotes
                    current.append(char)
                }
                '\n' -> if (!inQuotes) {
                    records.add(current.toString().trimEnd('\r'))
                    current.clear()
                } else {
                    current.append(char)
                }
                '\r' -> if (inQuotes) {
                    current.append(char)
                }
                else -> current.append(char)
            }
        }
        if (current.isNotEmpty()) {
            records.add(current.toString().trimEnd('\r'))
        }
        return records
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        for (char in line) {
            when {
                char == '"' -> inQuotes = !inQuotes
                (char == ',' || char == '\t') && !inQuotes -> {
                    result.add(sb.toString().trim())
                    sb.clear()
                }
                else -> sb.append(char)
            }
        }
        result.add(sb.toString().trim())
        return result
    }

    private fun readWorkbookEntries(input: InputStream): Map<String, ByteArray> {
        val result = mutableMapOf<String, ByteArray>()
        try {
            ZipInputStream(input).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (!entry.isDirectory && entry.name.endsWith(".xml")) {
                        val output = ByteArrayOutputStream()
                        zip.copyTo(output)
                        result[entry.name] = output.toByteArray()
                    }
                    zip.closeEntry()
                }
            }
        } catch (exception: IOException) {
            AppLog.e("XLSX PARSER", "readWorkbookEntries :: Failed reading XLSX archive", exception)
            throw WorkbookFormatException("The selected file is not a readable XLSX workbook.", exception)
        }
        if ("xl/workbook.xml" !in result || result.keys.none { it.startsWith("xl/worksheets/") }) {
            throw WorkbookFormatException("The selected file is not a supported XLSX workbook.")
        }
        return result
    }

    private fun resolveSheets(entries: Map<String, ByteArray>): List<SheetRef> {
        val workbook = parseXml(entries.getValue("xl/workbook.xml"))
        val sheetNodes = workbook.getElementsByTagNameNS("*", "sheet")
        if (sheetNodes.length == 0) {
            return listOf(SheetRef(name = "", path = "xl/worksheets/sheet1.xml"))
        }
        val relationships = entries["xl/_rels/workbook.xml.rels"]?.let(::parseXml)
        val relMap = mutableMapOf<String, String>()
        if (relationships != null) {
            val relationshipNodes = relationships.getElementsByTagNameNS("*", "Relationship")
            for (index in 0 until relationshipNodes.length) {
                val element = relationshipNodes.item(index) as? Element ?: continue
                val id = element.getAttribute("Id")
                val target = element.getAttribute("Target").removePrefix("/")
                relMap[id] = if (target.startsWith("xl/")) target else "xl/$target"
            }
        }
        return (0 until sheetNodes.length).mapNotNull { index ->
            val sheet = sheetNodes.item(index) as? Element ?: return@mapNotNull null
            val name = sheet.getAttribute("name").orEmpty()
            val relId = sheet.getAttributeNS(
                "http://schemas.openxmlformats.org/officeDocument/2006/relationships",
                "id"
            )
            val path = relMap[relId] ?: "xl/worksheets/sheet${index + 1}.xml"
            SheetRef(name = name, path = path)
        }.ifEmpty {
            listOf(SheetRef(name = "", path = "xl/worksheets/sheet1.xml"))
        }
    }

    private fun readSharedStrings(bytes: ByteArray): List<String> {
        val document = parseXml(bytes)
        val items = document.getElementsByTagNameNS("*", "si")
        return (0 until items.length).map { index ->
            val item = items.item(index)
            val textNodes = (item as Element).getElementsByTagNameNS("*", "t")
            (0 until textNodes.length).joinToString("") { textNodes.item(it).textContent.orEmpty() }
        }
    }

    private fun readRows(bytes: ByteArray, sharedStrings: List<String>): List<SheetRow> {
        val document = parseXml(bytes)
        val rowNodes = document.getElementsByTagNameNS("*", "row")
        return (0 until rowNodes.length).mapNotNull { rowIndex ->
            val row = rowNodes.item(rowIndex) as? Element ?: return@mapNotNull null
            val cellNodes = row.getElementsByTagNameNS("*", "c")
            val values = mutableMapOf<Int, String>()
            for (cellIndex in 0 until cellNodes.length) {
                val cell = cellNodes.item(cellIndex) as? Element ?: continue
                val column = columnIndex(cell.getAttribute("r")) ?: continue
                val valueNode = cell.getElementsByTagNameNS("*", "v").item(0)
                val value = when (cell.getAttribute("t")) {
                    "s" -> valueNode?.textContent?.toIntOrNull()?.let(sharedStrings::getOrNull).orEmpty()
                    "inlineStr" -> cell.getElementsByTagNameNS("*", "t").item(0)?.textContent.orEmpty()
                    else -> valueNode?.textContent.orEmpty()
                }
                values[column] = value.trim()
            }
            if (values.isEmpty()) null else SheetRow(values)
        }
    }

    private fun parseXml(bytes: ByteArray) = try {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            isExpandEntityReferences = false
            setFeatureIfSupported("http://apache.org/xml/features/disallow-doctype-decl", true)
            setFeatureIfSupported("http://xml.org/sax/features/external-general-entities", false)
            setFeatureIfSupported("http://xml.org/sax/features/external-parameter-entities", false)
            setFeatureIfSupported("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
            try {
                isXIncludeAware = false
            } catch (_: UnsupportedOperationException) {
                // Not supported by Android's Harmony DocumentBuilderFactory.
            }
        }
        factory.newDocumentBuilder().apply {
            setEntityResolver { _, _ -> InputSource(StringReader("")) }
        }.parse(ByteArrayInputStream(bytes))
    } catch (exception: ParserConfigurationException) {
        AppLog.e("XLSX PARSER", "parseXml :: XML parser configuration failed", exception)
        throw WorkbookFormatException("The selected workbook XML could not be read.", exception)
    } catch (exception: SAXException) {
        AppLog.e("XLSX PARSER", "parseXml :: Invalid worksheet XML", exception)
        throw WorkbookFormatException("The selected workbook contains invalid worksheet data.", exception)
    } catch (exception: IOException) {
        AppLog.e("XLSX PARSER", "parseXml :: Failed reading worksheet XML", exception)
        throw WorkbookFormatException("The selected workbook XML could not be read.", exception)
    }

    private fun DocumentBuilderFactory.setFeatureIfSupported(feature: String, value: Boolean) {
        try {
            setFeature(feature, value)
        } catch (_: ParserConfigurationException) {
            // Android's Harmony XML parser does not support Xerces-specific features.
        } catch (_: UnsupportedOperationException) {
            // Ignore unsupported features on alternative XML parsers.
        }
    }

    private fun columnIndex(reference: String): Int? {
        val letters = reference.takeWhile(Char::isLetter)
        if (letters.isEmpty()) return null
        return letters.uppercase(Locale.ROOT).fold(0) { result, char ->
            result * 26 + (char.code - 'A'.code + 1)
        } - 1
    }

    private fun findColumns(headers: Map<Int, String>): TransactionColumns? {
        val normalized = headers.mapValues { entry ->
            entry.value.lowercase(Locale.ROOT).filter(Char::isLetterOrDigit)
        }
        fun find(
            containsKeys: List<String>,
            exactKeys: List<String> = emptyList(),
            exclude: Set<Int> = emptySet()
        ): Int? {
            val normalizedContains = containsKeys.map { key ->
                key.lowercase(Locale.ROOT).filter(Char::isLetterOrDigit)
            }
            val normalizedExact = exactKeys.map { key ->
                key.lowercase(Locale.ROOT).filter(Char::isLetterOrDigit)
            }
            val candidates = normalized.entries.filter { it.key !in exclude }
            return candidates.firstOrNull { entry ->
                normalizedContains.any(entry.value::contains)
            }?.key ?: candidates.firstOrNull { entry ->
                normalizedExact.any { it == entry.value }
            }?.key
        }

        val metadataKeys = setOf("sno", "slno", "srno", "serial", "serialno", "serialnumber", "index", "id", "day", "weekday", "dayofweek")
        val metadataColumns = normalized.entries
            .filter { entry -> entry.value in metadataKeys }
            .map { it.key }
            .toSet()

        val date = find(
            containsKeys = listOf("transaction date", "entry date", "payment date", "date", "timestamp", "dated"),
            exactKeys = listOf("dt", "time", "day", "when")
        )
        val description = find(
            containsKeys = listOf("description", "particular", "narration", "details", "remark", "transaction", "title", "item", "name", "note", "reason", "merchant", "payee", "payer", "summary"),
            exactKeys = listOf("category", "paid", "for"),
            exclude = setOfNotNull(date) + metadataColumns
        )
        val usedForIdentity = setOfNotNull(date, description)
        val credit = find(
            containsKeys = listOf("credit", "income", "received", "deposit", "inflow", "cash in", "earned"),
            exactKeys = listOf("cr"),
            exclude = usedForIdentity
        )
        val debit = find(
            containsKeys = listOf("debit", "expense", "withdrawal", "outflow", "cash out", "spent", "cost"),
            exactKeys = listOf("dr", "paid"),
            exclude = usedForIdentity + setOfNotNull(credit)
        )
        val amount = find(
            containsKeys = listOf("amount", "amt", "value", "total", "sum", "price"),
            exactKeys = listOf("rs", "inr"),
            exclude = usedForIdentity + setOfNotNull(credit, debit)
        )
        val type = find(
            containsKeys = listOf("transaction type", "entry type", "payment type", "dr/cr"),
            exactKeys = listOf("type", "kind", "mode", "category", "status", "flow"),
            exclude = usedForIdentity + setOfNotNull(credit, debit, amount)
        )

        val hasAmountInfo = credit != null || debit != null || amount != null
        if (!hasAmountInfo) return null

        val nonAmountColumns = normalized.keys.filter { it != credit && it != debit && it != amount }
        val resolvedDate = date
            ?: nonAmountColumns.firstOrNull { it != description && it !in metadataColumns }
            ?: 0
        val resolvedDescription = description
            ?: nonAmountColumns.firstOrNull { it != resolvedDate && it !in metadataColumns }
            ?: nonAmountColumns.firstOrNull { it != resolvedDate }
            ?: normalized.keys.firstOrNull() ?: 0

        return TransactionColumns(
            date = resolvedDate,
            description = resolvedDescription,
            credit = credit,
            debit = debit,
            amount = amount,
            type = type,
            hasExplicitDateColumn = date != null,
        )
    }

    private fun SheetRow.toTransactions(
        rowIndex: Int,
        columns: TransactionColumns,
        date: String,
    ): List<ImportedTransaction> {
        val rawDescription = values[columns.description].orEmpty().ifBlank {
            values.entries.firstOrNull { entry -> entry.key != columns.date && entry.key != columns.amount && entry.value.isNotBlank() }?.value.orEmpty()
        }.trim()
        if (rawDescription.isEmpty()) return emptyList()
        val description = TransactionDescriptionCleaner.clean(rawDescription)

        fun transaction(type: ImportedTransactionType, value: String?): ImportedTransaction? {
            val amount = value?.let(::parseAmount) ?: return null
            if (amount.signum() <= 0) return null
            return ImportedTransaction(
                id = "${date}_${rowIndex}_${type.name}",
                date = date,
                description = description,
                amount = amount,
                type = type
            )
        }

        val result = buildList {
            columns.credit?.let { transaction(ImportedTransactionType.CREDIT, values[it])?.let(::add) }
            columns.debit?.let { transaction(ImportedTransactionType.DEBIT, values[it])?.let(::add) }
        }
        if (result.isNotEmpty()) return result

        val amount = values[columns.amount] ?: return emptyList()
        val type = values[columns.type].orEmpty().lowercase(Locale.ROOT)
        val rawLower = rawDescription.lowercase(Locale.ROOT)
        return when {
            type.contains("credit") || type.contains("income") || type == "cr" || type == "c" || type == "in" ->
                listOfNotNull(transaction(ImportedTransactionType.CREDIT, amount))
            type.contains("debit") || type.contains("expense") || type == "dr" || type == "d" || type == "out" ->
                listOfNotNull(transaction(ImportedTransactionType.DEBIT, amount))
            type.isBlank() && (rawLower.endsWith(" credit") || rawLower.endsWith(" cr")) ->
                listOfNotNull(transaction(ImportedTransactionType.CREDIT, amount))
            type.isBlank() && (rawLower.endsWith(" debit") || rawLower.endsWith(" dr")) ->
                listOfNotNull(transaction(ImportedTransactionType.DEBIT, amount))
            else -> {
                val parsedAmt = parseAmount(amount) ?: return emptyList()
                listOf(
                    ImportedTransaction(
                        id = "${date}_${rowIndex}_DEBIT",
                        date = date,
                        description = description,
                        amount = parsedAmt,
                        type = ImportedTransactionType.DEBIT
                    )
                )
            }
        }
    }

    private fun parseAmount(raw: String): BigDecimal? {
        val normalized = raw.replace(",", "")
            .replace("₹", "")
            .replace(Regex("[^0-9.()\\-]"), "")
            .trim()
        if (normalized.isEmpty()) return null
        val amountText = if (normalized.startsWith("(") && normalized.endsWith(")")) {
            "-${normalized.substring(1, normalized.length - 1)}"
        } else {
            normalized
        }
        return amountText.toBigDecimalOrNull()?.abs()
    }

    private fun parseDate(raw: String): String? {
        raw.toDoubleOrNull()?.let { serial ->
            if (serial in 25_000.0..80_000.0) {
                val calendar = Calendar.getInstance(UTC, Locale.ROOT).apply {
                    clear()
                    set(1899, Calendar.DECEMBER, 30)
                    add(Calendar.DAY_OF_YEAR, serial.toInt())
                }
                return ISO_DATE.format(calendar.time)
            }
        }
        val formats = listOf(
            "yyyy-MM-dd",
            "yyyy/MM/dd",
            "d/M/yyyy",
            "d-M-yyyy",
            "d.M.yyyy",
            "d/M/yy",
            "d-M-yy",
            "d.M.yy",
            "d-MMMM-yyyy",
            "d-MMM-yyyy",
            "d MMM yyyy",
            "d MMMM yyyy",
            "d MMM, yyyy",
            "d MMMM, yyyy",
            "MMM d, yyyy",
            "MMMM d, yyyy",
        )
        return formats.firstNotNullOfOrNull { pattern ->
            val parser = SimpleDateFormat(pattern, Locale.ENGLISH).apply {
                isLenient = false
                timeZone = UTC
            }
            val position = ParsePosition(0)
            parser.parse(raw.trim(), position)
                ?.takeIf { position.index == raw.trim().length }
                ?.let(ISO_DATE::format)
        }
    }

    private val PREFERRED_SHEET_KEYWORDS = listOf("expense", "transaction", "ledger", "statement", "monthly")
    private val UTC: TimeZone = TimeZone.getTimeZone("UTC")
    private val ISO_DATE = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
        isLenient = false
        timeZone = UTC
    }

    private data class SheetRef(val name: String, val path: String)

    private data class SheetRow(val values: Map<Int, String>)

    private data class TransactionColumns(
        val date: Int,
        val description: Int,
        val credit: Int?,
        val debit: Int?,
        val amount: Int?,
        val type: Int?,
        val hasExplicitDateColumn: Boolean,
    )
}

internal object PdfTransactionParser {
    private const val HEADER_SCAN_LIMIT = 1024
    private const val MAX_CONTINUATION_LINES = 2

    private val UTC: TimeZone = TimeZone.getTimeZone("UTC")
    private val ISO_DATE = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
        isLenient = false
        timeZone = UTC
    }

    private val LEADING_DATE_REGEX = Regex(
        """^\s*(\d{4}[-/]\d{1,2}[-/]\d{1,2}|\d{1,2}[-/.]\d{1,2}[-/.]\d{2,4}|\d{1,2}[-\s](?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Sept|Oct|Nov|Dec)[a-z]*[,\-\s]+\d{2,4}|(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Sept|Oct|Nov|Dec)[a-z]*\s+\d{1,2},?\s+\d{2,4})(?:\s+|$)""",
        RegexOption.IGNORE_CASE
    )

    private val AMOUNT_TOKEN_REGEX = Regex(
        """(?<![A-Za-z0-9/])([+\-−]?\s*(?:₹|Rs\.?|INR)?\s*\(?\d{1,3}(?:,\d{2,3})+(?:\.\d{1,2})?\)?|[+\-−]?\s*(?:₹|Rs\.?|INR)?\s*\(?\d+(?:\.\d{1,2})?\)?)(?:\s*(CR\.?|DR\.?|Cr|Dr))?(?=\s|$)""",
        RegexOption.IGNORE_CASE
    )

    private val DATE_FORMATS = listOf(
        "yyyy-MM-dd",
        "yyyy/MM/dd",
        "d/M/yyyy",
        "d-M-yyyy",
        "d.M.yyyy",
        "d/M/yy",
        "d-M-yy",
        "d.M.yy",
        "d MMM yyyy",
        "d-MMM-yyyy",
        "d MMM, yyyy",
        "d MMM yy",
        "d MMMM yyyy",
        "MMM d, yyyy",
        "MMM d yyyy"
    )

    private val IGNORED_LINE_REGEX = Regex(
        """\b(opening\s+balance|closing\s+balance|brought\s+forward|carried\s+forward|statement\s+period|account\s+number|account\s+summary|grand\s+total|total\s+debits?|total\s+credits?|page\s+\d+\s+of\s+\d+|available\s+balance|generated\s+on|ifsc|micr|cif\s+no)\b""",
        RegexOption.IGNORE_CASE
    )

    private val CREDIT_KEYWORD_REGEX = Regex(
        """\b(salary|credit|credited|cr|refund|interest|cashback|deposit|deposited|received|income|dividend|bonus|reimbursement|reversal)\b""",
        RegexOption.IGNORE_CASE
    )

    private val DEBIT_KEYWORD_REGEX = Regex(
        """\b(debit|debited|dr|withdrawal|withdraw|withdrawn|expense|spent|purchase|emi|bill|rent|fee|charge|tax)\b""",
        RegexOption.IGNORE_CASE
    )

    fun isPdf(bytes: ByteArray): Boolean {
        if (bytes.size < 5) return false
        val limit = minOf(bytes.size, HEADER_SCAN_LIMIT)
        val header = String(bytes, 0, limit, Charsets.US_ASCII)
        return header.contains("%PDF-")
    }

    fun parseText(text: String): List<ImportedTransaction> {
        val rawLines = text
            .lineSequence()
            .map { it.replace('\u00A0', ' ').replace(Regex("\\s+"), " ").trim() }
            .filter { it.isNotEmpty() }
            .toList()

        val transactions = mutableListOf<ImportedTransaction>()
        var previousBalance: BigDecimal? = null
        var index = 0

        while (index < rawLines.size) {
            val line = rawLines[index]
            if (IGNORED_LINE_REGEX.containsMatchIn(line)) {
                index++
                continue
            }

            val dateMatch = LEADING_DATE_REGEX.find(line)
            if (dateMatch == null) {
                index++
                continue
            }

            val parsedDate = parseDate(dateMatch.groupValues[1])
            if (parsedDate == null) {
                index++
                continue
            }

            var candidateLine = line
            var parsedEntry = parseTransactionLine(candidateLine, dateMatch.range.last + 1, previousBalance)
            var consumed = 1

            while (parsedEntry == null && consumed <= MAX_CONTINUATION_LINES && index + consumed < rawLines.size) {
                val nextLine = rawLines[index + consumed]
                if (LEADING_DATE_REGEX.containsMatchIn(nextLine) || IGNORED_LINE_REGEX.containsMatchIn(nextLine)) {
                    break
                }
                candidateLine = "$candidateLine $nextLine"
                parsedEntry = parseTransactionLine(candidateLine, dateMatch.range.last + 1, previousBalance)
                consumed++
            }

            if (parsedEntry != null) {
                transactions.add(
                    ImportedTransaction(
                        id = "pdf_${parsedDate}_${transactions.size}_${parsedEntry.type.name}",
                        date = parsedDate,
                        description = parsedEntry.description,
                        amount = parsedEntry.amount,
                        type = parsedEntry.type
                    )
                )
                if (parsedEntry.balance != null) {
                    previousBalance = parsedEntry.balance
                }
                index += consumed
            } else {
                index++
            }
        }

        return transactions
    }

    private fun parseTransactionLine(
        line: String,
        afterDateIndex: Int,
        previousBalance: BigDecimal?
    ): ParsedEntry? {
        var remainder = line.substring(afterDateIndex).trim()
        if (remainder.isEmpty()) return null

        LEADING_DATE_REGEX.find(remainder)?.let { secondDate ->
            if (parseDate(secondDate.groupValues[1]) != null) {
                remainder = remainder.substring(secondDate.range.last + 1).trim()
            }
        }

        val amountCandidates = AMOUNT_TOKEN_REGEX.findAll(remainder)
            .mapNotNull { match -> buildAmountCandidate(match) }
            .toList()
        if (amountCandidates.isEmpty()) return null

        val lastCandidate = amountCandidates.last()
        val trailingNoise = remainder.substring(lastCandidate.endExclusive).trim()
            .replace(Regex("""^(?:CR\.?|DR\.?|Cr|Dr)$""", RegexOption.IGNORE_CASE), "")
            .trim()
        if (trailingNoise.isNotEmpty()) return null

        val amountCluster = mutableListOf(lastCandidate)
        for (i in amountCandidates.size - 2 downTo 0) {
            val current = amountCandidates[i]
            val gap = remainder.substring(current.endExclusive, amountCluster.first().start).trim()
            val isGapAllowed = gap.isEmpty() || gap.matches(Regex("""^(?:CR\.?|DR\.?|Cr|Dr|-|/|₹|Rs\.?|INR)$""", RegexOption.IGNORE_CASE))
            if (isGapAllowed && current.looksMonetary) {
                amountCluster.add(0, current)
            } else {
                break
            }
        }

        val amountToken: AmountCandidate
        val balanceToken: AmountCandidate?
        if (amountCluster.size >= 2) {
            amountToken = amountCluster[amountCluster.size - 2]
            balanceToken = amountCluster.last()
        } else {
            amountToken = amountCluster.last()
            balanceToken = null
        }

        if (amountToken.value.signum() <= 0) return null

        val descriptionRaw = remainder.substring(0, amountToken.start).trim()
            .trimEnd('-', ':', '|', ',', '·')
            .trim()
        val rawForChecks = descriptionRaw.ifBlank { "Transaction" }
        if (rawForChecks.matches(Regex("""^(?:b/f|c/f|balance)$""", RegexOption.IGNORE_CASE))) {
            return null
        }

        val type = resolveType(
            amountToken = amountToken,
            trailingMarker = trailingMarker(remainder, lastCandidate.endExclusive),
            description = rawForChecks,
            balance = balanceToken?.value,
            previousBalance = previousBalance
        )
        val cleanedDescription = TransactionDescriptionCleaner.clean(rawForChecks)
            .ifBlank { "Transaction" }

        return ParsedEntry(
            description = cleanedDescription,
            amount = amountToken.value,
            type = type,
            balance = balanceToken?.value
        )
    }

    private fun resolveType(
        amountToken: AmountCandidate,
        trailingMarker: String,
        description: String,
        balance: BigDecimal?,
        previousBalance: BigDecimal?
    ): ImportedTransactionType {
        val marker = amountToken.marker.ifBlank { trailingMarker }.uppercase(Locale.ROOT)
        if (marker.startsWith("CR")) return ImportedTransactionType.CREDIT
        if (marker.startsWith("DR")) return ImportedTransactionType.DEBIT
        if (amountToken.explicitPositive) return ImportedTransactionType.CREDIT
        if (amountToken.explicitNegative) return ImportedTransactionType.DEBIT

        if (balance != null && previousBalance != null && balance.compareTo(previousBalance) != 0) {
            val delta = balance.subtract(previousBalance)
            if (delta.abs().compareTo(amountToken.value) == 0) {
                return if (delta > BigDecimal.ZERO) ImportedTransactionType.CREDIT
                else ImportedTransactionType.DEBIT
            }
        }

        if (CREDIT_KEYWORD_REGEX.containsMatchIn(description) && !DEBIT_KEYWORD_REGEX.containsMatchIn(description)) {
            return ImportedTransactionType.CREDIT
        }
        return ImportedTransactionType.DEBIT
    }

    private fun trailingMarker(text: String, startIndex: Int): String =
        text.substring(startIndex).trim().uppercase(Locale.ROOT)

    private fun buildAmountCandidate(match: MatchResult): AmountCandidate? {
        val rawNumber = match.groupValues[1].trim()
        val marker = match.groupValues[2].trim()
        val hasCurrency = rawNumber.contains('₹') ||
            rawNumber.contains("Rs", ignoreCase = true) ||
            rawNumber.contains("INR", ignoreCase = true)
        val hasDecimal = rawNumber.contains('.')
        val hasComma = rawNumber.contains(',')
        val explicitPositive = rawNumber.startsWith("+")
        val explicitNegative = rawNumber.startsWith("-") || rawNumber.startsWith("−") ||
            (rawNumber.contains("(") && rawNumber.contains(")"))

        val cleaned = rawNumber
            .replace(",", "")
            .replace("₹", "")
            .replace(Regex("""Rs\.?|INR""", RegexOption.IGNORE_CASE), "")
            .replace("−", "-")
            .replace("(", "")
            .replace(")", "")
            .replace("+", "")
            .replace("-", "")
            .trim()
        val value = cleaned.toBigDecimalOrNull()?.abs() ?: return null

        val looksMonetary = hasDecimal || hasComma || hasCurrency || marker.isNotEmpty() ||
            explicitPositive || explicitNegative || cleaned.length <= 7
        return AmountCandidate(
            value = value,
            start = match.range.first,
            endExclusive = match.range.last + 1,
            marker = marker,
            explicitPositive = explicitPositive,
            explicitNegative = explicitNegative,
            looksMonetary = looksMonetary
        )
    }

    private fun parseDate(raw: String): String? {
        val cleaned = raw.trim().replace(Regex("\\s+"), " ")
        return DATE_FORMATS.firstNotNullOfOrNull { pattern ->
            val parser = SimpleDateFormat(pattern, Locale.ENGLISH).apply {
                isLenient = false
                timeZone = UTC
            }
            val position = ParsePosition(0)
            parser.parse(cleaned, position)
                ?.takeIf { position.index == cleaned.length }
                ?.let(ISO_DATE::format)
        }
    }

    private data class AmountCandidate(
        val value: BigDecimal,
        val start: Int,
        val endExclusive: Int,
        val marker: String,
        val explicitPositive: Boolean,
        val explicitNegative: Boolean,
        val looksMonetary: Boolean
    )

    private data class ParsedEntry(
        val description: String,
        val amount: BigDecimal,
        val type: ImportedTransactionType,
        val balance: BigDecimal?
    )
}

internal object GoogleSheetUrlParser {
    private val SHEET_PATH_REGEX = Regex("/spreadsheets/d/([a-zA-Z0-9_-]+)")
    private val DRIVE_FILE_PATH_REGEX = Regex("/file/d/([a-zA-Z0-9_-]+)")
    private val ID_QUERY_REGEX = Regex("[?&]id=([a-zA-Z0-9_-]+)")
    private val GID_REGEX = Regex("[?#&]gid=(\\d+)")

    fun extractSpreadsheetId(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null

        val uri = try {
            URI(trimmed)
        } catch (invalidUriException: Exception) {
            AppLog.e("SHEET URL PARSER", "extractSpreadsheetId :: Invalid URI", invalidUriException)
            return null
        }

        val host = uri.host?.lowercase() ?: return null
        if (host != "docs.google.com" && host != "drive.google.com") return null

        val full = uri.toString()
        SHEET_PATH_REGEX.find(full)?.groupValues?.getOrNull(1)?.let { return it }
        DRIVE_FILE_PATH_REGEX.find(full)?.groupValues?.getOrNull(1)?.let { return it }
        ID_QUERY_REGEX.find(full)?.groupValues?.getOrNull(1)?.let { return it }
        return null
    }

    fun extractGid(rawInput: String): String? =
        GID_REGEX.find(rawInput.trim())?.groupValues?.getOrNull(1)

    fun buildXlsxExportUrl(spreadsheetId: String): String =
        "https://docs.google.com/spreadsheets/d/$spreadsheetId/export?format=xlsx"

    fun buildCsvExportUrl(spreadsheetId: String, gid: String? = null): String =
        if (gid != null) {
            "https://docs.google.com/spreadsheets/d/$spreadsheetId/export?format=csv&gid=$gid"
        } else {
            "https://docs.google.com/spreadsheets/d/$spreadsheetId/export?format=csv"
        }
}
