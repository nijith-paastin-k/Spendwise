package com.example.finvault.presentation.utils

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.finvault.BuildConfig
import com.example.finvault.R
import com.example.finvault.domain.model.AppearanceMode
import com.example.finvault.domain.model.AuthRepository
import com.example.finvault.domain.model.BudgetPreferenceRepository
import com.example.finvault.domain.model.BudgetPreferences
import com.example.finvault.domain.model.CategoryPreferences
import com.example.finvault.domain.model.EmiReminderGenerator
import com.example.finvault.domain.model.EmiRepository
import com.example.finvault.domain.model.ImportedTransaction
import com.example.finvault.domain.model.ImportedTransactionType
import com.example.finvault.domain.model.NotificationCategory
import com.example.finvault.domain.model.NotificationMessage
import com.example.finvault.domain.model.NotificationMessageRepository
import com.example.finvault.domain.model.NotificationPreferenceRepository
import com.example.finvault.domain.model.NotificationPreferences
import com.example.finvault.domain.model.PaymentMethodPreferences
import com.example.finvault.domain.model.PaymentMethodType
import com.example.finvault.domain.model.SavingsGoal
import com.example.finvault.domain.model.TrackedBillState
import com.example.finvault.domain.model.Wallet
import com.example.finvault.domain.repository.ImportedTransactionStore
import com.example.finvault.domain.usecase.BudgetAlertEvaluator
import com.example.finvault.presentation.MainActivity
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.math.BigDecimal
import java.math.RoundingMode
import java.security.SecureRandom
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.io.encoding.Base64
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

object AppLog {
    private val isAndroidRuntime: Boolean =
        System.getProperty("java.runtime.name")?.contains("Android", ignoreCase = true) == true ||
            System.getProperty("java.vm.name")?.contains("Dalvik", ignoreCase = true) == true

    fun d(tag: String, message: String) {
        if (BuildConfig.DEBUG && isAndroidRuntime) {
            Log.d(tag, message)
        }
    }

    fun w(tag: String, message: String, throwable: Throwable? = null) {
        if (BuildConfig.DEBUG && isAndroidRuntime) {
            if (throwable != null) {
                Log.w(tag, message, throwable)
            } else {
                Log.w(tag, message)
            }
        }
    }

    fun e(tag: String, message: String, throwable: Throwable? = null) {
        if (BuildConfig.DEBUG && isAndroidRuntime) {
            if (throwable != null) {
                Log.e(tag, message, throwable)
            } else {
                Log.e(tag, message)
            }
        }
    }
}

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

object AccountScopeKey {
    private val INVALID_KEY_CHARS = Regex("""[^a-zA-Z0-9_-]""")

    fun sanitize(accountId: String?): String? {
        val trimmed = accountId?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val cleaned = INVALID_KEY_CHARS.replace(trimmed, "_")
            .trim('_')
            .lowercase(Locale.ROOT)
        return cleaned.takeIf { it.isNotEmpty() }
    }

    fun scopedPreferenceKey(baseKey: String, accountId: String?): String {
        val safe = sanitize(accountId) ?: return baseKey
        return "${baseKey}_$safe"
    }

    fun scopedFileName(prefix: String, extension: String, accountId: String?): String {
        val safe = sanitize(accountId) ?: return "$prefix.$extension"
        return "${prefix}_$safe.$extension"
    }

    fun shouldReadLegacyValue(legacyOwner: String?, accountId: String?): Boolean {
        val current = sanitize(accountId) ?: return false
        val owner = sanitize(legacyOwner) ?: return true
        return owner == current
    }
}

data class CountryDialCode(
    val isoCode: String,
    val name: String,
    val dialCode: String,
    val minDigits: Int = 6,
    val maxDigits: Int = 15
) {
    val flagEmoji: String
        get() {
            val upper = isoCode.uppercase(Locale.ROOT)
            if (upper.length != 2 || !upper.all { it in 'A'..'Z' }) return ""
            val first = REGIONAL_INDICATOR_OFFSET + (upper[0] - 'A')
            val second = REGIONAL_INDICATOR_OFFSET + (upper[1] - 'A')
            return String(Character.toChars(first)) + String(Character.toChars(second))
        }

    private companion object {
        const val REGIONAL_INDICATOR_OFFSET = 0x1F1E6
    }
}

object CountryDialCodes {
    val DEFAULT = CountryDialCode(
        isoCode = "IN",
        name = "India",
        dialCode = "+91",
        minDigits = 10,
        maxDigits = 10
    )

