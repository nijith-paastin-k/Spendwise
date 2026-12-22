package com.example.spendwise.domain.workbook

object TransactionDescriptionCleaner {
    private val MULTI_SPACE_REGEX = Regex("\\s+")

    private val EXPLICIT_SERIAL_PREFIX_REGEX = Regex(
        """^(?:(?:s\.?\s*no|sl\.?\s*no|sr\.?\s*no|serial(?:\s*(?:no|num|number))?)\.?\s*#?\s*\d+|#\s*\d+)(?:\s*[,:\-|·/.)]+\s*|\s+)""",
        RegexOption.IGNORE_CASE
    )

    private val DELIMITED_LEADING_SERIAL_REGEX = Regex(
        """^\d{1,6}\s*[.):\-|·/]+\s*"""
    )

    private val LEADING_WEEKDAY_REGEX = Regex(
        """^(?:monday|mon|tuesday|tues|tue|wednesday|wed|thursday|thurs|thur|thu|friday|fri|saturday|sat|sunday|sun)(?:\s*[,:\-|·/]+\s*|\s+)""",
        RegexOption.IGNORE_CASE
    )

    private val DOUBLE_LEADING_NUMBER_REGEX = Regex(
        """^\d{1,6}\s+(?=\d{1,3}\s+[A-Za-z])"""
    )

    private val NUMBER_AFTER_WEEKDAY_REGEX = Regex(
        """^(\d{1,6})\s+(.+)$"""
    )

    private val LEADING_QUANTITY_REGEX = Regex(
        """^(\d{1,3})\s*([xX*×]?)\s+(.+)$"""
    )

    private val LEADING_COMPACT_MULTIPLIER_REGEX = Regex(
        """^(\d{1,3})([xX*×])(.+)$"""
    )

    private val TRAILING_QUANTITY_REGEX = Regex(
        """^(.+?)\s*[xX*×]\s*(\d{1,3})$"""
    )

    private val TRAILING_TYPE_REGEX = Regex(
        """(?:\s*[,:\-|·/]+\s*|\s+)(?:debit|credit|debited|credited|dr\.?|cr\.?)$""",
        RegexOption.IGNORE_CASE
    )

    private val TRAILING_SEPARATORS = charArrayOf('-', ':', '|', ',', '·', '/')
    private val LEADING_SEPARATORS = charArrayOf('-', ':', '|', ',', '·', '/')

    @Suppress("SpellCheckingInspection")
    private val UNIT_WORDS = setOf(
        "kg", "kgs", "g", "gm", "gms", "gram", "grams",
        "l", "lt", "ltr", "ltrs", "liter", "liters", "litre", "litres", "ml",
        "km", "kms", "m", "cm", "mm",
        "hr", "hrs", "hour", "hours", "min", "mins", "minute", "minutes",
        "day", "days", "week", "weeks", "month", "months", "year", "years",
        "gb", "mb", "tb", "kbps", "mbps",
        "pc", "pcs", "piece", "pieces", "pack", "packs", "pkt", "box", "boxes",
        "unit", "units", "nos", "rs", "inr", "usd", "eur", "gbp", "mg", "mcg",
        "sqft", "sq", "inch", "inches", "ft", "feet", "dozen", "pair", "pairs",
        "plate", "plates", "cup", "cups", "bottle", "bottles", "can", "cans"
    )

    data class ParsedItem(
        val name: String,
        val quantity: Int
    )

