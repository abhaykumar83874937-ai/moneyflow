package com.pushkar.moneyflow.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class TransactionType(val label: String) {
    EXPENSE("Expense"),
    INCOME("Income")
}

enum class PaymentMethod(val label: String) {
    CASH("Cash"),
    CARD("Card"),
    BANK_TRANSFER("Bank Transfer"),
    DIGITAL_WALLET("Digital Wallet"),
    OTHER("Other")
}

enum class RecurringFrequency(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    YEARLY("Yearly")
}

data class CurrencyOption(
    val code: String,
    val symbol: String,
    val name: String,
    val decimalDigits: Int = 2,
    val useIndianGrouping: Boolean = false
) {
    val fullDisplayLabel: String
        get() = "$code — $name ($symbol)"
}

object SupportedCurrencies {
    const val DEFAULT_CURRENCY_CODE = "INR"

    val list = listOf(
        CurrencyOption("INR", "₹", "Indian Rupee", decimalDigits = 2, useIndianGrouping = true),
        CurrencyOption("USD", "$", "US Dollar", decimalDigits = 2),
        CurrencyOption("EUR", "€", "Euro", decimalDigits = 2),
        CurrencyOption("GBP", "£", "British Pound", decimalDigits = 2),
        CurrencyOption("JPY", "¥", "Japanese Yen", decimalDigits = 0),
        CurrencyOption("CAD", "C$", "Canadian Dollar", decimalDigits = 2),
        CurrencyOption("AUD", "A$", "Australian Dollar", decimalDigits = 2)
    )

    fun isSupported(code: String): Boolean =
        list.any { it.code.equals(code.trim(), ignoreCase = true) }

    fun optionFor(code: String): CurrencyOption =
        list.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) } ?: list.first()

    fun symbolFor(code: String): String = optionFor(code).symbol
}

enum class NameValidationResult(val isValid: Boolean, val errorMessage: String?) {
    VALID(true, null),
    EMPTY(false, "Please enter your name."),
    ONLY_SPACES(false, "Name cannot contain only spaces."),
    TOO_SHORT(false, "Name must be at least 2 characters.")
}

object OnboardingValidator {
    fun validateName(rawInput: String): NameValidationResult {
        if (rawInput.isEmpty()) {
            return NameValidationResult.EMPTY
        }
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return NameValidationResult.ONLY_SPACES
        }
        if (trimmed.length < 2) {
            return NameValidationResult.TOO_SHORT
        }
        return NameValidationResult.VALID
    }

    fun canCompleteOnboarding(rawName: String, currencyCode: String): Boolean {
        return validateName(rawName).isValid && SupportedCurrencies.isSupported(currencyCode)
    }
}

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Double,
    val type: String, // "EXPENSE" or "INCOME"
    val categoryName: String,
    val categoryIcon: String,
    val categoryColorHex: Long,
    val dateMillis: Long,
    val yearMonth: String, // "YYYY-MM"
    val note: String,
    val paymentMethod: String,
    val isSampleData: Boolean = false,
    val recurringSourceId: Long? = null,
    val recurringPeriodKey: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String, // "EXPENSE" or "INCOME"
    val iconKey: String,
    val colorHex: Long,
    val isDefault: Boolean = true
)

@Entity(tableName = "budgets")
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val yearMonth: String, // "YYYY-MM"
    val categoryName: String, // "OVERALL" or exact category name
    val limitAmount: Double,
    val warningThresholdPercent: Int = 80
)

@Entity(tableName = "recurring_transactions")
data class RecurringTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Double,
    val type: String, // "EXPENSE" or "INCOME"
    val categoryName: String,
    val categoryIcon: String,
    val categoryColorHex: Long,
    val paymentMethod: String,
    val note: String,
    val frequency: String, // "DAILY", "WEEKLY", "MONTHLY", "YEARLY"
    val startDateMillis: Long,
    val nextDueDateMillis: Long,
    val lastProcessedDateMillis: Long? = null,
    val isEnabled: Boolean = true,
    val reminderDaysBefore: Int = 1, // -1 = Off, 0 = On due date, 1/3/7 = days before
    val autoRecordEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "financial_goals")
