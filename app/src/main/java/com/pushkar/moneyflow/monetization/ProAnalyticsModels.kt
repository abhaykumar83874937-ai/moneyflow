package com.pushkar.moneyflow.monetization

import com.pushkar.moneyflow.data.FinanceFormatters
import com.pushkar.moneyflow.data.FinancialGoalEntity
import com.pushkar.moneyflow.data.RecurringFrequency
import com.pushkar.moneyflow.data.RecurringTransactionEntity
import com.pushkar.moneyflow.data.TransactionEntity
import com.pushkar.moneyflow.data.TransactionType
import com.pushkar.moneyflow.viewmodel.BudgetStatusItem
import com.pushkar.moneyflow.viewmodel.MonthlyTrendPoint
import java.util.Calendar
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Real calculated metrics for Pro Advanced Financial Insights.
 */
data class ProFinancialInsights(
    val dailyBurnRate: Double = 0.0,
    val dailyAverageSpending30d: Double = 0.0,
    val safeDailySpendRemaining: Double = 0.0,
    val savingsEfficiencyScore: Int = 0,
    val savingsEfficiencyLabel: String = "No Data Yet",
    val projectedAnnualSavings: Double = 0.0,
    val expenseToIncomeRatioPercent: Float = 0f,
    val largestSingleExpenseAmount: Double = 0.0,
    val largestSingleExpenseNote: String = "None",
    val averageExpenseTicket: Double = 0.0,
    val activeDaysInMonth: Int = 1,
    val remainingDaysInMonth: Int = 1
)

data class PaymentMethodSpendBreakdown(
    val methodLabel: String,
    val amount: Double,
    val percentage: Float,
    val transactionCount: Int
)

/**
 * Real calculated metrics for Pro Extended Reports & Analytics.
 */
data class ExtendedReportAnalytics(
    val paymentMethodBreakdown: List<PaymentMethodSpendBreakdown> = emptyList(),
    val averageMonthlyExpense6Mo: Double = 0.0,
    val averageMonthlyIncome6Mo: Double = 0.0,
    val averageMonthlySavings6Mo: Double = 0.0,
    val currentVsSixMonthAvgExpensePercent: Float? = null,
    val highestSpendMonthLabel: String = "N/A",
    val highestSpendMonthAmount: Double = 0.0,
    val bestSavingsMonthLabel: String = "N/A",
    val bestSavingsMonthAmount: Double = 0.0
)

/**
 * Real calculated metrics for Pro Advanced Transaction Tools.
 */
data class FilteredTransactionAnalysis(
    val totalCount: Int = 0,
    val incomeCount: Int = 0,
    val expenseCount: Int = 0,
    val totalIncome: Double = 0.0,
    val totalExpense: Double = 0.0,
    val netAmount: Double = 0.0,
    val averageTransactionAmount: Double = 0.0,
    val medianTransactionAmount: Double = 0.0,
    val highestTransactionAmount: Double = 0.0,
    val highestTransactionLabel: String = "None",
    val topCategoryName: String? = null,
    val highValueThreshold: Double = 100.0
) {
    val averageAmount: Double get() = averageTransactionAmount
    val medianAmount: Double get() = medianTransactionAmount
    val largestAmount: Double get() = highestTransactionAmount
}

/**
 * Real calculated pace metrics for each Savings Goal in Pro.
 */
data class GoalProAnalytics(
    val goalId: Long,
    val daysRemaining: Int,
    val monthsRemaining: Float,
    val requiredMonthlyContribution: Double,
    val requiredWeeklyContribution: Double,
    val requiredDailySaving: Double,
    val paceStatusLabel: String
) {
    val statusLabel: String get() = paceStatusLabel
    val requiredMonthlySaving: Double get() = requiredMonthlyContribution
}

typealias GoalPaceAnalytics = GoalProAnalytics

/**
 * Real calculated metrics for Pro Recurring Transactions Insights.
 */
data class RecurringProInsights(
    val activeRuleCount: Int = 0,
    val pausedRuleCount: Int = 0,
    val monthlyEquivalentRecurringIncome: Double = 0.0,
    val monthlyEquivalentRecurringExpense: Double = 0.0,
    val monthlyNetRecurringCashflow: Double = 0.0,
    val annualizedRecurringExpenseCommitment: Double = 0.0,
    val annualizedRecurringIncomeProjection: Double = 0.0,
    val fixedCostToIncomePercent: Float = 0f,
    val dueWithinNext7DaysCount: Int = 0,
    val upcomingSevenDayTotal: Double = 0.0
) {
    val monthlyRecurringExpenseCommitment: Double get() = monthlyEquivalentRecurringExpense
    val annualRecurringExpenseProjection: Double get() = annualizedRecurringExpenseCommitment
    val upcomingSevenDayDueCount: Int get() = dueWithinNext7DaysCount
}

