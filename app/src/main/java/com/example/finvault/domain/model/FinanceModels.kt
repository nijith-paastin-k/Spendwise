package com.example.finvault.domain.model

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.Flow

enum class WalletType(val label: String) {
    BANK("Bank"),
    CASH("Cash"),
    UPI("UPI"),
    CREDIT_CARD("Credit Card");

    companion object {
        fun fromStored(value: String?): WalletType =
            entries.firstOrNull { it.name == value } ?: BANK
    }
}

data class Wallet(
    val id: String,
    val name: String,
    val type: WalletType,
    val openingBalance: BigDecimal = BigDecimal.ZERO,
    val creditLimit: BigDecimal? = null,
    val billingDay: Int? = null,
)

data class WalletSummary(
    val wallet: Wallet,
    val currentBalance: BigDecimal,
    val totalCredits: BigDecimal,
    val totalDebits: BigDecimal,
    val transactionCount: Int,
    val creditUtilizationPercent: Int?,
)

object WalletCalculations {
    fun summarize(
        wallets: List<Wallet>,
        transactions: List<ImportedTransaction>,
    ): List<WalletSummary> {
        if (wallets.isEmpty()) return emptyList()
        val grouped = transactions.groupBy { it.walletId }
        return wallets.map { wallet ->
            val walletTxs = grouped[wallet.id].orEmpty()
            val credits = walletTxs
                .filter { it.type == ImportedTransactionType.CREDIT }
                .fold(BigDecimal.ZERO) { acc, tx -> acc + tx.amount }
            val debits = walletTxs
                .filter { it.type == ImportedTransactionType.DEBIT }
                .fold(BigDecimal.ZERO) { acc, tx -> acc + tx.amount }
            val balance = if (wallet.type == WalletType.CREDIT_CARD) {
                (wallet.openingBalance + debits - credits).coerceAtLeast(BigDecimal.ZERO)
            } else {
                wallet.openingBalance + credits - debits
            }
            val limit = wallet.creditLimit?.takeIf { it > BigDecimal.ZERO }
            val utilization = if (wallet.type == WalletType.CREDIT_CARD && limit != null) {
                balance
                    .multiply(BigDecimal(100))
                    .divide(limit, 0, RoundingMode.HALF_UP)
                    .toInt()
                    .coerceIn(0, 999)
            } else {
                null
            }
            WalletSummary(
                wallet = wallet,
                currentBalance = balance,
                totalCredits = credits,
                totalDebits = debits,
                transactionCount = walletTxs.size,
                creditUtilizationPercent = utilization,
            )
        }
    }

    fun totalNetBalance(summaries: List<WalletSummary>): BigDecimal =
        summaries.fold(BigDecimal.ZERO) { acc, summary ->
            if (summary.wallet.type == WalletType.CREDIT_CARD) {
                acc - summary.currentBalance
            } else {
                acc + summary.currentBalance
            }
        }

    fun unassignedCount(
        wallets: List<Wallet>,
        transactions: List<ImportedTransaction>,
    ): Int {
        val validIds = wallets.mapTo(HashSet()) { it.id }
        return transactions.count { tx -> tx.walletId == null || tx.walletId !in validIds }
    }
}

interface WalletRepository {
    val wallets: Flow<List<Wallet>>
    suspend fun saveWallet(wallet: Wallet)
    suspend fun deleteWallet(walletId: String)
}

data class SavingsGoal(
    val id: String,
    val name: String,
    val targetAmount: BigDecimal,
    val savedAmount: BigDecimal = BigDecimal.ZERO,
    val targetDate: String = "",
) {
    val remainingAmount: BigDecimal
        get() = (targetAmount - savedAmount).coerceAtLeast(BigDecimal.ZERO)

    val progressFraction: Float
        get() = if (targetAmount > BigDecimal.ZERO) {
            savedAmount
                .coerceAtLeast(BigDecimal.ZERO)
                .divide(targetAmount, 4, RoundingMode.HALF_UP)
                .toFloat()
                .coerceIn(0f, 1f)
        } else {
            0f
        }

    val isCompleted: Boolean
        get() = targetAmount > BigDecimal.ZERO && savedAmount >= targetAmount

    fun suggestedMonthlyContribution(asOfDate: String): BigDecimal? {
        if (isCompleted || targetDate.length != 10) return null
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
            isLenient = false
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val start = parser.parse(asOfDate, ParsePosition(0)) ?: return null
        val target = parser.parse(targetDate, ParsePosition(0)) ?: return null
        val daysLeft = TimeUnit.MILLISECONDS.toDays(target.time - start.time)
        if (daysLeft <= 0L) return remainingAmount
        val monthsLeft = BigDecimal(daysLeft)
            .divide(BigDecimal("30.4375"), 2, RoundingMode.HALF_UP)
            .coerceAtLeast(BigDecimal.ONE)
        return remainingAmount.divide(monthsLeft, 2, RoundingMode.HALF_UP)
    }
}