    val ALL: List<CountryDialCode> = listOf(
        DEFAULT,
        CountryDialCode("US", "United States", "+1", minDigits = 10, maxDigits = 10),
        CountryDialCode("GB", "United Kingdom", "+44", minDigits = 10, maxDigits = 10),
        CountryDialCode("AE", "United Arab Emirates", "+971", minDigits = 9, maxDigits = 9),
        CountryDialCode("SG", "Singapore", "+65", minDigits = 8, maxDigits = 8),
        CountryDialCode("AU", "Australia", "+61", minDigits = 9, maxDigits = 9),
        CountryDialCode("CA", "Canada", "+1", minDigits = 10, maxDigits = 10),
        CountryDialCode("DE", "Germany", "+49", minDigits = 10, maxDigits = 11),
        CountryDialCode("FR", "France", "+33", minDigits = 9, maxDigits = 9),
        CountryDialCode("IT", "Italy", "+39", minDigits = 9, maxDigits = 10),
        CountryDialCode("ES", "Spain", "+34", minDigits = 9, maxDigits = 9),
        CountryDialCode("NL", "Netherlands", "+31", minDigits = 9, maxDigits = 9),
        CountryDialCode("CH", "Switzerland", "+41", minDigits = 9, maxDigits = 9),
        CountryDialCode("SE", "Sweden", "+46", minDigits = 9, maxDigits = 9),
        CountryDialCode("NO", "Norway", "+47", minDigits = 8, maxDigits = 8),
        CountryDialCode("DK", "Denmark", "+45", minDigits = 8, maxDigits = 8),
        CountryDialCode("IE", "Ireland", "+353", minDigits = 9, maxDigits = 9),
        CountryDialCode("NZ", "New Zealand", "+64", minDigits = 8, maxDigits = 10),
        CountryDialCode("JP", "Japan", "+81", minDigits = 10, maxDigits = 10),
        CountryDialCode("KR", "South Korea", "+82", minDigits = 9, maxDigits = 10),
        CountryDialCode("CN", "China", "+86", minDigits = 11, maxDigits = 11),
        CountryDialCode("HK", "Hong Kong", "+852", minDigits = 8, maxDigits = 8),
        CountryDialCode("MY", "Malaysia", "+60", minDigits = 9, maxDigits = 10),
        CountryDialCode("TH", "Thailand", "+66", minDigits = 9, maxDigits = 9),
        CountryDialCode("ID", "Indonesia", "+62", minDigits = 9, maxDigits = 12),
        CountryDialCode("PH", "Philippines", "+63", minDigits = 10, maxDigits = 10),
        CountryDialCode("VN", "Vietnam", "+84", minDigits = 9, maxDigits = 10),
        CountryDialCode("BD", "Bangladesh", "+880", minDigits = 10, maxDigits = 10),
        CountryDialCode("LK", "Sri Lanka", "+94", minDigits = 9, maxDigits = 9),
        CountryDialCode("NP", "Nepal", "+977", minDigits = 10, maxDigits = 10),
        CountryDialCode("PK", "Pakistan", "+92", minDigits = 10, maxDigits = 10),
        CountryDialCode("SA", "Saudi Arabia", "+966", minDigits = 9, maxDigits = 9),
        CountryDialCode("QA", "Qatar", "+974", minDigits = 8, maxDigits = 8),
        CountryDialCode("KW", "Kuwait", "+965", minDigits = 8, maxDigits = 8),
        CountryDialCode("OM", "Oman", "+968", minDigits = 8, maxDigits = 8),
        CountryDialCode("BH", "Bahrain", "+973", minDigits = 8, maxDigits = 8),
        CountryDialCode("ZA", "South Africa", "+27", minDigits = 9, maxDigits = 9),
        CountryDialCode("NG", "Nigeria", "+234", minDigits = 10, maxDigits = 10),
        CountryDialCode("KE", "Kenya", "+254", minDigits = 9, maxDigits = 9),
        CountryDialCode("EG", "Egypt", "+20", minDigits = 10, maxDigits = 10),
        CountryDialCode("BR", "Brazil", "+55", minDigits = 10, maxDigits = 11),
        CountryDialCode("MX", "Mexico", "+52", minDigits = 10, maxDigits = 10),
        CountryDialCode("AR", "Argentina", "+54", minDigits = 10, maxDigits = 11),
        CountryDialCode("PL", "Poland", "+48", minDigits = 9, maxDigits = 9),
        CountryDialCode("PT", "Portugal", "+351", minDigits = 9, maxDigits = 9),
        CountryDialCode("TR", "Turkey", "+90", minDigits = 10, maxDigits = 10)
    )

    private val BY_DIAL_CODE_DESC: List<CountryDialCode> =
        ALL.sortedByDescending { it.dialCode.length }

    fun sanitizeLocalDigits(country: CountryDialCode, raw: String): String =
        raw.filter(Char::isDigit).take(country.maxDigits)

    fun isValidLocalNumber(country: CountryDialCode, raw: String): Boolean {
        val trimmed = raw.trim()
        val localDigits = if (trimmed.startsWith("+")) {
            val [resolvedCountry, local] = splitStoredNumber(trimmed)
            val digits = local.filter(Char::isDigit)
            return digits.length in resolvedCountry.minDigits..resolvedCountry.maxDigits
        } else {
            trimmed.filter(Char::isDigit)
        }
        return localDigits.length in country.minDigits..country.maxDigits
    }