/**
 * Pure calculation engine for all MoneyFlow Pro analytics.
 * Uses only real user transactions, budgets, recurring rules, and goals stored in Room.
 */
object ProAnalyticsCalculator {

    fun computeFinancialInsights(
        selectedYearMonth: String,
        allTransactions: List<TransactionEntity>,
        monthTransactions: List<TransactionEntity>,
        monthIncome: Double,
        monthExpense: Double,
        overallBudget: BudgetStatusItem?,
        nowMillis: Long = System.currentTimeMillis()
    ): ProFinancialInsights {
        val currentYm = FinanceFormatters.toYearMonth(nowMillis)
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val maxDaysInCurrentMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
        val todayDayOfMonth = cal.get(Calendar.DAY_OF_MONTH).coerceAtLeast(1)

        val (elapsedDays, remainingDays) = if (selectedYearMonth == currentYm) {
            todayDayOfMonth to (maxDaysInCurrentMonth - todayDayOfMonth).coerceAtLeast(1)
        } else {
            val parts = selectedYearMonth.split("-")
            val daysInSelected = if (parts.size == 2) {
                runCatching {
                    val c = Calendar.getInstance()
                    c.set(Calendar.YEAR, parts[0].toInt())
                    c.set(Calendar.MONTH, parts[1].toInt() - 1)
                    c.set(Calendar.DAY_OF_MONTH, 1)
                    c.getActualMaximum(Calendar.DAY_OF_MONTH)
                }.getOrDefault(30)
            } else {
                30
            }
            daysInSelected.coerceAtLeast(1) to 1
        }

        val dailyBurnRate = if (elapsedDays > 0) monthExpense / elapsedDays.toDouble() else 0.0

        val dayMs = 24 * 60 * 60 * 1000L
        val last30dExpenses = allTransactions
            .filter {
                it.type == TransactionType.EXPENSE.name &&
                    it.dateMillis in (nowMillis - 30L * dayMs)..(nowMillis + dayMs)
            }
            .sumOf { it.amount }
        val dailyAverage30d = last30dExpenses / 30.0

        val baselinePool = overallBudget?.limitAmount ?: monthIncome
        val remainingPool = (baselinePool - monthExpense).coerceAtLeast(0.0)
        val safeDailySpend = if (remainingDays > 0) remainingPool / remainingDays.toDouble() else 0.0

        val monthSavings = monthIncome - monthExpense
        val projectedAnnualSavings = (monthSavings * 12.0).coerceAtLeast(0.0)
        val expenseRatio = if (monthIncome > 0.0) {
            ((monthExpense / monthIncome) * 100.0).toFloat()
        } else if (monthExpense > 0.0) {
            100f
        } else {
            0f
        }

        // Compute deterministic 0..100 Savings Efficiency Score
        val savingsRate = if (monthIncome > 0.0) ((monthSavings / monthIncome) * 100.0) else 0.0
        val budgetBonus = when {
            overallBudget == null -> 15
            overallBudget.isExceeded -> 0
            overallBudget.isNearLimit -> 12
            else -> 25
        }
        val rawScore = when {
            monthIncome <= 0.0 && monthExpense <= 0.0 -> 0
            monthIncome <= 0.0 && monthExpense > 0.0 -> 15
            else -> {
                val savingsPoints = (savingsRate * 1.8).roundToInt().coerceIn(0, 75)
                (savingsPoints + budgetBonus).coerceIn(5, 100)
            }
        }
        val efficiencyLabel = when {
            rawScore == 0 -> "No Activity Yet"
            rawScore >= 80 -> "Excellent"
            rawScore >= 60 -> "Strong"
            rawScore >= 40 -> "Moderate"
            else -> "Needs Attention"
        }

        val monthExpensesList = monthTransactions.filter { it.type == TransactionType.EXPENSE.name }
        val largestExpense = monthExpensesList.maxByOrNull { it.amount }
        val avgExpenseTicket = if (monthExpensesList.isNotEmpty()) {
            monthExpense / monthExpensesList.size.toDouble()
        } else {
            0.0
        }

        return ProFinancialInsights(
            dailyBurnRate = dailyBurnRate,
            dailyAverageSpending30d = dailyAverage30d,
            safeDailySpendRemaining = safeDailySpend,
            savingsEfficiencyScore = rawScore,
            savingsEfficiencyLabel = efficiencyLabel,
            projectedAnnualSavings = projectedAnnualSavings,
            expenseToIncomeRatioPercent = expenseRatio,
            largestSingleExpenseAmount = largestExpense?.amount ?: 0.0,
            largestSingleExpenseNote = largestExpense?.note?.ifBlank { largestExpense.categoryName } ?: "None",
            averageExpenseTicket = avgExpenseTicket,
            activeDaysInMonth = elapsedDays,
            remainingDaysInMonth = remainingDays
        )
    }