data class FinancialGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val targetAmount: Double,
    val savedAmount: Double,
    val targetDateMillis: Long,
    val iconKey: String = "wallet",
    val colorHex: Long = 0xFF10B981,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
) {
    val remainingAmount: Double
        get() = (targetAmount - savedAmount).coerceAtLeast(0.0)

    val progressPercent: Float
        get() = if (targetAmount > 0.0) ((savedAmount / targetAmount) * 100.0).toFloat() else 0f

    val progressFraction: Float
        get() = (progressPercent / 100f).coerceIn(0f, 1f)

    val isCompleted: Boolean
        get() = targetAmount > 0.0 && savedAmount >= targetAmount
}

@Entity(tableName = "user_settings")
data class UserSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val profileName: String = "",
    val draftProfileName: String = "",
    val currencyCode: String = SupportedCurrencies.DEFAULT_CURRENCY_CODE,
    val themeMode: String = "SYSTEM", // "LIGHT", "DARK", "SYSTEM"
    val dynamicColorEnabled: Boolean = false,
    val budgetAlertsEnabled: Boolean = true,
    val dailyReminderEnabled: Boolean = false,
    val recurringAlertsEnabled: Boolean = true,
    val goalRemindersEnabled: Boolean = true,
    val rewardedAdsWatchedCount: Int = 0,
    val temporaryProExpiresAtMillis: Long = 0L,
    val onboardingCompleted: Boolean = false
) {
    val hasValidProfile: Boolean
        get() = OnboardingValidator.validateName(profileName).isValid &&
            SupportedCurrencies.isSupported(currencyCode)

    val isOnboardingRequired: Boolean
        get() = !hasValidProfile

    fun isTemporaryProActive(nowMillis: Long = System.currentTimeMillis()): Boolean =
        temporaryProExpiresAtMillis > nowMillis
}

object DefaultCategories {
    val expenseCategories = listOf(
        CategoryEntity(name = "Food", type = "EXPENSE", iconKey = "food", colorHex = 0xFFF97316, isDefault = true),
        CategoryEntity(name = "Shopping", type = "EXPENSE", iconKey = "shopping", colorHex = 0xFFEC4899, isDefault = true),
        CategoryEntity(name = "Transport", type = "EXPENSE", iconKey = "transport", colorHex = 0xFF3B82F6, isDefault = true),
        CategoryEntity(name = "Bills", type = "EXPENSE", iconKey = "bills", colorHex = 0xFFEF4444, isDefault = true),
        CategoryEntity(name = "Education", type = "EXPENSE", iconKey = "education", colorHex = 0xFF8B5CF6, isDefault = true),
        CategoryEntity(name = "Health", type = "EXPENSE", iconKey = "health", colorHex = 0xFF14B8A6, isDefault = true),
        CategoryEntity(name = "Entertainment", type = "EXPENSE", iconKey = "entertainment", colorHex = 0xFFF59E0B, isDefault = true),
        CategoryEntity(name = "Other", type = "EXPENSE", iconKey = "other", colorHex = 0xFF64748B, isDefault = true)
    )

    val incomeCategories = listOf(
        CategoryEntity(name = "Salary", type = "INCOME", iconKey = "salary", colorHex = 0xFF10B981, isDefault = true),
        CategoryEntity(name = "Business", type = "INCOME", iconKey = "business", colorHex = 0xFF0EA5E9, isDefault = true),
        CategoryEntity(name = "Gift", type = "INCOME", iconKey = "gift", colorHex = 0xFFA855F7, isDefault = true),
        CategoryEntity(name = "Other", type = "INCOME", iconKey = "other", colorHex = 0xFF64748B, isDefault = true)
    )

    val allDefaults: List<CategoryEntity> = expenseCategories + incomeCategories
}

object FinanceFormatters {
    private val standardSymbols = DecimalFormatSymbols(Locale.US)
    private val standardFormat = DecimalFormat("#,##0.00", standardSymbols)
    private val wholeFormat = DecimalFormat("#,##0", standardSymbols)

