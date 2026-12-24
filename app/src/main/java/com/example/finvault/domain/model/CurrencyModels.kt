package com.example.finvault.domain.model

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.flow.Flow

object FinVaultDateFormatter {
    const val DISPLAY_DATE_PATTERN = "dd-MMMM-yyyy EEEE"
    const val DISPLAY_DATE_TIME_PATTERN = "dd-MMMM-yyyy hh:mm a EEEE"

    private const val ISO_DATE_PATTERN = "yyyy-MM-dd"
    private const val DOB_STORAGE_PATTERN = "dd/MM/yyyy"
    private val UTC: TimeZone = TimeZone.getTimeZone("UTC")

    fun formatIsoDate(value: String): String {
        val date = parseStrictUtc(value.trim(), ISO_DATE_PATTERN) ?: return value
        return format(date, DISPLAY_DATE_PATTERN, UTC)
    }

    fun formatDob(value: String): String {
        if (value.isBlank()) return ""
        val date = parseStrictUtc(value.trim(), DOB_STORAGE_PATTERN) ?: return value
        return format(date, DISPLAY_DATE_PATTERN, UTC)
    }

    fun formatDateTime(millis: Long): String =
        format(Date(millis), DISPLAY_DATE_TIME_PATTERN, TimeZone.getDefault())

    private fun parseStrictUtc(value: String, pattern: String): Date? {
        val parser = SimpleDateFormat(pattern, Locale.ROOT).apply {
            isLenient = false
            timeZone = UTC
        }
        val position = ParsePosition(0)
        return parser.parse(value, position)?.takeIf { position.index == value.length }
    }

    private fun format(date: Date, pattern: String, timeZone: TimeZone): String =
        SimpleDateFormat(pattern, Locale.ENGLISH).apply {
            this.timeZone = timeZone
        }.format(date)
}