    fun splitStoredNumber(raw: String): Pair<CountryDialCode, String> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return DEFAULT to ""
        if (!trimmed.startsWith("+")) return DEFAULT to trimmed
        val digitsOnly = trimmed.filter(Char::isDigit)
        val matched = BY_DIAL_CODE_DESC.firstOrNull { candidate ->
            digitsOnly.startsWith(candidate.dialCode.removePrefix("+"))
        }
        return if (matched != null) {
            val local = digitsOnly.removePrefix(matched.dialCode.removePrefix("+"))
            matched to local
        } else {
            DEFAULT to digitsOnly
        }
    }

    fun formatFullNumber(country: CountryDialCode, localInput: String): String {
        val trimmed = localInput.trim()
        if (trimmed.isEmpty()) return ""
        val digits = trimmed.filter(Char::isDigit)
        if (digits.isEmpty()) return ""
        return if (trimmed.startsWith("+")) {
            "+$digits"
        } else {
            "${country.dialCode}$digits"
        }
    }

    fun matchesMobileNumber(stored: String, input: String): Boolean {
        val storedTrimmed = stored.trim()
        val inputTrimmed = input.trim()
        val storedDigits = storedTrimmed.filter(Char::isDigit)
        val inputDigits = inputTrimmed.filter(Char::isDigit)
        if (storedDigits.isEmpty() || inputDigits.isEmpty()) return false
        if (storedDigits == inputDigits) return true

        val storedHasPrefix = storedTrimmed.startsWith("+")
        val inputHasPrefix = inputTrimmed.startsWith("+")
        if (storedHasPrefix != inputHasPrefix) {
            val [_, storedLocal] = splitStoredNumber(storedTrimmed)
            val [_, inputLocal] = splitStoredNumber(inputTrimmed)
            val storedLocalDigits = storedLocal.filter(Char::isDigit)
            val inputLocalDigits = inputLocal.filter(Char::isDigit)
            return storedLocalDigits.isNotEmpty() && storedLocalDigits == inputLocalDigits
        }
        return false
    }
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

@EntryPoint
@InstallIn(SingletonComponent::class)
interface ExchangeRateRefreshEntryPoint {
    fun currencyPreferenceRepository(): CurrencyPreferenceRepository
    fun exchangeRateRepository(): ExchangeRateRepository
}

class ExchangeRateRefreshWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val entryPoint = EntryPointAccessors.fromApplication(
                applicationContext,
                ExchangeRateRefreshEntryPoint::class.java,
            )
            val prefsRepo = entryPoint.currencyPreferenceRepository()
            val prefs = prefsRepo.currencyPreferences.first()
            if (!shouldRefreshRates(prefs, System.currentTimeMillis())) {
                return Result.success()
            }
            val result = entryPoint.exchangeRateRepository().fetchLatestRates(prefs.baseCurrency)
            result.fold(
                onSuccess = { snapshot ->
                    val latest = prefsRepo.currencyPreferences.first()
                    if (latest.baseCurrency == snapshot.baseCurrency) {
                        prefsRepo.setCurrencyPreferences(
                            latest.copy(
                                exchangeRates = snapshot.rates,
                                ratesUpdatedAtMillis = snapshot.updatedAtMillis,
                            ),
                        )
                    }
                    FinVaultWidgetUpdater.updateAll(applicationContext)
                    Result.success()
                },
                onFailure = { error ->
                    AppLog.w(TAG, "doWork :: Failed refreshing exchange rates", error)
                    Result.retry()
                },
            )
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            AppLog.e(TAG, "doWork :: Unexpected error refreshing exchange rates", exception)
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "RATE REFRESH WORKER"
        private const val PERIODIC_WORK_NAME = "exchange_rate_refresh_periodic"
        const val STALE_AFTER_MILLIS = 23L * 60L * 60L * 1000L

        fun shouldRefreshRates(
            preferences: CurrencyPreferences,
            nowMillis: Long,
        ): Boolean {
            if (!preferences.convertAmounts) return false
            val updatedAt = preferences.ratesUpdatedAtMillis ?: return true
            return preferences.exchangeRates.isEmpty() || (nowMillis - updatedAt) >= STALE_AFTER_MILLIS
        }

        fun schedulePeriodic(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<ExchangeRateRefreshWorker>(
                repeatInterval = 24,
                repeatIntervalTimeUnit = TimeUnit.HOURS,
            )
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface EmiReminderEntryPoint {
    fun authRepository(): AuthRepository
    fun emiRepository(): EmiRepository
    fun importedTransactionStore(): ImportedTransactionStore
    fun budgetPreferenceRepository(): BudgetPreferenceRepository
    fun notificationMessageRepository(): NotificationMessageRepository
    fun notificationPreferenceRepository(): NotificationPreferenceRepository
    fun currencyPreferenceRepository(): CurrencyPreferenceRepository
}

class EmiReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val entryPoint = EntryPointAccessors.fromApplication(
                applicationContext,
                EmiReminderEntryPoint::class.java,
            )
            val today = EmiReminderGenerator.currentUtcDateString()
            val nowMillis = System.currentTimeMillis()
            val plans = entryPoint.emiRepository().plans.first()
            val prefs = entryPoint.notificationPreferenceRepository().notificationPreferences.first()
            val currencyPrefs = entryPoint.currencyPreferenceRepository().currencyPreferences.first()
            val budgetPrefs = entryPoint.budgetPreferenceRepository().budgetPreferences.first()
            val activeAccountId = entryPoint.authRepository().currentAccount.first()?.id
            val transactions = entryPoint.importedTransactionStore().readTransactionsForAccount(activeAccountId)
            val messageRepo = entryPoint.notificationMessageRepository()

            val emiAlerts = EmiReminderGenerator.generate(
                plans = plans,
                asOfDate = today,
                currencyPreferences = currencyPrefs,
                nowMillis = nowMillis,
            )
            val budgetAlerts = BudgetAlertEvaluator.generateThresholdAlerts(
                transactions = transactions,
                budgetPreferences = budgetPrefs,
                asOfDate = today,
                currencyPreferences = currencyPrefs,
                nowMillis = nowMillis,
            )
            val newlyAdded = messageRepo.addMessagesIfAbsent(emiAlerts + budgetAlerts)
            newlyAdded
                .filter { it.category in prefs.enabledCategories }
                .forEach { message ->
                    FinVaultSystemNotifier.postNotification(applicationContext, message)
                }
            Result.success()
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            AppLog.e(TAG, "doWork :: Failed checking EMI and budget reminders", exception)
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "EMI REMINDER WORKER"
        private const val PERIODIC_WORK_NAME = "emi_reminders_periodic"
        private const val IMMEDIATE_WORK_NAME = "emi_reminders_immediate"

        fun schedulePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<EmiReminderWorker>(12, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }

        fun runNow(context: Context) {
            val request = OneTimeWorkRequestBuilder<EmiReminderWorker>().build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                IMMEDIATE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }
    }
}