    fun computeExtendedReportAnalytics(
        reportTransactions: List<TransactionEntity>,
        sixMonthTrend: List<MonthlyTrendPoint>,
        currentMonthExpense: Double
    ): ExtendedReportAnalytics {
        val expenseTxs = reportTransactions.filter { it.type == TransactionType.EXPENSE.name }
        val totalExpense = expenseTxs.sumOf { it.amount }

        val paymentBreakdown = expenseTxs
            .groupBy { it.paymentMethod.ifBlank { "Other" } }
            .map { (method, list) ->
                val sum = list.sumOf { it.amount }
                val pct = if (totalExpense > 0.0) ((sum / totalExpense) * 100.0).toFloat() else 0f
                PaymentMethodSpendBreakdown(
                    methodLabel = method,
                    amount = sum,
                    percentage = pct,
                    transactionCount = list.size
                )
            }
            .sortedByDescending { it.amount }

        val activeTrendMonths = sixMonthTrend.filter { it.income > 0.0 || it.expense > 0.0 }
        val denom = activeTrendMonths.size.coerceAtLeast(1).toDouble()
        val avgExp6Mo = activeTrendMonths.sumOf { it.expense } / denom
        val avgInc6Mo = activeTrendMonths.sumOf { it.income } / denom
        val avgSav6Mo = (activeTrendMonths.sumOf { it.income - it.expense }) / denom

        val currentVsAvgPct = if (avgExp6Mo > 0.0) {
            (((currentMonthExpense - avgExp6Mo) / avgExp6Mo) * 100.0).toFloat()
        } else {
            null
        }

        val highestSpendPoint = sixMonthTrend.maxByOrNull { it.expense }
        val bestSavingsPoint = sixMonthTrend.maxByOrNull { it.income - it.expense }

        return ExtendedReportAnalytics(
            paymentMethodBreakdown = paymentBreakdown,
            averageMonthlyExpense6Mo = avgExp6Mo,
            averageMonthlyIncome6Mo = avgInc6Mo,
            averageMonthlySavings6Mo = avgSav6Mo,
            currentVsSixMonthAvgExpensePercent = currentVsAvgPct,
            highestSpendMonthLabel = highestSpendPoint?.shortLabel ?: "N/A",
            highestSpendMonthAmount = highestSpendPoint?.expense ?: 0.0,
            bestSavingsMonthLabel = bestSavingsPoint?.shortLabel ?: "N/A",
            bestSavingsMonthAmount = if (bestSavingsPoint != null) {
                bestSavingsPoint.income - bestSavingsPoint.expense
            } else {
                0.0
            }
        )
    }

    fun computeFilteredTransactionAnalysis(
        filteredTransactions: List<TransactionEntity>,
        highValueThreshold: Double = 100.0
    ): FilteredTransactionAnalysis {
        if (filteredTransactions.isEmpty()) {
            return FilteredTransactionAnalysis(highValueThreshold = highValueThreshold)
        }
        val incomeTxs = filteredTransactions.filter { it.type == TransactionType.INCOME.name }
        val expenseTxs = filteredTransactions.filter { it.type == TransactionType.EXPENSE.name }
        val totalInc = incomeTxs.sumOf { it.amount }
        val totalExp = expenseTxs.sumOf { it.amount }
        val highestTx = filteredTransactions.maxByOrNull { it.amount }
        val avgAmount = filteredTransactions.sumOf { it.amount } / filteredTransactions.size.toDouble()
        val sortedAmounts = filteredTransactions.map { it.amount }.sorted()
        val medianAmount = if (sortedAmounts.size % 2 == 1) {
            sortedAmounts[sortedAmounts.size / 2]
        } else {
            val mid = sortedAmounts.size / 2
            (sortedAmounts[mid - 1] + sortedAmounts[mid]) / 2.0
        }
        val topCategory = expenseTxs
            .groupBy { it.categoryName }
            .maxByOrNull { (_, list) -> list.sumOf { it.amount } }
            ?.key

        return FilteredTransactionAnalysis(
            totalCount = filteredTransactions.size,
            incomeCount = incomeTxs.size,
            expenseCount = expenseTxs.size,
            totalIncome = totalInc,
            totalExpense = totalExp,
            netAmount = totalInc - totalExp,
            averageTransactionAmount = avgAmount,
            medianTransactionAmount = medianAmount,
            highestTransactionAmount = highestTx?.amount ?: 0.0,
            highestTransactionLabel = highestTx?.note?.ifBlank { highestTx.categoryName } ?: "None",
            topCategoryName = topCategory,
            highValueThreshold = highValueThreshold
        )
    }

