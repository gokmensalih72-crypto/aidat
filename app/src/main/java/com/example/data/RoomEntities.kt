package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "building_settings")
data class BuildingSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val apartmentName: String = "Apartman Aidat Takip",
    val location: String = "Konum belirtilmedi",
    val selectedYear: Int = 2026
)

@Entity(tableName = "year_configs")
data class YearConfigEntity(
    @PrimaryKey val year: Int,
    val monthlyFee: Double = 0.0
)

@Entity(tableName = "apartments")
data class ApartmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val year: Int,
    val no: Int,
    val name: String,
    val exempt: Boolean = false,
    val phone: String = "",
    val paymentsJson: String = emptyPaymentsJson()
)

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val year: Int,
    val isExtraIncome: Boolean,
    val title: String,
    val category: String,
    val amount: Double,
    val date: String,
    val createdAt: Long = System.currentTimeMillis()
)

fun emptyPaymentsJson(): String = serializePayments(List(12) { MonthlyPayment(it) })

fun serializePayments(payments: List<MonthlyPayment>): String {
    val array = JSONArray()
    for (i in 0 until 12) {
        val p = payments.getOrNull(i) ?: MonthlyPayment(i)
        val obj = JSONObject()
        obj.put("amount", p.amount)
        obj.put("date", p.date)
        array.put(obj)
    }
    return array.toString()
}

fun deserializePayments(json: String): List<MonthlyPayment> {
    val list = MutableList(12) { MonthlyPayment(it) }
    try {
        val array = JSONArray(json)
        for (i in 0 until minOf(12, array.length())) {
            val obj = array.optJSONObject(i) ?: continue
            list[i] = MonthlyPayment(
                monthIndex = i,
                amount = obj.optDouble("amount", 0.0).let { if (it.isNaN()) 0.0 else it },
                date = obj.optString("date", "")
            )
        }
    } catch (_: Exception) {
        // Fallback to zeroed 12-month list
    }
    return list
}

fun ApartmentEntity.toDomain(): ApartmentItem = ApartmentItem(
    id = id,
    year = year,
    no = no,
    name = name,
    exempt = exempt,
    phone = phone,
    payments = deserializePayments(paymentsJson)
)

fun TransactionEntity.toDomain(): CashTransaction = CashTransaction(
    id = id,
    year = year,
    type = if (isExtraIncome) TransactionType.EXTRA_INCOME else TransactionType.EXPENSE,
    title = title,
    category = category,
    amount = amount,
    date = date
)

fun BuildingSettingsEntity.toDomain(): BuildingSettings = BuildingSettings(
    apartmentName = apartmentName,
    location = location,
    selectedYear = selectedYear
)