@Suppress("SpellCheckingInspection")
enum class SupportedCurrency(
    val code: String,
    val symbol: String,
    val displayName: String,
    val countries: String,
    val defaultGrouping: NumberGroupingStyle = NumberGroupingStyle.INTERNATIONAL,
    val usesSpaceAfterSymbol: Boolean = false,
) {
    INR(
        code = "INR",
        symbol = "₹",
        displayName = "Indian Rupee",
        countries = "India, Bhutan",
        defaultGrouping = NumberGroupingStyle.INDIAN,
    ),
    USD(
        code = "USD",
        symbol = "$",
        displayName = "US Dollar",
        countries = "United States, Ecuador, El Salvador, Marshall Islands, Micronesia, Palau, Timor-Leste, East Timor, Panama, Zimbabwe",
    ),
    EUR(
        code = "EUR",
        symbol = "€",
        displayName = "Euro",
        countries = "Andorra, Austria, Belgium, Bulgaria, Croatia, Cyprus, Estonia, Finland, France, Germany, Greece, Holy See, Vatican City, Ireland, Italy, Latvia, Lithuania, Luxembourg, Malta, Monaco, Montenegro, Netherlands, Portugal, San Marino, Slovakia, Slovenia, Spain",
    ),
    GBP(
        code = "GBP",
        symbol = "£",
        displayName = "British Pound",
        countries = "United Kingdom",
    ),
    AED(
        code = "AED",
        symbol = "AED",
        displayName = "UAE Dirham",
        countries = "United Arab Emirates",
        usesSpaceAfterSymbol = true,
    ),
    SGD(
        code = "SGD",
        symbol = "S$",
        displayName = "Singapore Dollar",
        countries = "Singapore",
    ),

    AFN("AFN", "؋", "Afghan Afghani", "Afghanistan"),
    ALL("ALL", "L", "Albanian Lek", "Albania", usesSpaceAfterSymbol = true),
    AMD("AMD", "֏", "Armenian Dram", "Armenia"),
    AOA("AOA", "Kz", "Angolan Kwanza", "Angola", usesSpaceAfterSymbol = true),
    ARS("ARS", "$", "Argentine Peso", "Argentina"),
    AUD("AUD", "A$", "Australian Dollar", "Australia, Kiribati, Nauru, Tuvalu"),
    AZN("AZN", "₼", "Azerbaijani Manat", "Azerbaijan"),
    BAM("BAM", "KM", "Convertible Mark", "Bosnia and Herzegovina", usesSpaceAfterSymbol = true),
    BBD("BBD", "Bds$", "Barbadian Dollar", "Barbados"),
    BDT("BDT", "৳", "Bangladeshi Taka", "Bangladesh"),
    BHD("BHD", "BD", "Bahraini Dinar", "Bahrain", usesSpaceAfterSymbol = true),
    BIF("BIF", "FBu", "Burundian Franc", "Burundi", usesSpaceAfterSymbol = true),
    BND("BND", "B$", "Brunei Dollar", "Brunei"),
    BOB("BOB", "Bs.", "Bolivian Boliviano", "Bolivia", usesSpaceAfterSymbol = true),
    BRL("BRL", "R$", "Brazilian Real", "Brazil"),
    BSD("BSD", "B$", "Bahamian Dollar", "Bahamas"),
    BTN("BTN", "Nu.", "Bhutanese Ngultrum", "Bhutan", usesSpaceAfterSymbol = true),
    BWP("BWP", "P", "Botswana Pula", "Botswana"),
    BYN("BYN", "Br", "Belarusian Ruble", "Belarus", usesSpaceAfterSymbol = true),
    BZD("BZD", "BZ$", "Belize Dollar", "Belize"),
    CAD("CAD", "C$", "Canadian Dollar", "Canada"),
    CDF("CDF", "FC", "Congolese Franc", "Democratic Republic of the Congo", usesSpaceAfterSymbol = true),
    CHF("CHF", "CHF", "Swiss Franc", "Switzerland, Liechtenstein", usesSpaceAfterSymbol = true),
    CLP("CLP", "$", "Chilean Peso", "Chile"),
    CNY("CNY", "¥", "Chinese Yuan", "China"),
    COP("COP", "$", "Colombian Peso", "Colombia"),
    CRC("CRC", "₡", "Costa Rican Colón", "Costa Rica"),
    CUP("CUP", "$", "Cuban Peso", "Cuba"),
    CVE("CVE", "Esc", "Cape Verdean Escudo", "Cabo Verde, Cape Verde", usesSpaceAfterSymbol = true),
    CZK("CZK", "Kč", "Czech Koruna", "Czechia, Czech Republic", usesSpaceAfterSymbol = true),
    DJF("DJF", "Fdj", "Djiboutian Franc", "Djibouti", usesSpaceAfterSymbol = true),
    DKK("DKK", "kr", "Danish Krone", "Denmark", usesSpaceAfterSymbol = true),
    DOP("DOP", "RD$", "Dominican Peso", "Dominican Republic"),
    DZD("DZD", "د.ج", "Algerian Dinar", "Algeria", usesSpaceAfterSymbol = true),
    EGP("EGP", "E£", "Egyptian Pound", "Egypt, Palestine"),
    ERN("ERN", "Nfk", "Eritrean Nakfa", "Eritrea", usesSpaceAfterSymbol = true),
    ETB("ETB", "Br", "Ethiopian Birr", "Ethiopia", usesSpaceAfterSymbol = true),
    FJD("FJD", "FJ$", "Fijian Dollar", "Fiji"),
    GEL("GEL", "₾", "Georgian Lari", "Georgia"),
    GHS("GHS", "GH₵", "Ghanaian Cedi", "Ghana"),
    GMD("GMD", "D", "Gambian Dalasi", "Gambia", usesSpaceAfterSymbol = true),
    GNF("GNF", "FG", "Guinean Franc", "Guinea", usesSpaceAfterSymbol = true),
    GTQ("GTQ", "Q", "Guatemalan Quetzal", "Guatemala"),
    GYD("GYD", "G$", "Guyanese Dollar", "Guyana"),
    HNL("HNL", "L", "Honduran Lempira", "Honduras", usesSpaceAfterSymbol = true),
    HTG("HTG", "G", "Haitian Gourde", "Haiti", usesSpaceAfterSymbol = true),
    HUF("HUF", "Ft", "Hungarian Forint", "Hungary", usesSpaceAfterSymbol = true),
    IDR("IDR", "Rp", "Indonesian Rupiah", "Indonesia", usesSpaceAfterSymbol = true),
    ILS("ILS", "₪", "Israeli New Shekel", "Israel, Palestine"),
    IQD("IQD", "ع.د", "Iraqi Dinar", "Iraq", usesSpaceAfterSymbol = true),
    IRR("IRR", "﷼", "Iranian Rial", "Iran", usesSpaceAfterSymbol = true),
    ISK("ISK", "kr", "Icelandic Króna", "Iceland", usesSpaceAfterSymbol = true),
    JMD("JMD", "J$", "Jamaican Dollar", "Jamaica"),
    JOD("JOD", "JD", "Jordanian Dinar", "Jordan, Palestine", usesSpaceAfterSymbol = true),
    JPY("JPY", "¥", "Japanese Yen", "Japan"),
    KES("KES", "KSh", "Kenyan Shilling", "Kenya", usesSpaceAfterSymbol = true),
    KGS("KGS", "с", "Kyrgyzstani Som", "Kyrgyzstan", usesSpaceAfterSymbol = true),
    KHR("KHR", "៛", "Cambodian Riel", "Cambodia"),
    KMF("KMF", "CF", "Comorian Franc", "Comoros", usesSpaceAfterSymbol = true),
    KPW("KPW", "₩", "North Korean Won", "North Korea"),
    KRW("KRW", "₩", "South Korean Won", "South Korea"),
    KWD("KWD", "KD", "Kuwaiti Dinar", "Kuwait", usesSpaceAfterSymbol = true),
    KZT("KZT", "₸", "Kazakhstani Tenge", "Kazakhstan"),
    LAK("LAK", "₭", "Lao Kip", "Laos"),
    LBP("LBP", "L£", "Lebanese Pound", "Lebanon"),
    LKR("LKR", "Rs", "Sri Lankan Rupee", "Sri Lanka", usesSpaceAfterSymbol = true),
    LRD("LRD", "L$", "Liberian Dollar", "Liberia"),
    LSL("LSL", "L", "Lesotho Loti", "Lesotho", usesSpaceAfterSymbol = true),
    LYD("LYD", "LD", "Libyan Dinar", "Libya", usesSpaceAfterSymbol = true),
    MAD("MAD", "DH", "Moroccan Dirham", "Morocco", usesSpaceAfterSymbol = true),
    MDL("MDL", "L", "Moldovan Leu", "Moldova", usesSpaceAfterSymbol = true),
    MGA("MGA", "Ar", "Malagasy Ariary", "Madagascar", usesSpaceAfterSymbol = true),
    MKD("MKD", "ден", "Macedonian Denar", "North Macedonia", usesSpaceAfterSymbol = true),
    MMK("MMK", "K", "Myanmar Kyat", "Myanmar", usesSpaceAfterSymbol = true),
    MNT("MNT", "₮", "Mongolian Tögrög", "Mongolia"),
    MRU("MRU", "UM", "Mauritanian Ouguiya", "Mauritania", usesSpaceAfterSymbol = true),
    MUR("MUR", "Rs", "Mauritian Rupee", "Mauritius", usesSpaceAfterSymbol = true),
    MVR("MVR", "Rf", "Maldivian Rufiyaa", "Maldives", usesSpaceAfterSymbol = true),
    MWK("MWK", "MK", "Malawian Kwacha", "Malawi", usesSpaceAfterSymbol = true),
    MXN("MXN", "Mex$", "Mexican Peso", "Mexico"),
    MYR("MYR", "RM", "Malaysian Ringgit", "Malaysia", usesSpaceAfterSymbol = true),
    MZN("MZN", "MT", "Mozambican Metical", "Mozambique", usesSpaceAfterSymbol = true),
    NAD("NAD", "N$", "Namibian Dollar", "Namibia"),
    NGN("NGN", "₦", "Nigerian Naira", "Nigeria"),
    NIO("NIO", "C$", "Nicaraguan Córdoba", "Nicaragua"),
    NOK("NOK", "kr", "Norwegian Krone", "Norway", usesSpaceAfterSymbol = true),
    NPR("NPR", "Rs", "Nepalese Rupee", "Nepal", usesSpaceAfterSymbol = true),
    NZD("NZD", "NZ$", "New Zealand Dollar", "New Zealand"),
    OMR("OMR", "OMR", "Omani Rial", "Oman", usesSpaceAfterSymbol = true),
    PAB("PAB", "B/.", "Panamanian Balboa", "Panama", usesSpaceAfterSymbol = true),
    PEN("PEN", "S/", "Peruvian Sol", "Peru", usesSpaceAfterSymbol = true),
    PGK("PGK", "K", "Papua New Guinean Kina", "Papua New Guinea", usesSpaceAfterSymbol = true),
    PHP("PHP", "₱", "Philippine Peso", "Philippines"),
    PKR("PKR", "Rs", "Pakistani Rupee", "Pakistan", usesSpaceAfterSymbol = true),
    PLN("PLN", "zł", "Polish Złoty", "Poland", usesSpaceAfterSymbol = true),
    PYG("PYG", "₲", "Paraguayan Guaraní", "Paraguay"),
    QAR("QAR", "QR", "Qatari Riyal", "Qatar", usesSpaceAfterSymbol = true),
    RON("RON", "lei", "Romanian Leu", "Romania", usesSpaceAfterSymbol = true),
    RSD("RSD", "дин", "Serbian Dinar", "Serbia", usesSpaceAfterSymbol = true),
    RUB("RUB", "₽", "Russian Ruble", "Russia"),
    RWF("RWF", "FRw", "Rwandan Franc", "Rwanda", usesSpaceAfterSymbol = true),
    SAR("SAR", "SR", "Saudi Riyal", "Saudi Arabia", usesSpaceAfterSymbol = true),
    SBD("SBD", "SI$", "Solomon Islands Dollar", "Solomon Islands"),
    SCR("SCR", "SR", "Seychellois Rupee", "Seychelles", usesSpaceAfterSymbol = true),
    SDG("SDG", "SDG", "Sudanese Pound", "Sudan", usesSpaceAfterSymbol = true),
    SEK("SEK", "kr", "Swedish Krona", "Sweden", usesSpaceAfterSymbol = true),
    SLE("SLE", "Le", "Sierra Leonean Leone", "Sierra Leone", usesSpaceAfterSymbol = true),
    SOS("SOS", "Sh", "Somali Shilling", "Somalia", usesSpaceAfterSymbol = true),
    SRD("SRD", "Sr$", "Surinamese Dollar", "Suriname"),
    SSP("SSP", "SSP", "South Sudanese Pound", "South Sudan", usesSpaceAfterSymbol = true),
    STN("STN", "Db", "São Tomé and Príncipe Dobra", "Sao Tome and Principe", usesSpaceAfterSymbol = true),
    SYP("SYP", "£S", "Syrian Pound", "Syria"),
    SZL("SZL", "E", "Swazi Lilangeni", "Eswatini", usesSpaceAfterSymbol = true),
    THB("THB", "฿", "Thai Baht", "Thailand"),
    TJS("TJS", "SM", "Tajikistani Somoni", "Tajikistan", usesSpaceAfterSymbol = true),
    TMT("TMT", "m", "Turkmenistan Manat", "Turkmenistan", usesSpaceAfterSymbol = true),
    TND("TND", "DT", "Tunisian Dinar", "Tunisia", usesSpaceAfterSymbol = true),
    TOP("TOP", "T$", "Tongan Paʻanga", "Tonga"),
    TRY("TRY", "₺", "Turkish Lira", "Turkey, Türkiye"),
    TTD("TTD", "TT$", "Trinidad and Tobago Dollar", "Trinidad and Tobago"),
    TZS("TZS", "TSh", "Tanzanian Shilling", "Tanzania", usesSpaceAfterSymbol = true),
    UAH("UAH", "₴", "Ukrainian Hryvnia", "Ukraine"),
    UGX("UGX", "USh", "Ugandan Shilling", "Uganda", usesSpaceAfterSymbol = true),
    UYU("UYU", $$"$U", "Uruguayan Peso", "Uruguay"),
    UZS("UZS", "soʻm", "Uzbekistani Som", "Uzbekistan", usesSpaceAfterSymbol = true),
    VES("VES", "Bs.S", "Venezuelan Bolívar", "Venezuela", usesSpaceAfterSymbol = true),
    VND("VND", "₫", "Vietnamese Đồng", "Vietnam"),
    VUV("VUV", "VT", "Vanuatu Vatu", "Vanuatu", usesSpaceAfterSymbol = true),
    WST("WST", "WS$", "Samoan Tālā", "Samoa"),
    XAF(
        code = "XAF",
        symbol = "FCFA",
        displayName = "Central African CFA Franc",
        countries = "Cameroon, Central African Republic, Chad, Congo (Republic of the), Equatorial Guinea, Gabon",
        usesSpaceAfterSymbol = true,
    ),
    XCD(
        code = "XCD",
        symbol = "EC$",
        displayName = "East Caribbean Dollar",
        countries = "Antigua and Barbuda, Dominica, Grenada, Saint Kitts and Nevis, Saint Lucia, Saint Vincent and the Grenadines",
    ),
    XOF(
        code = "XOF",
        symbol = "CFA",
        displayName = "West African CFA Franc",
        countries = "Benin, Burkina Faso, Côte d'Ivoire, Ivory Coast, Guinea-Bissau, Mali, Niger, Senegal, Togo",
        usesSpaceAfterSymbol = true,
    ),
    YER("YER", "﷼", "Yemeni Rial", "Yemen", usesSpaceAfterSymbol = true),
    ZAR("ZAR", "R", "South African Rand", "South Africa, Eswatini, Lesotho, Namibia", usesSpaceAfterSymbol = true),
    ZMW("ZMW", "ZK", "Zambian Kwacha", "Zambia", usesSpaceAfterSymbol = true),
    ZWG("ZWG", "ZiG", "Zimbabwe Gold", "Zimbabwe", usesSpaceAfterSymbol = true);

    val pillLabel: String
        get() = if (symbol.equals(code, ignoreCase = true)) code else "$code $symbol"

    fun matchesQuery(query: String): Boolean {
        val needle = query.trim()
        return needle.isEmpty() ||
            code.contains(needle, ignoreCase = true) ||
            displayName.contains(needle, ignoreCase = true) ||
            symbol.contains(needle, ignoreCase = true) ||
            countries.contains(needle, ignoreCase = true)
    }

    companion object {
        fun fromCode(code: String?): SupportedCurrency =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: INR

        fun search(query: String): List<SupportedCurrency> {
            val needle = query.trim()
            if (needle.isEmpty()) return entries
            return entries.filter { it.matchesQuery(needle) }
        }
    }
}

