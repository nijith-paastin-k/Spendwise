package com.example.finvault.domain.model

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlinx.coroutines.flow.Flow

data class EmiScheduleInstallment(
    val number: Int,
    val dueDate: String,
    val payment: BigDecimal? = null,
    val principal: BigDecimal? = null,
    val interest: BigDecimal? = null,
    val remainingBalance: BigDecimal? = null,
    val isPaid: Boolean? = null,
) {
    val hasFullBreakdown: Boolean
        get() = principal != null && interest != null
}

data class EmiPlan(
    val id: String,
    val name: String,
    val lender: String,
    val monthlyAmount: BigDecimal,
    val totalInstallments: Int,
    val paidInstallments: Int,
    val nextDueDate: String,
    val notes: String,
    val emiType: String = "",
    val totalLoanAmount: BigDecimal = BigDecimal.ZERO,
    val currentOutstanding: BigDecimal = BigDecimal.ZERO,
    val interestRatePerMonth: BigDecimal = BigDecimal.ZERO,
    val interestRatePerAnnum: BigDecimal = BigDecimal.ZERO,
    val startedDate: String = "",
    val scheduleInstallments: List<EmiScheduleInstallment> = emptyList(),
    val scheduleDocumentId: String = "",
    val scheduleDocumentName: String = "",
) {
    val hasDocumentSchedule: Boolean
        get() = scheduleInstallments.isNotEmpty()

    val remainingInstallments: Int
        get() = (totalInstallments - paidInstallments).coerceAtLeast(0)

    val remainingAmount: BigDecimal
        get() {
            if (remainingInstallments == 0) return BigDecimal.ZERO
            if (scheduleInstallments.isNotEmpty()) {
                val unpaidRows = scheduleInstallments.filter { it.number > paidInstallments }
                if (unpaidRows.size == remainingInstallments && unpaidRows.all { it.payment != null }) {
                    return unpaidRows.fold(BigDecimal.ZERO) { acc, row ->
                        acc.add(row.payment ?: BigDecimal.ZERO)
                    }
                }
            }
            return monthlyAmount.multiply(BigDecimal(remainingInstallments))
        }

    val progress: Float
        get() = if (totalInstallments > 0) {
            (paidInstallments.toFloat() / totalInstallments.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

    val isCompleted: Boolean
        get() = totalInstallments in 1..paidInstallments

    fun nextDueDateFor(completedInstallments: Int): String {
        val nextRowDate = scheduleInstallments
            .firstOrNull { it.number == completedInstallments + 1 }
            ?.dueDate
            ?.takeIf(EmiScheduleCalculations::isValidDate)
        if (nextRowDate != null) return nextRowDate
        return EmiScheduleCalculations.dueDateForCompletedInstallments(
            startedDate,
            completedInstallments,
        ).ifBlank {
            EmiScheduleCalculations.dueDateForCompletedInstallments(
                nextDueDate,
                (completedInstallments - paidInstallments).coerceAtLeast(0),
            )
        }
    }
}

interface EmiRepository {
    val plans: Flow<List<EmiPlan>>
    suspend fun savePlan(plan: EmiPlan)
    suspend fun replaceAllPlans(plans: List<EmiPlan>)
    suspend fun deletePlan(id: String)
    suspend fun markInstallmentPaid(id: String)
}

data class EmiScheduleDocument(
    val id: String,
    val fileName: String,
    val addedAtMillis: Long,
)

enum class EmiPaidSuggestionSource {
    NONE,
    SCHEDULE_OUTSTANDING_MATCH,
    OUTSTANDING_FORMULA,
    SCHEDULE_DATE_MATCH,
    DUE_DATE_ESTIMATE,
}

data class EmiScheduleDetails(
    val name: String = "",
    val emiType: String = "",
    val totalLoanAmount: String = "",
    val currentOutstanding: String = "",
    val monthlyAmount: String = "",
    val interestRatePerMonth: String = "",
    val interestRatePerAnnum: String = "",
    val totalInstallments: String = "",
    val paidInstallments: String = "",
    val startedDate: String = "",
    val suggestedPaidInstallments: String = "",
    val suggestedPaidSource: EmiPaidSuggestionSource = EmiPaidSuggestionSource.NONE,
    val scheduleRowsDetected: Int = 0,
    val scheduleInstallments: List<EmiScheduleInstallment> = emptyList(),
)

data class ImportedEmiSchedule(
    val document: EmiScheduleDocument,
    val details: EmiScheduleDetails,
    val detailsRecognized: Boolean = true,
)

enum class EmiScheduleImportFailure(val defaultMessage: String) {
    FILE_UNAVAILABLE("FinVault could not access this PDF. Please select it again."),
    UNSUPPORTED_PDF("Unsupported PDF: repayment details could not be recognized."),
    PASSWORD_PROTECTED("This PDF is password-protected. Enter its password to unlock it."),
    TOO_LARGE("This PDF is larger than the 20 MB limit. Select a smaller file."),
}

class EmiScheduleImportException(
    val reason: EmiScheduleImportFailure,
    cause: Throwable? = null,
    message: String = reason.defaultMessage,
) : Exception(message, cause)

interface EmiScheduleDocumentRepository {
    val documents: Flow<List<EmiScheduleDocument>>
    suspend fun importSchedule(uri: String, password: String? = null): ImportedEmiSchedule
    suspend fun parseSavedDocument(document: EmiScheduleDocument): EmiScheduleDetails? = null
    fun documentContentUri(document: EmiScheduleDocument): String?
}

enum class PayoffStrategy {
    SNOWBALL,
    AVALANCHE,
}

data class EmiPayoffPlanOrder(
    val planId: String,
    val name: String,
    val balance: BigDecimal,
    val annualRatePercent: BigDecimal,
    val monthlyPayment: BigDecimal,
    val payoffMonth: Int,
)

data class EmiPayoffSimulation(
    val strategy: PayoffStrategy,
    val extraMonthlyPayment: BigDecimal,
    val orderedPlans: List<EmiPayoffPlanOrder>,
    val totalMonths: Int,
    val totalInterestPaid: BigDecimal,
    val baselineMonths: Int,
    val baselineInterestPaid: BigDecimal,
    val monthsSaved: Int,
    val interestSaved: BigDecimal,
)

object EmiPayoffPlanner {
    private const val MAX_MONTHS = 600
    private val TWELVE = BigDecimal("12")
    private val HUNDRED = BigDecimal("100")

    fun simulate(
        plans: List<EmiPlan>,
        strategy: PayoffStrategy,
        extraMonthlyPayment: BigDecimal = BigDecimal.ZERO,
    ): EmiPayoffSimulation? {
        val active = plans.filter { plan ->
            !plan.isCompleted && (plan.currentOutstanding > BigDecimal.ZERO || plan.remainingAmount > BigDecimal.ZERO)
        }
        if (active.isEmpty()) return null

        val safeExtra = extraMonthlyPayment.coerceAtLeast(BigDecimal.ZERO)
        val baseline = runSimulation(active, strategy, BigDecimal.ZERO)
        val accelerated = if (safeExtra > BigDecimal.ZERO) {
            runSimulation(active, strategy, safeExtra)
        } else {
            baseline
        }

        return EmiPayoffSimulation(
            strategy = strategy,
            extraMonthlyPayment = safeExtra,
            orderedPlans = accelerated.orders,
            totalMonths = accelerated.totalMonths,
            totalInterestPaid = accelerated.totalInterest,
            baselineMonths = baseline.totalMonths,
            baselineInterestPaid = baseline.totalInterest,
            monthsSaved = (baseline.totalMonths - accelerated.totalMonths).coerceAtLeast(0),
            interestSaved = (baseline.totalInterest - accelerated.totalInterest).coerceAtLeast(BigDecimal.ZERO),
        )
    }

    private data class LoanTrack(
        val plan: EmiPlan,
        val initialBalance: BigDecimal,
        val annualRate: BigDecimal,
        val monthlyRate: BigDecimal,
        var balance: BigDecimal,
        var payoffMonth: Int = 0,
    )

    private data class SimResult(
        val orders: List<EmiPayoffPlanOrder>,
        val totalMonths: Int,
        val totalInterest: BigDecimal,
    )

    private fun runSimulation(
        plans: List<EmiPlan>,
        strategy: PayoffStrategy,
        extraMonthly: BigDecimal,
    ): SimResult {
        val tracks = plans.map { plan ->
            val startBalance = if (plan.currentOutstanding > BigDecimal.ZERO) {
                plan.currentOutstanding
            } else {
                plan.remainingAmount
            }
            val annualRate = resolveAnnualRate(plan)
            val monthlyRate = annualRate
                .divide(HUNDRED, 8, RoundingMode.HALF_UP)
                .divide(TWELVE, 8, RoundingMode.HALF_UP)
            LoanTrack(
                plan = plan,
                initialBalance = startBalance,
                annualRate = annualRate,
                monthlyRate = monthlyRate,
                balance = startBalance,
            )
        }

        val comparator = when (strategy) {
            PayoffStrategy.SNOWBALL -> compareBy<LoanTrack> { it.balance }.thenByDescending { it.annualRate }
            PayoffStrategy.AVALANCHE -> compareByDescending<LoanTrack> { it.annualRate }.thenBy { it.balance }
        }
        val priorityOrder = tracks.sortedWith(comparator)

        var month = 0
        var totalInterest = BigDecimal.ZERO

        while (month < MAX_MONTHS && tracks.any { it.balance > BigDecimal.ZERO }) {
            month += 1
            var rolledOverBudget = extraMonthly

            tracks.forEach { track ->
                if (track.balance <= BigDecimal.ZERO) {
                    rolledOverBudget += track.plan.monthlyAmount
                } else {
                    val interest = track.balance
                        .multiply(track.monthlyRate)
                        .setScale(2, RoundingMode.HALF_UP)
                    totalInterest += interest
                    track.balance += interest
                }
            }

            tracks.forEach { track ->
                if (track.balance > BigDecimal.ZERO) {
                    val minPayment = track.plan.monthlyAmount.coerceAtLeast(BigDecimal.ONE)
                    val payment = minPayment.min(track.balance)
                    track.balance -= payment
                    if (minPayment > payment) {
                        rolledOverBudget += (minPayment - payment)
                    }
                    if (track.balance <= BigDecimal.ZERO) {
                        track.balance = BigDecimal.ZERO
                        track.payoffMonth = month
                    }
                }
            }

            if (rolledOverBudget > BigDecimal.ZERO) {
                for (target in priorityOrder) {
                    if (rolledOverBudget <= BigDecimal.ZERO) break
                    if (target.balance <= BigDecimal.ZERO) continue
                    val applied = rolledOverBudget.min(target.balance)
                    target.balance -= applied
                    rolledOverBudget -= applied
                    if (target.balance <= BigDecimal.ZERO) {
                        target.balance = BigDecimal.ZERO
                        target.payoffMonth = month
                    }
                }
            }
        }

        val orders = priorityOrder.map { track ->
            EmiPayoffPlanOrder(
                planId = track.plan.id,
                name = track.plan.name,
                balance = track.initialBalance,
                annualRatePercent = track.annualRate,
                monthlyPayment = track.plan.monthlyAmount,
                payoffMonth = if (track.payoffMonth > 0) track.payoffMonth else month,
            )
        }
        return SimResult(
            orders = orders,
            totalMonths = month,
            totalInterest = totalInterest.setScale(2, RoundingMode.HALF_UP),
        )
    }

    private fun resolveAnnualRate(plan: EmiPlan): BigDecimal = when {
        plan.interestRatePerAnnum > BigDecimal.ZERO -> plan.interestRatePerAnnum
        plan.interestRatePerMonth > BigDecimal.ZERO -> plan.interestRatePerMonth.multiply(TWELVE)
        else -> BigDecimal.ZERO
    }
}

data class EmiPaymentInsights(
    val calculatedFromOutstanding: Int? = null,
    val calculatedPendingFromOutstanding: Int = 0,
    val estimatedDueCount: Int = 0,
    val estimatedPendingCount: Int = 0,
    val matchedDebitCount: Int = 0,
    val latestMatchedDate: String = "",
    val statementStartDate: String = "",
    val statementEndDate: String = "",
    val hasImportedStatement: Boolean = false,
    val coversFullSchedule: Boolean = false,
)

object EmiPaymentMatcher {
    fun analyze(
        plan: EmiPlan,
        transactions: List<ImportedTransaction>,
        asOfDate: String = EmiScheduleCalculations.todayIsoDate(),
    ): EmiPaymentInsights {
        val calculatedCompleted = EmiScheduleCalculations.estimateCompletedFromOutstanding(
            totalLoanAmount = plan.totalLoanAmount,
            currentOutstanding = plan.currentOutstanding,
            monthlyAmount = plan.monthlyAmount,
            monthlyInterestRatePercent = plan.interestRatePerMonth,
            annualInterestRatePercent = plan.interestRatePerAnnum,
            totalInstallments = plan.totalInstallments,
        )
        val calculatedPending = if (calculatedCompleted != null) {
            (plan.totalInstallments - calculatedCompleted).coerceAtLeast(0)
        } else {
            0
        }

        val effectiveStartDate = plan.startedDate.takeIf(EmiScheduleCalculations::isValidDate)
            ?: plan.nextDueDate.takeIf(EmiScheduleCalculations::isValidDate)
            .orEmpty()
        val estimatedDue = if (effectiveStartDate.isNotEmpty() && plan.totalInstallments > 0) {
            EmiScheduleCalculations.estimateDueInstallments(
                firstDueDate = effectiveStartDate,
                totalInstallments = plan.totalInstallments,
                asOfDate = asOfDate,
            )
        } else {
            0
        }
        val estimatedPending = (plan.totalInstallments - estimatedDue).coerceAtLeast(0)

        if (transactions.isEmpty()) {
            return EmiPaymentInsights(
                calculatedFromOutstanding = calculatedCompleted,
                calculatedPendingFromOutstanding = calculatedPending,
                estimatedDueCount = estimatedDue,
                estimatedPendingCount = estimatedPending,
                hasImportedStatement = false,
            )
        }

        val validDatedTransactions = transactions.filter { EmiScheduleCalculations.isValidDate(it.date) }
        val statementStart = validDatedTransactions.minOfOrNull(ImportedTransaction::date).orEmpty()
        val statementEnd = validDatedTransactions.maxOfOrNull(ImportedTransaction::date).orEmpty()
        val anchorDay = effectiveStartDate.substringAfterLast('-').toIntOrNull()
        val keywords = buildKeywords(plan)

        val matchedByMonth = LinkedHashMap<String, String>()
        validDatedTransactions
            .asSequence()
            .filter { it.type == ImportedTransactionType.DEBIT }
            .filter { effectiveStartDate.isEmpty() || it.date >= effectiveStartDate }
            .filter { (it.amount.subtract(plan.monthlyAmount)).abs() <= AMOUNT_TOLERANCE }
            .filter { tx ->
                matchesDescription(tx.description, keywords) ||
                    isNearAnchorDay(tx.date, anchorDay)
            }
            .sortedBy(ImportedTransaction::date)
            .forEach { tx ->
                val billingMonth = tx.date.take(7)
                matchedByMonth.putIfAbsent(billingMonth, tx.date)
            }

        val matchedDates = matchedByMonth.values.toList()
        val coversFull = effectiveStartDate.isNotEmpty() &&
            statementStart.isNotEmpty() &&
            statementStart <= effectiveStartDate

        return EmiPaymentInsights(
            calculatedFromOutstanding = calculatedCompleted,
            calculatedPendingFromOutstanding = calculatedPending,
            estimatedDueCount = estimatedDue,
            estimatedPendingCount = estimatedPending,
            matchedDebitCount = matchedDates.size.coerceAtMost(plan.totalInstallments.coerceAtLeast(matchedDates.size)),
            latestMatchedDate = matchedDates.lastOrNull().orEmpty(),
            statementStartDate = statementStart,
            statementEndDate = statementEnd,
            hasImportedStatement = true,
            coversFullSchedule = coversFull,
        )
    }

    private fun buildKeywords(plan: EmiPlan): Set<String> {
        val rawTokens = "${plan.name} ${plan.lender} ${plan.emiType}"
            .lowercase(Locale.ROOT)
            .split(TOKEN_SPLIT_REGEX)
            .filter { it.length >= MIN_KEYWORD_LENGTH && it !in GENERIC_STOP_WORDS }
        return GENERIC_EMI_KEYWORDS + rawTokens
    }

    private fun matchesDescription(description: String, keywords: Set<String>): Boolean {
        val normalized = description.lowercase(Locale.ROOT)
        return keywords.any { keyword -> normalized.contains(keyword) }
    }

    private fun isNearAnchorDay(isoDate: String, anchorDay: Int?): Boolean {
        if (anchorDay == null) return false
        val day = isoDate.substringAfterLast('-').toIntOrNull() ?: return false
        val directDiff = abs(day - anchorDay)
        val wrappedDiff = 30 - directDiff
        return minOf(directDiff, wrappedDiff) <= DUE_DAY_WINDOW
    }

    private val AMOUNT_TOLERANCE = BigDecimal("1.00")
    private val TOKEN_SPLIT_REGEX = Regex("""[^a-z0-9]+""")
    private val GENERIC_EMI_KEYWORDS = setOf("emi", "loan", "instalment", "installment", "jumbo")
    private val GENERIC_STOP_WORDS = setOf(
        "the", "and", "for", "with", "from", "bank", "card", "personal", "home",
        "auto", "plan", "monthly", "debit", "payment",
    )
    private const val MIN_KEYWORD_LENGTH = 4
    private const val DUE_DAY_WINDOW = 5
}

object EmiScheduleCalculations {
    fun isValidDate(value: String): Boolean = parseDate(value) != null

    fun dueDateForCompletedInstallments(firstDueDate: String, completed: Int): String {
        val firstDate = parseDate(firstDueDate) ?: return ""
        val start = utcCalendar().apply { time = firstDate }
        val dayOfMonth = start.get(Calendar.DAY_OF_MONTH)
        val dueDate = utcCalendar().apply {
            set(start.get(Calendar.YEAR), start.get(Calendar.MONTH), 1)
            add(Calendar.MONTH, completed.coerceAtLeast(0))
            set(Calendar.DAY_OF_MONTH, minOf(dayOfMonth, getActualMaximum(Calendar.DAY_OF_MONTH)))
        }
        return formatDate(dueDate.time)
    }

    fun todayIsoDate(): String = formatDate(Date())

    fun estimateDueInstallments(
        firstDueDate: String,
        totalInstallments: Int,
        asOfDate: String = todayIsoDate(),
    ): Int {
        if (totalInstallments <= 0 || !isValidDate(firstDueDate) || !isValidDate(asOfDate)) {
            return 0
        }
        var count = 0
        for (index in 0 until totalInstallments) {
            val dueDate = dueDateForCompletedInstallments(firstDueDate, index)
            if (dueDate.isNotEmpty() && dueDate <= asOfDate) {
                count++
            } else {
                break
            }
        }
        return count
    }

    fun estimateCompletedFromOutstanding(
        totalLoanAmount: BigDecimal,
        currentOutstanding: BigDecimal,
        monthlyAmount: BigDecimal,
        monthlyInterestRatePercent: BigDecimal,
        annualInterestRatePercent: BigDecimal,
        totalInstallments: Int,
    ): Int? {
        if (totalInstallments <= 0 ||
            totalLoanAmount <= BigDecimal.ZERO ||
            monthlyAmount <= BigDecimal.ZERO ||
            currentOutstanding < BigDecimal.ZERO ||
            currentOutstanding > totalLoanAmount
        ) {
            return null
        }
        if (currentOutstanding.compareTo(BigDecimal.ZERO) == 0) {
            return totalInstallments
        }
        if (currentOutstanding.compareTo(totalLoanAmount) == 0) {
            return 0
        }

        val primaryRate = when {
            monthlyInterestRatePercent > BigDecimal.ZERO ->
                monthlyInterestRatePercent.divide(ONE_HUNDRED, RATE_SCALE, RoundingMode.HALF_UP)
            annualInterestRatePercent > BigDecimal.ZERO ->
                annualInterestRatePercent.divide(ANNUAL_PERCENT_DIVISOR, RATE_SCALE, RoundingMode.HALF_UP)
            else -> BigDecimal.ZERO
        }
        val monthlyRate = if (
            primaryRate > BigDecimal.ZERO &&
            monthlyAmount <= totalLoanAmount.multiply(primaryRate) &&
            annualInterestRatePercent > BigDecimal.ZERO
        ) {
            val annualDerivedRate = annualInterestRatePercent
                .divide(ANNUAL_PERCENT_DIVISOR, RATE_SCALE, RoundingMode.HALF_UP)
            if (monthlyAmount > totalLoanAmount.multiply(annualDerivedRate)) {
                annualDerivedRate
            } else {
                primaryRate
            }
        } else {
            primaryRate
        }

        if (monthlyRate.compareTo(BigDecimal.ZERO) == 0) {
            val principalRepaid = totalLoanAmount.subtract(currentOutstanding)
            return principalRepaid
                .divide(monthlyAmount, 0, RoundingMode.HALF_UP)
                .toInt()
                .coerceIn(0, totalInstallments)
        }

        val firstMonthInterest = totalLoanAmount.multiply(monthlyRate)
        if (monthlyAmount <= firstMonthInterest) {
            return null
        }

        var balance = totalLoanAmount
        var bestMonth = 0
        var bestDiff = balance.subtract(currentOutstanding).abs()
        for (month in 1..totalInstallments) {
            val interest = balance.multiply(monthlyRate).setScale(BALANCE_SCALE, RoundingMode.HALF_UP)
            val principalPaid = monthlyAmount.subtract(interest)
            balance = balance.subtract(principalPaid).coerceAtLeast(BigDecimal.ZERO)
            val diff = balance.subtract(currentOutstanding).abs()
            if (diff < bestDiff) {
                bestDiff = diff
                bestMonth = month
            }
            if (balance.compareTo(BigDecimal.ZERO) == 0) {
                break
            }
        }
        return if (bestDiff <= monthlyAmount) bestMonth else null
    }

    fun firstDateFromMonthYear(value: String): String {
        val parts = value.split('/')
        if (parts.size != 2) return ""
        val month = parts[0].toIntOrNull() ?: return ""
        val year = parts[1].toIntOrNull() ?: return ""
        if (parts[0].length != 2 || parts[1].length != 4 || month !in 1..12 || year <= 0) {
            return ""
        }
        return "%04d-%02d-01".format(Locale.ROOT, year, month)
    }

    private fun parseDate(value: String): Date? {
        if (!DATE_PATTERN_REGEX.matches(value)) return null
        val parser = SimpleDateFormat(DATE_PATTERN, Locale.ROOT).apply {
            isLenient = false
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val position = ParsePosition(0)
        return parser.parse(value, position)?.takeIf { position.index == value.length }
    }

    private fun formatDate(date: Date): String =
        SimpleDateFormat(DATE_PATTERN, Locale.ROOT).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(date)

    private fun utcCalendar(): Calendar =
        Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.ROOT).apply {
            isLenient = false
        }

    private const val DATE_PATTERN = "yyyy-MM-dd"
    private val DATE_PATTERN_REGEX = Regex("""\d{4}-\d{2}-\d{2}""")
    private val ONE_HUNDRED = BigDecimal("100")
    private val ANNUAL_PERCENT_DIVISOR = BigDecimal("1200")
    private const val RATE_SCALE = 10
    private const val BALANCE_SCALE = 6
}

data class AmortizationInstallment(
    val number: Int,
    val dueDate: String,
    val payment: BigDecimal,
    val principal: BigDecimal,
    val interest: BigDecimal,
    val remainingBalance: BigDecimal,
    val isPaid: Boolean,
)

data class PrepaymentSimulationResult(
    val baselineMonthsRemaining: Int,
    val simulatedMonthsRemaining: Int,
    val monthsSaved: Int,
    val baselineInterestRemaining: BigDecimal,
    val simulatedInterestRemaining: BigDecimal,
    val interestSaved: BigDecimal,
)

object EmiAmortizationCalculator {
    fun generateSchedule(plan: EmiPlan): List<AmortizationInstallment> {
        if (plan.scheduleInstallments.isNotEmpty()) {
            return plan.scheduleInstallments
                .sortedBy(EmiScheduleInstallment::number)
                .map { row ->
                    val principalValue = row.principal ?: BigDecimal.ZERO
                    val interestValue = row.interest ?: BigDecimal.ZERO
                    val paymentValue = row.payment
                        ?: if (row.principal != null || row.interest != null) {
                            principalValue.add(interestValue)
                        } else {
                            plan.monthlyAmount
                        }
                    val balanceValue = row.remainingBalance ?: BigDecimal.ZERO
                    AmortizationInstallment(
                        number = row.number,
                        dueDate = row.dueDate,
                        payment = paymentValue.setScale(MONEY_SCALE, RoundingMode.HALF_UP),
                        principal = principalValue.setScale(MONEY_SCALE, RoundingMode.HALF_UP),
                        interest = interestValue.setScale(MONEY_SCALE, RoundingMode.HALF_UP),
                        remainingBalance = balanceValue.setScale(MONEY_SCALE, RoundingMode.HALF_UP),
                        isPaid = row.number <= plan.paidInstallments,
                    )
                }
        }

        val totalMonths = plan.totalInstallments
        val emi = plan.monthlyAmount
        if (totalMonths <= 0 || emi <= BigDecimal.ZERO) return emptyList()

        val monthlyRate = resolveMonthlyRate(plan)
        var balance = if (plan.totalLoanAmount > BigDecimal.ZERO) {
            plan.totalLoanAmount
        } else {
            estimatePrincipalFromEmi(emi, monthlyRate, totalMonths)
        }
        val firstDueDate = resolveFirstDueDate(plan)

        return buildList(totalMonths) {
            for (month in 1..totalMonths) {
                val interest = if (monthlyRate > BigDecimal.ZERO) {
                    balance.multiply(monthlyRate).setScale(MONEY_SCALE, RoundingMode.HALF_UP)
                } else {
                    BigDecimal.ZERO
                }
                val rawPrincipal = emi.subtract(interest).coerceAtLeast(BigDecimal.ZERO)
                val principal = if (month == totalMonths || rawPrincipal >= balance) {
                    balance
                } else {
                    rawPrincipal
                }
                val actualPayment = principal.add(interest)
                balance = balance.subtract(principal).coerceAtLeast(BigDecimal.ZERO)
                val dueDate = if (firstDueDate.isNotBlank()) {
                    EmiScheduleCalculations.dueDateForCompletedInstallments(firstDueDate, month - 1)
                } else {
                    ""
                }
                add(
                    AmortizationInstallment(
                        number = month,
                        dueDate = dueDate,
                        payment = actualPayment.setScale(MONEY_SCALE, RoundingMode.HALF_UP),
                        principal = principal.setScale(MONEY_SCALE, RoundingMode.HALF_UP),
                        interest = interest.setScale(MONEY_SCALE, RoundingMode.HALF_UP),
                        remainingBalance = balance.setScale(MONEY_SCALE, RoundingMode.HALF_UP),
                        isPaid = month <= plan.paidInstallments,
                    ),
                )
                if (balance.compareTo(BigDecimal.ZERO) == 0 && month < totalMonths) {
                    break
                }
            }
        }
    }

    fun simulatePrepayment(
        plan: EmiPlan,
        extraMonthlyAmount: BigDecimal,
        lumpSumAmount: BigDecimal,
    ): PrepaymentSimulationResult {
        val schedule = generateSchedule(plan)
        val remainingInstallments = schedule.filterNot { it.isPaid }
        val baselineMonths = remainingInstallments.size
        val baselineInterest = remainingInstallments.fold(BigDecimal.ZERO) { acc, row ->
            acc.add(row.interest)
        }
        if (baselineMonths == 0) {
            return PrepaymentSimulationResult(
                baselineMonthsRemaining = 0,
                simulatedMonthsRemaining = 0,
                monthsSaved = 0,
                baselineInterestRemaining = BigDecimal.ZERO,
                simulatedInterestRemaining = BigDecimal.ZERO,
                interestSaved = BigDecimal.ZERO,
            )
        }

        val safeExtra = extraMonthlyAmount.coerceAtLeast(BigDecimal.ZERO)
        val safeLump = lumpSumAmount.coerceAtLeast(BigDecimal.ZERO)
        val monthlyRate = resolveMonthlyRate(plan)
        val lastPaidRow = schedule.lastOrNull { it.isPaid }
        val firstUnpaidRow = remainingInstallments.firstOrNull()
        val startingBalance = when {
            plan.hasDocumentSchedule && lastPaidRow != null && lastPaidRow.remainingBalance > BigDecimal.ZERO ->
                lastPaidRow.remainingBalance
            plan.hasDocumentSchedule && firstUnpaidRow != null &&
                (firstUnpaidRow.remainingBalance > BigDecimal.ZERO || firstUnpaidRow.principal > BigDecimal.ZERO) ->
                firstUnpaidRow.remainingBalance.add(firstUnpaidRow.principal)
            plan.currentOutstanding > BigDecimal.ZERO -> plan.currentOutstanding
            plan.paidInstallments in 1 until schedule.size -> schedule[plan.paidInstallments - 1].remainingBalance
            else -> schedule.firstOrNull()?.let { it.remainingBalance.add(it.principal) } ?: BigDecimal.ZERO
        }

        var balance = startingBalance.subtract(safeLump).coerceAtLeast(BigDecimal.ZERO)
        var simulatedMonths = 0
        var simulatedInterest = BigDecimal.ZERO
        val baseMonthlyPayment = firstUnpaidRow?.payment?.takeIf { plan.hasDocumentSchedule && it > BigDecimal.ZERO }
            ?: plan.monthlyAmount
        val monthlyBudget = baseMonthlyPayment.add(safeExtra)
        val maxIterations = baselineMonths * 2 + 12

        while (balance > MIN_BALANCE_THRESHOLD && simulatedMonths < maxIterations) {
            val interest = if (monthlyRate > BigDecimal.ZERO) {
                balance.multiply(monthlyRate).setScale(MONEY_SCALE, RoundingMode.HALF_UP)
            } else {
                BigDecimal.ZERO
            }
            val principalAvailable = monthlyBudget.subtract(interest)
            if (principalAvailable <= BigDecimal.ZERO) {
                break
            }
            val principalPaid = if (principalAvailable >= balance) balance else principalAvailable
            balance = balance.subtract(principalPaid).coerceAtLeast(BigDecimal.ZERO)
            simulatedInterest = simulatedInterest.add(interest)
            simulatedMonths++
        }

        val monthsSaved = (baselineMonths - simulatedMonths).coerceAtLeast(0)
        val interestSaved = baselineInterest.subtract(simulatedInterest).coerceAtLeast(BigDecimal.ZERO)
        return PrepaymentSimulationResult(
            baselineMonthsRemaining = baselineMonths,
            simulatedMonthsRemaining = simulatedMonths,
            monthsSaved = monthsSaved,
            baselineInterestRemaining = baselineInterest.setScale(MONEY_SCALE, RoundingMode.HALF_UP),
            simulatedInterestRemaining = simulatedInterest.setScale(MONEY_SCALE, RoundingMode.HALF_UP),
            interestSaved = interestSaved.setScale(MONEY_SCALE, RoundingMode.HALF_UP),
        )
    }

    internal fun resolveMonthlyRate(plan: EmiPlan): BigDecimal = when {
        plan.interestRatePerMonth > BigDecimal.ZERO ->
            plan.interestRatePerMonth.divide(ONE_HUNDRED, RATE_SCALE, RoundingMode.HALF_UP)
        plan.interestRatePerAnnum > BigDecimal.ZERO ->
            plan.interestRatePerAnnum.divide(ANNUAL_PERCENT_DIVISOR, RATE_SCALE, RoundingMode.HALF_UP)
        else -> BigDecimal.ZERO
    }

    private fun estimatePrincipalFromEmi(
        emi: BigDecimal,
        monthlyRate: BigDecimal,
        months: Int,
    ): BigDecimal {
        if (monthlyRate.compareTo(BigDecimal.ZERO) == 0) {
            return emi.multiply(BigDecimal(months)).setScale(MONEY_SCALE, RoundingMode.HALF_UP)
        }
        val onePlusR = BigDecimal.ONE.add(monthlyRate)
        val factor = onePlusR.pow(months)
        val numerator = factor.subtract(BigDecimal.ONE)
        val denominator = monthlyRate.multiply(factor)
        return if (denominator > BigDecimal.ZERO) {
            emi.multiply(numerator).divide(denominator, MONEY_SCALE, RoundingMode.HALF_UP)
        } else {
            emi.multiply(BigDecimal(months)).setScale(MONEY_SCALE, RoundingMode.HALF_UP)
        }
    }

    private fun resolveFirstDueDate(plan: EmiPlan): String = when {
        EmiScheduleCalculations.isValidDate(plan.startedDate) -> plan.startedDate
        EmiScheduleCalculations.isValidDate(plan.nextDueDate) -> plan.nextDueDate
        else -> ""
    }

    private val ONE_HUNDRED = BigDecimal("100")
    private val ANNUAL_PERCENT_DIVISOR = BigDecimal("1200")
    private val MIN_BALANCE_THRESHOLD = BigDecimal("0.01")
    private const val RATE_SCALE = 10
    private const val MONEY_SCALE = 2
}