object FinVaultSystemNotifier {
    const val CHANNEL_ID_EMI_REMINDERS = "finvault_emi_reminders"
    const val CHANNEL_ID_BUDGET_ALERTS = "finvault_budget_alerts"
    const val CHANNEL_ID_BILLS_DUE = "finvault_bills_due"
    const val CHANNEL_ID_WEEKLY_DIGEST = "finvault_weekly_digest"
    const val CHANNEL_ID_SECURITY = "finvault_security"
    const val EXTRA_OPEN_NOTIFICATIONS = "com.example.finvault.extra.OPEN_NOTIFICATIONS"

    private const val ACTION_OPEN_NOTIFICATION = "com.example.finvault.action.OPEN_NOTIFICATION"
    private const val TAG = "FINVAULT NOTIFIER"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channels = listOf(
            NotificationChannel(
                CHANNEL_ID_EMI_REMINDERS,
                context.getString(R.string.notification_channel_emi_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.notification_channel_emi_desc)
            },
            NotificationChannel(
                CHANNEL_ID_BUDGET_ALERTS,
                context.getString(R.string.notification_channel_budget_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = context.getString(R.string.notification_channel_budget_desc)
            },
            NotificationChannel(
                CHANNEL_ID_BILLS_DUE,
                context.getString(R.string.notification_channel_bills_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.notification_channel_bills_desc)
            },
            NotificationChannel(
                CHANNEL_ID_WEEKLY_DIGEST,
                context.getString(R.string.notification_channel_digest_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = context.getString(R.string.notification_channel_digest_desc)
            },
            NotificationChannel(
                CHANNEL_ID_SECURITY,
                context.getString(R.string.notification_channel_security_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = context.getString(R.string.notification_channel_security_desc)
            },
        )
        manager.createNotificationChannels(channels)
    }

    fun channelIdFor(messageId: String): String = when {
        messageId.startsWith("budget_alert_") -> CHANNEL_ID_BUDGET_ALERTS
        messageId.startsWith("emi_") -> CHANNEL_ID_EMI_REMINDERS
        messageId.startsWith("bill_") -> CHANNEL_ID_BILLS_DUE
        messageId.startsWith("digest_") -> CHANNEL_ID_WEEKLY_DIGEST
        else -> CHANNEL_ID_EMI_REMINDERS
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    @SuppressLint("MissingPermission")
    fun postNotification(context: Context, message: NotificationMessage) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val channelId = channelIdFor(message.id)
        val priority = when (channelId) {
            CHANNEL_ID_BUDGET_ALERTS -> NotificationCompat.PRIORITY_HIGH
            CHANNEL_ID_WEEKLY_DIGEST -> NotificationCompat.PRIORITY_LOW
            else -> NotificationCompat.PRIORITY_DEFAULT
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN_NOTIFICATION
            data = "finvault://notification/${Uri.encode(message.id)}".toUri()
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            when {
                message.id.startsWith("budget_alert_") ->
                    putExtra(FinVaultLaunchExtras.EXTRA_OPEN_ANALYSIS, true)
                message.id.startsWith("emi_") ->
                    putExtra(FinVaultLaunchExtras.EXTRA_OPEN_EMIS, true)
                else ->
                    putExtra(EXTRA_OPEN_NOTIFICATIONS, true)
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            message.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_bell)
            .setContentTitle(message.title)
            .setContentText(message.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message.body))
            .setPriority(priority)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(message.id.hashCode(), notification)
        } catch (securityException: SecurityException) {
            AppLog.e(TAG, "postNotification :: Notification permission denied", securityException)
        }
    }

    @SuppressLint("MissingPermission")
    fun postDevPasswordResetNotification(
        context: Context,
        title: String,
        body: String,
        deepLink: String? = null,
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val intent = if (!deepLink.isNullOrBlank()) {
            Intent(Intent.ACTION_VIEW, deepLink.toUri(), context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        } else {
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        }
        val notificationId = if (!deepLink.isNullOrBlank()) 990_002 else 990_001
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_SECURITY)
            .setSmallIcon(R.drawable.ic_notification_bell)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (securityException: SecurityException) {
            AppLog.e(TAG, "postDevPasswordResetNotification :: Notification permission denied", securityException)
        }
    }
}

data class FinVaultBackupPayload(
    val transactions: List<ImportedTransaction>,
    val sourceName: String?,
    val emiPlans: List<EmiPlan>,
    val categoryPreferences: CategoryPreferences,
    val paymentMethodPreferences: PaymentMethodPreferences,
    val notificationPreferences: NotificationPreferences,
    val budgetPreferences: BudgetPreferences = BudgetPreferences.DEFAULT,
    val wallets: List<Wallet> = emptyList(),
    val savingsGoals: List<SavingsGoal> = emptyList(),
    val trackedBillStates: Map<String, TrackedBillState> = emptyMap(),
    val currencyPreferences: CurrencyPreferences? = null,
    val themeMode: AppearanceMode? = null,
)

enum class BackupErrorReason {
    EMPTY_PASSWORD,
    PASSWORD_TOO_SHORT,
    INVALID_FORMAT,
    WRONG_PASSWORD,
    UNSUPPORTED_VERSION,
}

class FinVaultBackupException(
    val reason: BackupErrorReason,
    cause: Throwable? = null,
) : Exception(reason.name, cause)

@Singleton
class FinVaultBackupManager @Inject constructor() {
    fun createEncryptedBackup(payload: FinVaultBackupPayload, password: String): String {
        validatePasswordForCreate(password)
        val plaintext = encodePayload(payload)
        return encryptJson(plaintext, password)
    }