enum class NumberGroupingStyle {
    INDIAN,
    INTERNATIONAL;

    companion object {
        fun fromStored(value: String?): NumberGroupingStyle? =
            entries.firstOrNull { it.name == value }
    }
}

data class CurrencyPreferences(
    val currency: SupportedCurrency = SupportedCurrency.INR,
    val groupingStyle: NumberGroupingStyle = NumberGroupingStyle.INDIAN,
    val showDecimals: Boolean = true,
    val compactSummaries: Boolean = false,
    val baseCurrency: SupportedCurrency = SupportedCurrency.INR,
    val convertAmounts: Boolean = true,
    val exchangeRates: Map<String, Double> = emptyMap(),
    val ratesUpdatedAtMillis: Long? = null,
) {
    val activeExchangeRate: Double?
        get() = when {
            currency == baseCurrency -> 1.0
            !convertAmounts -> null
            else -> exchangeRates[currency.code]?.takeIf { (it > 0.0) && it.isFinite() }
        }

    val isConversionActive: Boolean
        get() = convertAmounts && currency != baseCurrency && activeExchangeRate != null

    val isMissingRate: Boolean
        get() = convertAmounts && currency != baseCurrency && activeExchangeRate == null

    fun convert(amount: BigDecimal): BigDecimal {
        val rate = activeExchangeRate ?: return amount
        if (rate == 1.0) return amount
        return amount.multiply(BigDecimal.valueOf(rate))
    }

    companion object {
        val DEFAULT = CurrencyPreferences()
    }
}

