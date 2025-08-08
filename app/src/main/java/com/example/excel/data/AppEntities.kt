package com.example.excel.data
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.ColumnInfo
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.example.excel.DebtEntry
import com.example.excel.PaymentEntry
import com.example.excel.FirmSummary

@Entity(tableName = "firm_summaries")
data class FirmSummaryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "firm_name") val name: String,
    @ColumnInfo(name = "total_debt") val totalDebt: Double,
    @ColumnInfo(name = "total_paid") val totalPaid: Double,
    @ColumnInfo(name = "debts_json") val debtsJson: String,
    @ColumnInfo(name = "payments_json") val paymentsJson: String,
    @ColumnInfo(name = "original_debt_names_json") val originalDebtNamesJson: String,
    @ColumnInfo(name = "original_payment_names_json") val originalPaymentNamesJson: String,
    // Add the new unique debt identifier field
    @ColumnInfo(name = "unique_debt_id") val uniqueDebtId: String?
)
fun FirmSummary.toEntity(id: Long = this.id): FirmSummaryEntity {
    val gson = Gson()
    return FirmSummaryEntity(
        id = id,
        name = this.name,
        totalDebt = this.totalDebt,
        totalPaid = this.totalPaid,
        debtsJson = gson.toJson(this.debts),
        paymentsJson = gson.toJson(this.payments),
        originalDebtNamesJson = gson.toJson(this.originalDebtNames),
        originalPaymentNamesJson = gson.toJson(this.originalPaymentNames),
        // Persist the uniqueDebtId
        uniqueDebtId = this.uniqueDebtId
    )
}

fun FirmSummaryEntity.toDomain(): FirmSummary {
    val gson = Gson()
    val debtListType = object : TypeToken<List<DebtEntry>>() {}.type
    val paymentListType = object : TypeToken<List<PaymentEntry>>() {}.type
    val stringSetType = object : TypeToken<Set<String>>() {}.type

    return FirmSummary(
        id = this.id,
        name = this.name,
        totalDebt = this.totalDebt,
        totalPaid = this.totalPaid,
        debts = gson.fromJson(this.debtsJson, debtListType),
        payments = gson.fromJson(this.paymentsJson, paymentListType),
        originalDebtNames = gson.fromJson(this.originalDebtNamesJson, stringSetType),
        originalPaymentNames = gson.fromJson(this.originalPaymentNamesJson, stringSetType),
        remainingDebt = totalDebt-totalPaid,
        // Populate the uniqueDebtId from the entity
        uniqueDebtId = this.uniqueDebtId
    )
}