interface SavingsGoalRepository {
    val goals: Flow<List<SavingsGoal>>
    suspend fun saveGoal(goal: SavingsGoal)
    suspend fun contribute(goalId: String, amount: BigDecimal)
    suspend fun deleteGoal(goalId: String)
}

enum class VaultDocumentType(
    val defaultTitle: String,
    val masksByDefault: Boolean,
) {
    AADHAAR("Aadhaar Card", masksByDefault = true),
    PAN("PAN Card", masksByDefault = true),
    CREDIT_CARD("Credit Card", masksByDefault = true),
    DEBIT_CARD("Debit Card", masksByDefault = true),
    BANK_ACCOUNT("Bank Account", masksByDefault = true),
    VEHICLE_RC("Vehicle RC", masksByDefault = false),
    DRIVING_LICENCE("Driving Licence", masksByDefault = true),
    BIRTH_CERTIFICATE("Birth Certificate", masksByDefault = true),
    SSLC_MARKSHEET("SSLC Marksheet", masksByDefault = true),
    HSC_MARKSHEET("HSC Marksheet", masksByDefault = true),
    TRANSFER_CERTIFICATE("Transfer Certificate", masksByDefault = true),
    SEMESTER_MARKSHEET("Semester Marksheet", masksByDefault = true),
    CONSOLIDATED_MARKSHEET("Consolidated Marksheet", masksByDefault = true),
    COURSE_COMPLETION_CERTIFICATE("Course Completion Certificate", masksByDefault = true),
    DEGREE_CERTIFICATE("Degree Certificate", masksByDefault = true),
    OTHER("Document", masksByDefault = true);

    val isBankCard: Boolean
        get() = this == CREDIT_CARD || this == DEBIT_CARD

    val isBankAccount: Boolean
        get() = this == BANK_ACCOUNT

    companion object {
        fun fromNameOrDefault(name: String?): VaultDocumentType =
            entries.firstOrNull { it.name == name } ?: OTHER
    }
}