data class ExchangeRateSnapshot(
    val baseCurrency: SupportedCurrency,
    val rates: Map<String, Double>,
    val updatedAtMillis: Long,
)

interface ExchangeRateRepository {
    suspend fun fetchLatestRates(baseCurrency: SupportedCurrency): Result<ExchangeRateSnapshot>
}

interface CurrencyPreferenceRepository {
    val currencyPreferences: Flow<CurrencyPreferences>
    suspend fun setCurrencyPreferences(preferences: CurrencyPreferences)
}

object CurrencyFormatter {
    @Suppress("SpellCheckingInspection")
    private val CRORE = BigDecimal("10000000")
    private val LAKH = BigDecimal("100000")
    private val BILLION = BigDecimal("1000000000")
    private val MILLION = BigDecimal("1000000")
    private val THOUSAND = BigDecimal("1000")

    fun format(
        amount: BigDecimal,
        preferences: CurrencyPreferences = CurrencyPreferences.DEFAULT,
        allowCompact: Boolean = false,
    ): String {
        val converted = preferences.convert(amount)
        val absolute = converted.abs()
        val prefix = if (preferences.currency.usesSpaceAfterSymbol) {
            "${preferences.currency.symbol} "
        } else {
            preferences.currency.symbol
        }
        val formattedNumber = if (allowCompact && preferences.compactSummaries) {
            formatCompact(absolute, preferences.groupingStyle)
                ?: formatStandard(absolute, preferences.groupingStyle, preferences.showDecimals)
        } else {
            formatStandard(absolute, preferences.groupingStyle, preferences.showDecimals)
        }
        return "$prefix$formattedNumber"
    }

