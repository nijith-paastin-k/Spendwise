package com.example.spendwise.data.workbook

import com.example.spendwise.domain.workbook.ImportedTransaction
import com.example.spendwise.domain.workbook.ImportedTransactionType
import com.example.spendwise.domain.workbook.TransactionDescriptionCleaner
import java.math.BigDecimal
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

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