    fun formatIndianNumber(absAmount: Double, includeDecimals: Boolean = true): String {
        val formattedFixed = if (includeDecimals) {
            String.format(Locale.US, "%.2f", absAmount)
        } else {
            String.format(Locale.US, "%.0f", absAmount)
        }
        val parts = formattedFixed.split(".")
        val intPart = parts[0]
        val decPart = if (parts.size > 1) ".${parts[1]}" else ""

        if (intPart.length <= 3) {
            return intPart + decPart
        }
        val lastThree = intPart.takeLast(3)
        val rest = intPart.dropLast(3)
        val groupedRest = rest.reversed().chunked(2).joinToString(",").reversed()
        return "$groupedRest,$lastThree$decPart"
    }

    fun formatCurrency(
        amount: Double,
        currencyCode: String,
        showSign: Boolean = false,
        isIncome: Boolean? = null
    ): String {
        val option = SupportedCurrencies.optionFor(currencyCode)
        val absAmount = kotlin.math.abs(amount)
        val formattedNumber = when {
            option.useIndianGrouping -> formatIndianNumber(absAmount, includeDecimals = option.decimalDigits > 0)
            option.decimalDigits == 0 -> wholeFormat.format(absAmount)
            else -> standardFormat.format(absAmount)
        }
        val prefix = when {
            isIncome == true -> "+"
            isIncome == false -> "-"
            showSign && amount > 0 -> "+"
            amount < 0 -> "-"
            else -> ""
        }
        return "$prefix${option.symbol}$formattedNumber"
    }

    fun toYearMonth(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
        return sdf.format(Date(millis))
    }

    fun toIsoDate(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date(millis))
    }

    fun currentYearMonth(): String = toYearMonth(System.currentTimeMillis())

    fun formatYearMonthDisplay(yearMonth: String): String {
        return try {
            val parser = SimpleDateFormat("yyyy-MM", Locale.US)
            val date = parser.parse(yearMonth) ?: Date()
            SimpleDateFormat("MMMM yyyy", Locale.US).format(date)
        } catch (e: Exception) {
            yearMonth
        }
    }

    fun formatShortMonth(yearMonth: String): String {
        return try {
            val parser = SimpleDateFormat("yyyy-MM", Locale.US)
            val date = parser.parse(yearMonth) ?: Date()
            SimpleDateFormat("MMM", Locale.US).format(date)
        } catch (e: Exception) {
            yearMonth.takeLast(2)
        }
    }

    fun formatDateDisplay(millis: Long): String {
        val sdf = SimpleDateFormat("MMM d, yyyy", Locale.US)
        return sdf.format(Date(millis))
    }

    fun formatDateTimeDisplay(millis: Long): String {
        val sdf = SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.US)
        return sdf.format(Date(millis))
    }

    fun shiftYearMonth(yearMonth: String, deltaMonths: Int): String {
        return try {
            val parts = yearMonth.split("-")
            val cal = Calendar.getInstance()
            cal.set(Calendar.YEAR, parts[0].toInt())
            cal.set(Calendar.MONTH, parts[1].toInt() - 1)
            cal.set(Calendar.DAY_OF_MONTH, 1)
            cal.add(Calendar.MONTH, deltaMonths)
            SimpleDateFormat("yyyy-MM", Locale.US).format(cal.time)
        } catch (e: Exception) {
            currentYearMonth()
        }
    }

    fun lastSixYearMonths(anchorYearMonth: String): List<String> {
        return (-5..0).map { offset -> shiftYearMonth(anchorYearMonth, offset) }
    }

    fun computeNextDueDate(fromMillis: Long, frequency: RecurringFrequency): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = fromMillis }
        when (frequency) {
            RecurringFrequency.DAILY -> cal.add(Calendar.DAY_OF_YEAR, 1)
            RecurringFrequency.WEEKLY -> cal.add(Calendar.WEEK_OF_YEAR, 1)
            RecurringFrequency.MONTHLY -> cal.add(Calendar.MONTH, 1)
            RecurringFrequency.YEARLY -> cal.add(Calendar.YEAR, 1)
        }
        return cal.timeInMillis
    }
}
