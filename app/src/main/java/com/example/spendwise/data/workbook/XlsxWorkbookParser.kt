package com.example.spendwise.data.workbook

import com.example.spendwise.core.logging.AppLog
import com.example.spendwise.domain.workbook.ImportedTransaction
import com.example.spendwise.domain.workbook.ImportedTransactionType
import com.example.spendwise.domain.workbook.TransactionDescriptionCleaner
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.IOException
import java.math.BigDecimal
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.parsers.ParserConfigurationException
import org.w3c.dom.Element
import org.xml.sax.SAXException

internal class WorkbookFormatException(message: String, cause: Throwable? = null) :
    Exception(message, cause)

internal object XlsxWorkbookParser {
    fun parse(input: InputStream): List<ImportedTransaction> {
        val bytes = input.readBytes()
        val rows = try {
            val entries = readWorkbookEntries(ByteArrayInputStream(bytes))
            val sharedStrings = entries["xl/sharedStrings.xml"]?.let(::readSharedStrings).orEmpty()
            val sheetPath = resolveFirstSheet(entries)
            val sheetBytes = entries[sheetPath]
                ?: throw WorkbookFormatException("The selected workbook has no readable worksheet.")
            readRows(sheetBytes, sharedStrings)
        } catch (xlsxParseException: Exception) {
            AppLog.e("XLSX PARSER", "parse :: Falling back to CSV parsing", xlsxParseException)
            parseCsvRows(bytes)
        }

        val headerIndex = rows.indexOfFirst { row -> findColumns(row.values) != null }
        if (headerIndex < 0) {
            throw WorkbookFormatException("The worksheet does not contain recognizable transaction columns.")
        }

        val columns = findColumns(rows[headerIndex].values)
            ?: throw WorkbookFormatException("The worksheet does not contain recognizable transaction columns.")
        return rows.drop(headerIndex + 1).flatMapIndexed { index, row ->
            row.toTransactions(index, columns)
        }
    }

    private fun parseCsvRows(bytes: ByteArray): List<SheetRow> {
        val content = String(bytes, Charsets.UTF_8)
        return content.lineSequence()
            .map { line -> line.trim() }
            .filter { line -> line.isNotEmpty() }
            .map { line ->
                val cells = parseCsvLine(line)
                SheetRow(cells.mapIndexed { index, value -> index to value.trim() }.toMap())
            }
            .toList()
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

    private fun resolveFirstSheet(entries: Map<String, ByteArray>): String {
        val workbook = parseXml(entries.getValue("xl/workbook.xml"))
        val firstSheet = workbook.getElementsByTagNameNS("*", "sheet").item(0) as? Element
            ?: return "xl/worksheets/sheet1.xml"
        val relationshipId = firstSheet.getAttributeNS(
            "http://schemas.openxmlformats.org/officeDocument/2006/relationships",
            "id"
        )
        val relationships = entries["xl/_rels/workbook.xml.rels"]?.let(::parseXml)
            ?: return "xl/worksheets/sheet1.xml"
        val relationship = relationships.getElementsByTagNameNS("*", "Relationship")
        for (index in 0 until relationship.length) {
            val element = relationship.item(index) as? Element ?: continue
            if (element.getAttribute("Id") == relationshipId) {
                val target = element.getAttribute("Target").removePrefix("/")
                return if (target.startsWith("xl/")) target else "xl/$target"
            }
        }
        return "xl/worksheets/sheet1.xml"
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
        DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            setFeature("http://xml.org/sax/features/external-general-entities", false)
            setFeature("http://xml.org/sax/features/external-parameter-entities", false)
            setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
            isXIncludeAware = false
            isExpandEntityReferences = false
        }.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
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

        return TransactionColumns(resolvedDate, resolvedDescription, credit, debit, amount, type)
    }

    private fun SheetRow.toTransactions(
        rowIndex: Int,
        columns: TransactionColumns
    ): List<ImportedTransaction> {
        val date = values[columns.date]?.let(::parseDate) ?: ISO_DATE.format(Date())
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
            "d/M/yyyy",
            "d-M-yyyy",
            "d/M/yy",
            "d-M-yy",
            "d MMM yyyy",
            "d MMMM yyyy"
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

    private val UTC: TimeZone = TimeZone.getTimeZone("UTC")
    private val ISO_DATE = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
        isLenient = false
        timeZone = UTC
    }

    private data class SheetRow(val values: Map<Int, String>)

    private data class TransactionColumns(
        val date: Int,
        val description: Int,
        val credit: Int?,
        val debit: Int?,
        val amount: Int?,
        val type: Int?
    )
}