data class VaultDocument(
    val id: String,
    val type: VaultDocumentType,
    val title: String,
    val holderName: String,
    val documentNumber: String,
    val secondaryLabel: String = "",
    val issueOrDob: String = "",
    val address: String = "",
    val expiryDate: String = "",
    val networkOrVariant: String = "",
    val chassisNumber: String = "",
    val engineNumber: String = "",
    val vehicleSpecifications: String = "",
    val attachmentBase64: String = "",
    val notes: String = "",
    val ifscCode: String = "",
    val branchName: String = "",
    val upiId: String = "",
    val customerId: String = "",
    val motherName: String = "",
    val fatherName: String = "",
    val motherUid: String = "",
    val fatherUid: String = "",
    val permanentAddress: String = "",
    val dateOfIssue: String = "",
    val birthDateWords: String = "",
    val birthIssuingOffice: String = "",
    val hscSerialNumber: String = "",
    val hscDateOfBirth: String = "",
    val hscTmrCodeDate: String = "",
    val hscMedium: String = "",
    val hscGroupCode: String = "",
    val hscTotalMarks: String = "",
    val hscTotalMarksWords: String = "",
    val hscResult: String = "",
    val hscSubjectsText: String = "",
    val sslcExamNo: String = "",
    val dlStateCode: String = "",
    val dlValidityTr: String = "",
    val dlFirstIssueDate: String = "",
    val dlBloodGroup: String = "",
    val dlOrganDonor: String = "",
    val dlAdpvehNo: String = "",
    val dlHazardousValidity: String = "",
    val dlHillValidity: String = "",
    val dlEmergencyContact: String = "",
    val dlClassesText: String = "",
    val rcOwnerSerial: String = "",
    val rcOwnership: String = "",
    val rcEmissionNorms: String = "",
    val rcBodyType: String = "",
    val rcColor: String = "",
    val rcSeatingCapacity: String = "",
    val rcUnladenWeight: String = "",
    val rcCubicCapHpWheelBase: String = "",
    val rcMfgMonthYear: String = "",
    val rcCylinders: String = "",
    val rcFinancier: String = "",
    val rcAuthority: String = "",
    val bankNominationStatus: String = "",
    val bankModeOfOperation: String = "",
    val bankAccountVariant: String = "",
    val cardTier: String = "",
    val cardHelpline: String = "",
    val cardWebsite: String = "",
    val cardBillingInfo: String = "",
    val panReturnNote: String = "",
    val panContactInfo: String = "",
    val aadhaarEnrolmentNo: String = "",
    val aadhaarMobile: String = "",
    val tcAdmissionNo: String = "",
    val tcInstitutionSubtitle: String = "",
    val tcInstitutionPhone: String = "",
    val tcNationalityReligionCaste: String = "",
    val tcDateOfAdmission: String = "",
    val tcDateOfLeaving: String = "",
    val tcClassStudying: String = "",
    val tcQualifiedForPromotion: String = "",
    val tcFeesPaid: String = "",
    val tcReasonForLeaving: String = "",
    val tcConductAndCharacter: String = "",
    val tcStation: String = "",
    val tcIssueDate: String = "",
    val semFolioNo: String = "",
    val semInstitutionSubtitle: String = "",
    val semExamHeading: String = "",
    val semGender: String = "",
    val semPublicationDate: String = "",
    val semRegulations: String = "",
    val semCurrentSemester: String = "",
    val semCreditsRegistered: String = "",
    val semCreditsEarned: String = "",
    val semGradePointsEarned: String = "",
    val semCumulativeCredits: String = "",
    val semCgpa: String = "",
    val semMediumOfInstruction: String = "",
    val semDate: String = "",
    val ccAuthorityName: String = "",
    val ccAuthorityTitle: String = "",
    val ccContactEmail: String = "",
    val ccCustomBody: String = "",
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

data class SemCourseRow(
    val sem: String = "",
    val code: String = "",
    val title: String = "",
    val credits: String = "",
    val grade: String = "",
    val gradePoint: String = "",
    val result: String = "",
)

data class HscSubjectRow(
    val subject: String,
    val theory: String = "",
    val practical: String = "",
    val total: String = "",
    val words: String = "",
    val result: String = "",
)

data class DlClassRow(
    val code: String,
    val issuedBy: String = "",
    val dateOfIssue: String = "",
    val category: String = "",
    val badgeNumber: String = "",
    val badgeDate: String = "",
    val badgeIssuedBy: String = "",
)

object VaultDocumentFormatter {
    private const val GROUP_SIZE = 4
    private const val VISIBLE_SUFFIX = 4

    fun formatNumber(
        type: VaultDocumentType,
        rawNumber: String,
        revealed: Boolean,
    ): String {
        val trimmed = rawNumber.trim()
        if (trimmed.isEmpty()) return ""
        return when (type) {
            VaultDocumentType.AADHAAR -> formatGrouped(
                digitsOnly = trimmed.filter(Char::isDigit).ifEmpty { trimmed.filterNot(Char::isWhitespace) },
                maskChar = 'X',
                revealed = revealed,
            )
            VaultDocumentType.PAN -> {
                val compact = trimmed.filterNot(Char::isWhitespace).uppercase(Locale.ROOT)
                if (revealed || compact.length <= 5) {
                    compact
                } else {
                    "X".repeat(compact.length - 5) + compact.takeLast(5)
                }
            }
            VaultDocumentType.CREDIT_CARD,
            VaultDocumentType.DEBIT_CARD -> formatGrouped(
                digitsOnly = trimmed.filter(Char::isDigit).ifEmpty { trimmed.filterNot(Char::isWhitespace) },
                maskChar = '•',
                revealed = revealed,
            )
            VaultDocumentType.BANK_ACCOUNT -> {
                val compact = trimmed.filterNot(Char::isWhitespace).uppercase(Locale.ROOT)
                if (revealed || compact.length <= 4) {
                    compact
                } else {
                    "•".repeat(compact.length - 4) + compact.takeLast(4)
                }
            }
            VaultDocumentType.VEHICLE_RC -> {
                val upper = trimmed.uppercase(Locale.ROOT)
                if (revealed || !type.masksByDefault) upper else maskGeneric(upper, visibleSuffix = 4)
            }
            VaultDocumentType.DRIVING_LICENCE,
            VaultDocumentType.BIRTH_CERTIFICATE,
            VaultDocumentType.SSLC_MARKSHEET,
            VaultDocumentType.HSC_MARKSHEET,
            VaultDocumentType.TRANSFER_CERTIFICATE,
            VaultDocumentType.SEMESTER_MARKSHEET,
            VaultDocumentType.CONSOLIDATED_MARKSHEET,
            VaultDocumentType.COURSE_COMPLETION_CERTIFICATE,
            VaultDocumentType.DEGREE_CERTIFICATE,
            VaultDocumentType.OTHER -> {
                val upper = trimmed.uppercase(Locale.ROOT)
                if (revealed) upper else maskGeneric(upper, visibleSuffix = 4)
            }
        }
    }

    fun formatCustomerId(rawCustomerId: String, revealed: Boolean): String {
        val trimmed = rawCustomerId.trim()
        if (trimmed.isEmpty()) return ""
        val upper = trimmed.uppercase(Locale.ROOT)
        return if (revealed) upper else maskGeneric(upper, visibleSuffix = 3)
    }

    fun parseHscSubjects(raw: String): List<HscSubjectRow> =
        raw.lineSequence()
            .map(String::trim)
            .filter(String::isNotEmpty)
            .map { line ->
                val parts = line.split('|').map(String::trim)
                HscSubjectRow(
                    subject = parts.getOrNull(0).orEmpty(),
                    theory = parts.getOrNull(1).orEmpty(),
                    practical = parts.getOrNull(2).orEmpty(),
                    total = parts.getOrNull(3).orEmpty(),
                    words = parts.getOrNull(4).orEmpty(),
                    result = parts.getOrNull(5).orEmpty(),
                )
            }
            .filter { it.subject.isNotEmpty() }
            .toList()

    fun formatHscSubjects(rows: List<HscSubjectRow>): String =
        rows.mapNotNull { row ->
            val fields = listOf(
                row.subject.trim(),
                row.theory.trim(),
                row.practical.trim(),
                row.total.trim(),
                row.words.trim(),
                row.result.trim(),
            )
            if (fields.all(String::isEmpty)) return@mapNotNull null
            val lastNonEmpty = fields.indexOfLast(String::isNotEmpty)
            fields.take(lastNonEmpty + 1).joinToString(" | ")
        }.joinToString("\n")

    fun parseSemCourses(raw: String): List<SemCourseRow> =
        raw.lineSequence()
            .map(String::trim)
            .filter(String::isNotEmpty)
            .map { line ->
                val parts = line.split('|').map(String::trim)
                if (parts.size >= 7) {
                    SemCourseRow(
                        sem = parts[0],
                        code = parts[1],
                        title = parts[2],
                        credits = parts[3],
                        grade = parts[4],
                        gradePoint = parts[5],
                        result = parts[6],
                    )
                } else {
                    // Backward-compatible mapping for earlier 6-column subject rows
                    SemCourseRow(
                        sem = "",
                        code = parts.getOrNull(1).orEmpty(),
                        title = parts.getOrNull(0).orEmpty(),
                        credits = parts.getOrNull(2).orEmpty(),
                        grade = parts.getOrNull(3).orEmpty(),
                        gradePoint = parts.getOrNull(4).orEmpty(),
                        result = parts.getOrNull(5).orEmpty(),
                    )
                }
            }
            .filter { it.title.isNotEmpty() || it.code.isNotEmpty() }
            .toList()

    fun formatSemCourses(rows: List<SemCourseRow>): String =
        rows.mapNotNull { row ->
            val fields = listOf(
                row.sem.trim(),
                row.code.trim(),
                row.title.trim(),
                row.credits.trim(),
                row.grade.trim(),
                row.gradePoint.trim(),
                row.result.trim(),
            )
            if (fields.all(String::isEmpty)) return@mapNotNull null
            fields.joinToString(" | ")
        }.joinToString("\n")

    fun parseDlClasses(raw: String): List<DlClassRow> =
        raw.lineSequence()
            .map(String::trim)
            .filter(String::isNotEmpty)
            .map { line ->
                val parts = line.split('|').map(String::trim)
                DlClassRow(
                    code = parts.getOrNull(0).orEmpty(),
                    issuedBy = parts.getOrNull(1).orEmpty(),
                    dateOfIssue = parts.getOrNull(2).orEmpty(),
                    category = parts.getOrNull(3).orEmpty(),
                    badgeNumber = parts.getOrNull(4).orEmpty(),
                    badgeDate = parts.getOrNull(5).orEmpty(),
                    badgeIssuedBy = parts.getOrNull(6).orEmpty(),
                )
            }
            .filter { it.code.isNotEmpty() }
            .toList()

    private fun formatGrouped(
        digitsOnly: String,
        maskChar: Char,
        revealed: Boolean,
    ): String {
        val masked = if (revealed || digitsOnly.length <= VISIBLE_SUFFIX) {
            digitsOnly
        } else {
            maskChar.toString().repeat(digitsOnly.length - VISIBLE_SUFFIX) +
                digitsOnly.takeLast(VISIBLE_SUFFIX)
        }
        return masked.chunked(GROUP_SIZE).joinToString(" ")
    }

    private fun maskGeneric(value: String, visibleSuffix: Int): String {
        val significantCount = value.count(Char::isLetterOrDigit)
        if (significantCount <= visibleSuffix) return value
        var remainingToMask = significantCount - visibleSuffix
        val result = StringBuilder(value.length)
        for (ch in value) {
            if (ch.isLetterOrDigit() && remainingToMask > 0) {
                result.append('•')
                remainingToMask--
            } else {
                result.append(ch)
            }
        }
        return result.toString()
    }
}

interface VaultDocumentRepository {
    val documents: Flow<List<VaultDocument>>
    suspend fun saveDocument(document: VaultDocument)
    suspend fun deleteDocument(documentId: String)
}

data class NotificationMessage(
    val id: String,
    val title: String,
    val body: String,
    val category: NotificationCategory,
    val timestampMillis: Long,
    val isRead: Boolean = false,
)

interface NotificationMessageRepository {
    val messages: Flow<List<NotificationMessage>>
    suspend fun addMessage(message: NotificationMessage)
    suspend fun addMessagesIfAbsent(messages: List<NotificationMessage>): List<NotificationMessage>
    suspend fun markAsRead(id: String)
    suspend fun markAllAsRead(category: NotificationCategory? = null)
    suspend fun moveToCategory(id: String, category: NotificationCategory)
    suspend fun deleteMessage(id: String)
    suspend fun clearCategory(category: NotificationCategory)
}

object EmiReminderGenerator {
    private const val UPCOMING_WINDOW_DAYS = 7L
    private const val ISO_DATE_PATTERN = "yyyy-MM-dd"
    private val UTC: TimeZone = TimeZone.getTimeZone("UTC")

    fun generate(
        plans: List<EmiPlan>,
        asOfDate: String,
        currencyPreferences: CurrencyPreferences,
        nowMillis: Long,
    ): List<NotificationMessage> {
        val todayMillis = parseUtcDateMillis(asOfDate) ?: return emptyList()
        return plans
            .filterNot { it.isCompleted }
            .mapNotNull { plan ->
                val dueDate = plan.nextDueDate.trim()
                if (dueDate.isBlank()) return@mapNotNull null
                val dueMillis = parseUtcDateMillis(dueDate) ?: return@mapNotNull null
                val daysUntilDue = TimeUnit.MILLISECONDS.toDays(dueMillis - todayMillis)
                if (daysUntilDue > UPCOMING_WINDOW_DAYS) return@mapNotNull null

                val formattedAmount = CurrencyFormatter.format(plan.monthlyAmount, currencyPreferences)
                val formattedDate = FinVaultDateFormatter.formatIsoDate(dueDate)

                when {
                    daysUntilDue < 0 -> NotificationMessage(
                        id = "emi_overdue_${plan.id}_$dueDate",
                        title = "EMI Overdue: ${plan.name}",
                        body = "$formattedAmount was due on $formattedDate.",
                        category = NotificationCategory.INBOX,
                        timestampMillis = nowMillis,
                    )

                    daysUntilDue == 0L -> NotificationMessage(
                        id = "emi_due_today_${plan.id}_$dueDate",
                        title = "EMI Due Today: ${plan.name}",
                        body = "$formattedAmount is due today ($formattedDate).",
                        category = NotificationCategory.INBOX,
                        timestampMillis = nowMillis,
                    )

                    else -> NotificationMessage(
                        id = "emi_upcoming_${plan.id}_$dueDate",
                        title = "Upcoming EMI: ${plan.name}",
                        body = "$formattedAmount due in $daysUntilDue day${if (daysUntilDue == 1L) "" else "s"} ($formattedDate).",
                        category = NotificationCategory.SCHEDULED,
                        timestampMillis = nowMillis,
                    )
                }
            }
    }

    fun currentUtcDateString(): String =
        EmiScheduleCalculations.todayIsoDate()

    private fun parseUtcDateMillis(value: String): Long? {
        val parser = SimpleDateFormat(ISO_DATE_PATTERN, Locale.ROOT).apply {
            isLenient = false
            timeZone = UTC
        }
        val position = ParsePosition(0)
        return parser.parse(value, position)?.takeIf { position.index == value.length }?.time
    }
}