    fun computeGoalAnalytics(
        goals: List<FinancialGoalEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): Map<Long, GoalProAnalytics> {
        val dayMs = 24 * 60 * 60 * 1000L
        return goals.associate { goal ->
            val rawDays = ceil((goal.targetDateMillis - nowMillis).toDouble() / dayMs.toDouble()).toInt()
            val daysRemaining = max(0, rawDays)
            val monthsRemaining = max(0.25f, daysRemaining / 30.0f)
            val remaining = goal.remainingAmount
            val reqMonthly = if (remaining <= 0.0) {
                0.0
            } else {
                remaining / monthsRemaining.toDouble()
            }
            val reqWeekly = if (remaining <= 0.0) {
                0.0
            } else {
                val weeks = max(1.0, daysRemaining / 7.0)
                remaining / weeks
            }
            val reqDaily = if (remaining <= 0.0) {
                0.0
            } else {
                remaining / max(1, daysRemaining).toDouble()
            }
            val status = when {
                goal.isCompleted -> "Completed"
                daysRemaining == 0 -> "Past Target Date"
                goal.progressPercent >= 75f -> "Ahead of Pace"
                goal.progressPercent >= 35f -> "On Track"
                else -> "Needs Boost"
            }
            goal.id to GoalProAnalytics(
                goalId = goal.id,
                daysRemaining = daysRemaining,
                monthsRemaining = monthsRemaining,
                requiredMonthlyContribution = reqMonthly,
                requiredWeeklyContribution = reqWeekly,
                requiredDailySaving = reqDaily,
                paceStatusLabel = status
            )
        }
    }

    fun computeRecurringInsights(
        recurringTransactions: List<RecurringTransactionEntity>,
        thisMonthIncome: Double,
        nowMillis: Long = System.currentTimeMillis()
    ): RecurringProInsights {
        val activeRules = recurringTransactions.filter { it.isEnabled }
        val pausedRules = recurringTransactions.size - activeRules.size

        fun monthlyMultiplier(frequency: String): Double {
            return when (runCatching { RecurringFrequency.valueOf(frequency) }.getOrNull()) {
                RecurringFrequency.DAILY -> 30.0
                RecurringFrequency.WEEKLY -> 52.0 / 12.0
                RecurringFrequency.MONTHLY -> 1.0
                RecurringFrequency.YEARLY -> 1.0 / 12.0
                null -> 1.0
            }
        }

        val monthlyInc = activeRules
            .filter { it.type == TransactionType.INCOME.name }
            .sumOf { it.amount * monthlyMultiplier(it.frequency) }

        val monthlyExp = activeRules
            .filter { it.type == TransactionType.EXPENSE.name }
            .sumOf { it.amount * monthlyMultiplier(it.frequency) }

        val baselineIncome = max(thisMonthIncome, monthlyInc)
        val fixedCostRatio = if (baselineIncome > 0.0) {
            ((monthlyExp / baselineIncome) * 100.0).toFloat()
        } else {
            0f
        }

        val sevenDaysMs = 7L * 24 * 60 * 60 * 1000L
        val dueSoonRules = activeRules.filter { it.nextDueDateMillis <= nowMillis + sevenDaysMs }
        val dueSoonCount = dueSoonRules.size
        val dueSoonTotal = dueSoonRules.sumOf { it.amount }

        return RecurringProInsights(
            activeRuleCount = activeRules.size,
            pausedRuleCount = pausedRules,
            monthlyEquivalentRecurringIncome = monthlyInc,
            monthlyEquivalentRecurringExpense = monthlyExp,
            monthlyNetRecurringCashflow = monthlyInc - monthlyExp,
            annualizedRecurringExpenseCommitment = monthlyExp * 12.0,
            annualizedRecurringIncomeProjection = monthlyInc * 12.0,
            fixedCostToIncomePercent = fixedCostRatio,
            dueWithinNext7DaysCount = dueSoonCount,
            upcomingSevenDayTotal = dueSoonTotal
        )
    }
}