    fun formatSigned(
        amount: BigDecimal,
        preferences: CurrencyPreferences = CurrencyPreferences.DEFAULT,
        allowCompact: Boolean = false,
    ): String {
        val converted = preferences.convert(amount)
        return when {
            converted < BigDecimal.ZERO -> "−${format(amount, preferences, allowCompact)}"
            converted > BigDecimal.ZERO -> "+${format(amount, preferences, allowCompact)}"
            else -> format(BigDecimal.ZERO, preferences, allowCompact)
        }
    }

    fun formatExchangeRate(rate: Double): String {
        val scale = when {
            rate < 0.01 -> 6
            rate < 1.0 -> 4
            rate < 100.0 -> 3
            else -> 2
        }
        return BigDecimal.valueOf(rate)
            .setScale(scale, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()
    }

    private fun formatCompact(
        amount: BigDecimal,
        groupingStyle: NumberGroupingStyle,
    ): String? {
        return when (groupingStyle) {
            NumberGroupingStyle.INDIAN -> when {
                amount >= CRORE -> "${formatCompactScaled(amount, CRORE)}Cr"
                amount >= LAKH -> "${formatCompactScaled(amount, LAKH)}L"
                else -> null
            }
            NumberGroupingStyle.INTERNATIONAL -> when {
                amount >= BILLION -> "${formatCompactScaled(amount, BILLION)}B"
                amount >= MILLION -> "${formatCompactScaled(amount, MILLION)}M"
                amount >= THOUSAND -> "${formatCompactScaled(amount, THOUSAND)}K"
                else -> null
            }
        }
    }

    private fun formatCompactScaled(amount: BigDecimal, divisor: BigDecimal): String =
        amount.divide(divisor, 2, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()

    private fun formatStandard(
        amount: BigDecimal,
        groupingStyle: NumberGroupingStyle,
        showDecimals: Boolean,
    ): String {
        val scale = if (showDecimals) 2 else 0
        val rounded = amount.setScale(scale, RoundingMode.HALF_UP).toPlainString()
        val parts = rounded.split('.')
        val groupedInteger = when (groupingStyle) {
            NumberGroupingStyle.INDIAN -> groupIndian(parts[0])
            NumberGroupingStyle.INTERNATIONAL -> groupInternational(parts[0])
        }
        return if (showDecimals && parts.size > 1) {
            "$groupedInteger.${parts[1]}"
        } else {
            groupedInteger
        }
    }

    private fun groupIndian(digits: String): String {
        if (digits.length <= 3) return digits
        val lastThree = digits.takeLast(3)
        val remaining = digits.dropLast(3)
        val groupedPairs = remaining.reversed().chunked(2).joinToString(",").reversed()
        return "$groupedPairs,$lastThree"
    }

    private fun groupInternational(digits: String): String {
        if (digits.length <= 3) return digits
        return digits.reversed().chunked(3).joinToString(",").reversed()
    }
}