    fun extractQuantityAndName(raw: String): ParsedItem {
        val cleaned = clean(raw)
        if (cleaned.isEmpty()) return ParsedItem(name = cleaned, quantity = 1)

        val trailingMatch = TRAILING_QUANTITY_REGEX.find(cleaned)
        if (trailingMatch != null) {
            val name = trailingMatch.groupValues[1].trimEnd(*TRAILING_SEPARATORS).trim()
            val qty = trailingMatch.groupValues[2].toIntOrNull()
            if (name.isNotEmpty() && qty != null && qty in 1..999) {
                return ParsedItem(name = name, quantity = qty)
            }
        }

        val leadingMatch = LEADING_COMPACT_MULTIPLIER_REGEX.find(cleaned)
            ?: LEADING_QUANTITY_REGEX.find(cleaned)
        if (leadingMatch != null) {
            val qty = leadingMatch.groupValues[1].toIntOrNull()
            val multiplier = leadingMatch.groupValues[2]
            val remainder = leadingMatch.groupValues[3].trimStart(*LEADING_SEPARATORS).trim()
            val firstNextToken = remainder.substringBefore(' ').lowercase()
            val hasExplicitMultiplier = multiplier.isNotEmpty()
            val startsWithDigit = remainder.firstOrNull()?.isDigit() == true
            val isUnitPhrase = !hasExplicitMultiplier && firstNextToken in UNIT_WORDS
            if (remainder.isNotEmpty() &&
                qty != null &&
                qty in 1..999 &&
                !startsWithDigit &&
                !isUnitPhrase
            ) {
                return ParsedItem(name = remainder, quantity = qty)
            }
        }

        return ParsedItem(name = cleaned, quantity = 1)
    }

    fun clean(raw: String): String {
        val original = raw.replace('\u00A0', ' ')
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
        if (original.isEmpty()) return original

        var current = original
        var strippedWeekday = false

        stripIfRemaining(current, EXPLICIT_SERIAL_PREFIX_REGEX)?.let { current = it }

        stripIfRemaining(current, LEADING_WEEKDAY_REGEX)?.let {
            current = it
            strippedWeekday = true
        }

        if (strippedWeekday) {
            stripIfRemaining(current, EXPLICIT_SERIAL_PREFIX_REGEX)?.let { current = it }
            stripIfRemaining(current, DELIMITED_LEADING_SERIAL_REGEX)?.let { current = it }
            stripLeadingNumberAfterWeekday(current)?.let { current = it }
        } else {
            stripIfRemaining(current, DELIMITED_LEADING_SERIAL_REGEX)?.let { current = it }
            stripIfRemaining(current, DOUBLE_LEADING_NUMBER_REGEX)?.let { current = it }
        }

        var prev: String
        do {
            prev = current
            val trimmed = current.trimEnd(*TRAILING_SEPARATORS).trim()
            val match = TRAILING_TYPE_REGEX.find(trimmed)
            if (match != null) {
                val candidate = trimmed.substring(0, match.range.first)
                    .trimEnd(*TRAILING_SEPARATORS)
                    .trim()
                if (candidate.isNotEmpty()) {
                    current = candidate
                }
            }
        } while (current != prev)

        current = current
            .trimStart(*LEADING_SEPARATORS)
            .trimEnd(*TRAILING_SEPARATORS)
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()

        return current.ifEmpty { original }
    }

    private fun stripIfRemaining(input: String, regex: Regex): String? {
        val match = regex.find(input) ?: return null
        val remainder = input.substring(match.range.last + 1)
            .trimStart(*LEADING_SEPARATORS)
            .trim()
        return remainder.takeIf { it.isNotEmpty() }
    }

    private fun stripLeadingNumberAfterWeekday(input: String): String? {
        val match = NUMBER_AFTER_WEEKDAY_REGEX.find(input) ?: return null
        val numberToken = match.groupValues[1]
        val remainder = match.groupValues[2]
            .trimStart(*LEADING_SEPARATORS)
            .trim()
        if (remainder.isEmpty()) return null

        val firstNextToken = remainder.substringBefore(' ').lowercase()
        if (firstNextToken.all(Char::isDigit)) {
            return remainder
        }
        if (firstNextToken in UNIT_WORDS) {
            return null
        }
        if (numberToken.length >= 2) {
            return remainder
        }
        return null
    }
}