    fun restoreEncryptedBackup(envelopeJson: String, password: String): FinVaultBackupPayload {
        if (password.isBlank()) {
            throw FinVaultBackupException(BackupErrorReason.EMPTY_PASSWORD)
        }
        val plaintext = decryptJson(envelopeJson, password)
        return decodePayload(plaintext)
    }

    internal data class EncryptedEnvelope(
        val iterations: Int,
        val saltBase64: String,
        val ivBase64: String,
        val ciphertextBase64: String,
    )

    internal fun encryptBytes(plaintext: ByteArray, password: String): EncryptedEnvelope {
        validatePasswordForCreate(password)
        val random = SecureRandom()
        val salt = ByteArray(SALT_LENGTH_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_LENGTH_BYTES).also(random::nextBytes)
        val key = deriveKey(password, salt, PBKDF2_ITERATIONS)
        val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION).apply {
            init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        }
        val ciphertext = cipher.doFinal(plaintext)
        return EncryptedEnvelope(
            iterations = PBKDF2_ITERATIONS,
            saltBase64 = Base64.encode(salt),
            ivBase64 = Base64.encode(iv),
            ciphertextBase64 = Base64.encode(ciphertext),
        )
    }

    internal fun decryptBytes(envelope: EncryptedEnvelope, password: String): ByteArray {
        if (password.isBlank()) {
            throw FinVaultBackupException(BackupErrorReason.EMPTY_PASSWORD)
        }
        if (envelope.iterations !in MIN_ITERATIONS..MAX_ITERATIONS) {
            throw FinVaultBackupException(BackupErrorReason.INVALID_FORMAT)
        }
        val salt = runCatching { Base64.decode(envelope.saltBase64) }
            .getOrElse { error -> throw FinVaultBackupException(BackupErrorReason.INVALID_FORMAT, error) }
        val iv = runCatching { Base64.decode(envelope.ivBase64) }
            .getOrElse { error -> throw FinVaultBackupException(BackupErrorReason.INVALID_FORMAT, error) }
        val ciphertext = runCatching { Base64.decode(envelope.ciphertextBase64) }
            .getOrElse { error -> throw FinVaultBackupException(BackupErrorReason.INVALID_FORMAT, error) }
        val key = deriveKey(password, salt, envelope.iterations)
        val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION).apply {
            init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        }
        return try {
            cipher.doFinal(ciphertext)
        } catch (exception: AEADBadTagException) {
            AppLog.e("BACKUP MANAGER", "decryptBytes :: Wrong password or tampered backup", exception)
            throw FinVaultBackupException(BackupErrorReason.WRONG_PASSWORD, exception)
        } catch (exception: Exception) {
            AppLog.e("BACKUP MANAGER", "decryptBytes :: Failed decrypting backup", exception)
            throw FinVaultBackupException(BackupErrorReason.INVALID_FORMAT, exception)
        }
    }

    internal fun encryptJson(plaintext: String, password: String): String {
        val envelope = encryptBytes(plaintext.toByteArray(Charsets.UTF_8), password)
        return JSONObject().apply {
            put("format", FORMAT_IDENTIFIER)
            put("version", BACKUP_VERSION)
            put("iterations", envelope.iterations)
            put("salt", envelope.saltBase64)
            put("iv", envelope.ivBase64)
            put("ciphertext", envelope.ciphertextBase64)
        }.toString()
    }

    internal fun decryptJson(envelopeJson: String, password: String): String {
        if (password.isBlank()) {
            throw FinVaultBackupException(BackupErrorReason.EMPTY_PASSWORD)
        }
        val json = try {
            JSONObject(envelopeJson)
        } catch (exception: JSONException) {
            AppLog.e("BACKUP MANAGER", "decryptJson :: Invalid backup envelope JSON", exception)
            throw FinVaultBackupException(BackupErrorReason.INVALID_FORMAT, exception)
        }
        val format = json.optString("format")
        if (format != FORMAT_IDENTIFIER && format != LEGACY_FORMAT_IDENTIFIER) {
            throw FinVaultBackupException(BackupErrorReason.INVALID_FORMAT)
        }
        val version = json.optInt("version", -1)
        if (version !in MIN_SUPPORTED_BACKUP_VERSION..BACKUP_VERSION) {
            throw FinVaultBackupException(BackupErrorReason.UNSUPPORTED_VERSION)
        }
        val envelope = EncryptedEnvelope(
            iterations = json.optInt("iterations", LEGACY_PBKDF2_ITERATIONS),
            saltBase64 = json.optString("salt"),
            ivBase64 = json.optString("iv"),
            ciphertextBase64 = json.optString("ciphertext"),
        )
        return String(decryptBytes(envelope, password), Charsets.UTF_8)
    }

    internal fun encodePayload(payload: FinVaultBackupPayload): String {
        val transactionsArray = JSONArray()
        payload.transactions.forEach { tx ->
            transactionsArray.put(
                JSONObject().apply {
                    put("id", tx.id)
                    put("date", tx.date)
                    put("description", tx.description)
                    put("amount", tx.amount.toPlainString())
                    put("type", tx.type.name)
                    if (tx.notes.isNotBlank()) put("notes", tx.notes)
                    if (tx.tags.isNotEmpty()) put("tags", JSONArray(tx.tags))
                    tx.paymentMethod?.takeIf { it.isNotBlank() }?.let { put("paymentMethod", it) }
                    tx.categoryOverride?.takeIf { it.isNotBlank() }?.let { put("categoryOverride", it) }
                    tx.walletId?.takeIf { it.isNotBlank() }?.let { put("walletId", it) }
                },
            )
        }
        val emiArray = JSONArray()
        payload.emiPlans.forEach { plan ->
            emiArray.put(
                JSONObject().apply {
                    put("id", plan.id)
                    put("name", plan.name)
                    put("lender", plan.lender)
                    put("monthlyAmount", plan.monthlyAmount.toPlainString())
                    put("totalInstallments", plan.totalInstallments)
                    put("paidInstallments", plan.paidInstallments)
                    put("nextDueDate", plan.nextDueDate)
                    put("notes", plan.notes)
                    put("emiType", plan.emiType)
                    put("totalLoanAmount", plan.totalLoanAmount.toPlainString())
                    put("currentOutstanding", plan.currentOutstanding.toPlainString())
                    put("interestRatePerMonth", plan.interestRatePerMonth.toPlainString())
                    put("interestRatePerAnnum", plan.interestRatePerAnnum.toPlainString())
                    put("startedDate", plan.startedDate)
                    put("scheduleDocumentId", plan.scheduleDocumentId)
                    put("scheduleDocumentName", plan.scheduleDocumentName)
                    if (plan.scheduleInstallments.isNotEmpty()) {
                        put(
                            "scheduleInstallments",
                            LocalEmiDataStore.encodeScheduleInstallments(
                                plan.scheduleInstallments,
                            ),
                        )
                    }
                },
            )
        }
        val paymentMethodsObject = JSONObject().apply {
            put(
                "enabled",
                JSONArray(payload.paymentMethodPreferences.enabledMethods.map { it.name }),
            )
            put("default", payload.paymentMethodPreferences.defaultMethod.name)
        }
        val notificationsArray = JSONArray(
            payload.notificationPreferences.enabledCategories.map { it.name },
        )
        return JSONObject().apply {
            if (!payload.sourceName.isNullOrBlank()) {
                put("sourceName", payload.sourceName)
            }
            put("transactions", transactionsArray)
            put("emiPlans", emiArray)
            put("categoryPreferences", CategoryPreferenceDataStore.encodePreferences(payload.categoryPreferences))
            put("budgetPreferences", BudgetPreferenceDataStore.encodePreferences(payload.budgetPreferences))
            put("paymentMethods", paymentMethodsObject)
            put("notificationCategories", notificationsArray)
            if (payload.wallets.isNotEmpty()) {
                put("wallets", WalletDataStore.encodeWallets(payload.wallets))
            }
            if (payload.savingsGoals.isNotEmpty()) {
                put("savingsGoals", SavingsGoalDataStore.encodeGoals(payload.savingsGoals))
            }
            if (payload.trackedBillStates.isNotEmpty()) {
                put("trackedBillStates", TrackedBillsDataStore.encodeStates(payload.trackedBillStates))
            }
            payload.currencyPreferences?.let { currency ->
                put(
                    "currencyPreferences",
                    JSONObject().apply {
                        put("currencyCode", currency.currency.code)
                        put("baseCurrencyCode", currency.baseCurrency.code)
                        put("groupingStyle", currency.groupingStyle.name)
                        put("showDecimals", currency.showDecimals)
                        put("compactSummaries", currency.compactSummaries)
                        put("convertAmounts", currency.convertAmounts)
                    },
                )
            }
            payload.themeMode?.let { mode ->
                put("themeMode", mode.name)
            }
        }.toString()
    }

    internal fun decodePayload(plaintext: String): FinVaultBackupPayload {
        val root = try {
            JSONObject(plaintext)
        } catch (exception: JSONException) {
            AppLog.e("BACKUP MANAGER", "decodePayload :: Invalid backup payload JSON", exception)
            throw FinVaultBackupException(BackupErrorReason.INVALID_FORMAT, exception)
        }
        val sourceName = root.optString("sourceName").takeIf { it.isNotBlank() }
        val transactionsArray = root.optJSONArray("transactions") ?: JSONArray()
        val transactions = buildList {
            for (index in 0 until transactionsArray.length()) {
                val obj = transactionsArray.optJSONObject(index) ?: continue
                val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                val date = obj.optString("date").takeIf { it.isNotBlank() } ?: continue
                val description = obj.optString("description")
                val amount = obj.optString("amount").toBigDecimalOrNull() ?: continue
                val type = runCatching {
                    ImportedTransactionType.valueOf(obj.optString("type"))
                }.getOrNull() ?: continue
                val notes = obj.optString("notes")
                val tagsArray = obj.optJSONArray("tags")
                val tags = if (tagsArray != null) {
                    buildList {
                        for (tagIndex in 0 until tagsArray.length()) {
                            tagsArray.optString(tagIndex).takeIf { it.isNotBlank() }?.let(::add)
                        }
                    }
                } else {
                    emptyList()
                }
                val paymentMethod = obj.optString("paymentMethod").takeIf { it.isNotBlank() }
                val categoryOverride = obj.optString("categoryOverride").takeIf { it.isNotBlank() }
                val walletId = obj.optString("walletId").takeIf { it.isNotBlank() }
                add(
                    ImportedTransaction(
                        id = id,
                        date = date,
                        description = description,
                        amount = amount,
                        type = type,
                        notes = notes,
                        tags = tags,
                        paymentMethod = paymentMethod,
                        categoryOverride = categoryOverride,
                        walletId = walletId,
                    ),
                )
            }
        }
        val emiArray = root.optJSONArray("emiPlans") ?: JSONArray()
        val emiPlans = buildList {
            for (index in 0 until emiArray.length()) {
                val obj = emiArray.optJSONObject(index) ?: continue
                val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                val name = obj.optString("name").takeIf { it.isNotBlank() } ?: continue
                val monthly = obj.optString("monthlyAmount").toBigDecimalOrNull() ?: continue
                add(
                    EmiPlan(
                        id = id,
                        name = name,
                        lender = obj.optString("lender"),
                        monthlyAmount = monthly,
                        totalInstallments = obj.optInt("totalInstallments", 0),
                        paidInstallments = obj.optInt("paidInstallments", 0),
                        nextDueDate = obj.optString("nextDueDate"),
                        notes = obj.optString("notes"),
                        emiType = obj.optString("emiType"),
                        totalLoanAmount = obj.optString("totalLoanAmount").toBigDecimalOrNull() ?: BigDecimal.ZERO,
                        currentOutstanding = obj.optString("currentOutstanding").toBigDecimalOrNull() ?: BigDecimal.ZERO,
                        interestRatePerMonth = obj.optString("interestRatePerMonth").toBigDecimalOrNull() ?: BigDecimal.ZERO,
                        interestRatePerAnnum = obj.optString("interestRatePerAnnum").toBigDecimalOrNull() ?: BigDecimal.ZERO,
                        startedDate = obj.optString("startedDate"),
                        scheduleInstallments = LocalEmiDataStore.decodeScheduleInstallments(
                            obj.optJSONArray("scheduleInstallments"),
                        ),
                        scheduleDocumentId = obj.optString("scheduleDocumentId"),
                        scheduleDocumentName = obj.optString("scheduleDocumentName"),
                    ),
                )
            }
        }
        val categoryPrefs = CategoryPreferenceDataStore.decodePreferences(
            root.optString("categoryPreferences").takeIf { it.isNotBlank() },
        )
        val budgetPrefs = BudgetPreferenceDataStore.decodePreferences(
            root.optString("budgetPreferences").takeIf { it.isNotBlank() },
        )
        val paymentObj = root.optJSONObject("paymentMethods")
        val enabledMethods = paymentObj?.optJSONArray("enabled")?.let { arr ->
            buildSet {
                for (index in 0 until arr.length()) {
                    PaymentMethodType.fromStored(arr.optString(index))?.let(::add)
                }
            }
        }.orEmpty().ifEmpty { PaymentMethodType.entries.toSet() }
        val defaultMethod = PaymentMethodType.fromStored(paymentObj?.optString("default"))
            ?.takeIf { it in enabledMethods }
            ?: PaymentMethodType.entries.first { it in enabledMethods }
        val paymentPrefs = PaymentMethodPreferences(
            enabledMethods = enabledMethods,
            defaultMethod = defaultMethod,
        )
        val notifArray = root.optJSONArray("notificationCategories")
        val enabledCategories = if (notifArray != null) {
            buildSet {
                for (index in 0 until notifArray.length()) {
                    NotificationCategory.fromStored(notifArray.optString(index))?.let(::add)
                }
            }
        } else {
            NotificationCategory.entries.toSet()
        }
        val notificationPrefs = NotificationPreferences(enabledCategories = enabledCategories)
        val wallets = WalletDataStore.decodeWallets(
            root.optString("wallets").takeIf { it.isNotBlank() },
        )
        val savingsGoals = SavingsGoalDataStore.decodeGoals(
            root.optString("savingsGoals").takeIf { it.isNotBlank() },
        )
        val trackedBillStates = TrackedBillsDataStore.decodeStates(
            root.optString("trackedBillStates").takeIf { it.isNotBlank() },
        )
        val currencyPreferences = root.optJSONObject("currencyPreferences")?.let { currencyObj ->
            val currency = SupportedCurrency.fromCode(currencyObj.optString("currencyCode"))
            val baseCurrency = SupportedCurrency.fromCode(currencyObj.optString("baseCurrencyCode"))
            val grouping = NumberGroupingStyle.fromStored(currencyObj.optString("groupingStyle"))
                ?: currency.defaultGrouping
            CurrencyPreferences(
                currency = currency,
                groupingStyle = grouping,
                showDecimals = currencyObj.optBoolean("showDecimals", true),
                compactSummaries = currencyObj.optBoolean("compactSummaries", false),
                baseCurrency = baseCurrency,
                convertAmounts = currencyObj.optBoolean("convertAmounts", true),
            )
        }
        val themeMode = root.optString("themeMode")
            .takeIf { it.isNotBlank() }
            ?.let { raw -> AppearanceMode.entries.firstOrNull { it.name == raw } }

        return FinVaultBackupPayload(
            transactions = transactions,
            sourceName = sourceName,
            emiPlans = emiPlans,
            categoryPreferences = categoryPrefs,
            paymentMethodPreferences = paymentPrefs,
            notificationPreferences = notificationPrefs,
            budgetPreferences = budgetPrefs,
            wallets = wallets,
            savingsGoals = savingsGoals,
            trackedBillStates = trackedBillStates,
            currencyPreferences = currencyPreferences,
            themeMode = themeMode,
        )
    }

    private fun validatePasswordForCreate(password: String) {
        if (password.isBlank()) {
            throw FinVaultBackupException(BackupErrorReason.EMPTY_PASSWORD)
        }
        if (password.length < MIN_PASSWORD_LENGTH) {
            throw FinVaultBackupException(BackupErrorReason.PASSWORD_TOO_SHORT)
        }
    }

    private fun deriveKey(password: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, KEY_BITS)
        val factory = SecretKeyFactory.getInstance(KEY_DERIVATION_ALGORITHM)
        val encoded = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(encoded, "AES")
    }

    companion object {
        const val MIN_PASSWORD_LENGTH = 6
        const val BACKUP_VERSION = 2
        private const val MIN_SUPPORTED_BACKUP_VERSION = 1
        private const val FORMAT_IDENTIFIER = "finvault-backup"
        private const val LEGACY_FORMAT_IDENTIFIER = "spendwise-backup"
        @Suppress("SpellCheckingInspection")
        private const val PBKDF2_ITERATIONS = 600_000
        private const val LEGACY_PBKDF2_ITERATIONS = 120_000
        private const val MIN_ITERATIONS = 10_000
        private const val MAX_ITERATIONS = 1_000_000
        private const val SALT_LENGTH_BYTES = 16
        private const val IV_LENGTH_BYTES = 12
        private const val KEY_BITS = 256
        private const val GCM_TAG_BITS = 128
        @Suppress("SpellCheckingInspection")
        private const val KEY_DERIVATION_ALGORITHM = "PBKDF2WithHmacSHA256"
        private const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
