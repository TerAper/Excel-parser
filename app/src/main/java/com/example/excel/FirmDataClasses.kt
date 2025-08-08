package com.example.excel

import androidx.annotation.StringRes

enum class FilterType(@StringRes val displayNameResId: Int) {
    ALL(R.string.filter_all),
    PAID(R.string.filter_paid_only),
    UNPAID(R.string.filter_unpaid_only)
}
enum class Language(val code: String, @StringRes val displayNameResId: Int) {
    ENGLISH("en", R.string.language_english),
    ARMENIAN("hy", R.string.language_armenian);

    companion object {
        fun fromCode(code: String?): Language {
            return entries.firstOrNull { it.code == code } ?: ENGLISH
        }
    }
}

data class ColumnConfig(
    val nameCol: Int,
    val serialIdCol: Int,
    val amountCol: Int,
    val dateCol: Int,
    val uniqueIdCol: Int
) {
    companion object {
        val DEFAULT_EXPECTED = ColumnConfig(4, 1, 9, 7, uniqueIdCol = 2)
        val DEFAULT_PAID = ColumnConfig(7, 1, 5, 0,-1)
    }
}

data class DebtEntry(
    val rawName: String,
    val serialId: String,
    val amount: Double,
    val date: String,
    val uniqueDebtId: String? = null
)

data class PaymentEntry(
    val rawName: String,
    val serialId: String,
    val amount: Double,
    val date: String,
)

data class FirmSummary(
    val id: Long = 0L,
    var name: String,
    val totalDebt: Double,
    val totalPaid: Double,
    val debts: List<DebtEntry>,
    val payments: List<PaymentEntry>,
    val remainingDebt: Double,
    val originalDebtNames: Set<String>,
    val originalPaymentNames: Set<String>,
    var uniqueDebtId: String? = null
)