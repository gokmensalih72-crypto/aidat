package com.example.data

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

val MONTHS_TR = listOf(
    "Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran",
    "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık"
)

val EXPENSE_CATEGORIES = listOf(
    "Elektrik", "Su", "Doğalgaz", "Temizlik", "Asansör", "Bakım / Onarım", "Diğer"
)

val EXTRA_INCOME_CATEGORIES = listOf(
    "Ek Toplanan / Demirbaş", "Onarım Katkısı", "Kira / Ortak Alan", "Faiz / Nemalandırma", "Diğer"
)

enum class TransactionType {
    EXPENSE,
    EXTRA_INCOME
}

enum class OverviewFilter {
    ALL,
    PENDING,
    FULL,
    PAID
}

data class MonthlyPayment(
    val monthIndex: Int,
    val amount: Double = 0.0,
    val date: String = ""
)

data class ApartmentItem(
    val id: Long,
    val year: Int,
    val no: Int,
    val name: String,
    val exempt: Boolean,
    val phone: String = "",
    val payments: List<MonthlyPayment> = List(12) { MonthlyPayment(it) }
)

data class CashTransaction(
    val id: Long,
    val year: Int,
    val type: TransactionType,
    val title: String,
    val category: String,
    val amount: Double,
    val date: String
)

data class BuildingSettings(
    val apartmentName: String = "Apartman Aidat Takip",
    val location: String = "Konum belirtilmedi",
    val selectedYear: Int = 2026
)

data class YearLedger(
    val year: Int,
    val monthlyFee: Double = 0.0,
    val apartments: List<ApartmentItem> = emptyList(),
    val expenses: List<CashTransaction> = emptyList(),
    val extraIncomes: List<CashTransaction> = emptyList()
)

data class AptStats(
    val paid: Double,
    val annualTarget: Double,
    val remaining: Double,
    val paidMonthsCount: Int,
    val partialMonthsCount: Int,
    val progressRatio: Float
)

data class GlobalStats(
    val totalPaid: Double,
    val totalTarget: Double,
    val totalRemaining: Double,
    val totalExpenses: Double,
    val totalExtraIncome: Double,
    val netBalance: Double,
    val percent: Double,
    val fullyPaidCount: Int,
    val pendingCount: Int,
    val activeCount: Int,
    val paidAnyCount: Int
)

data class ResidentImportRow(
    val no: Int,
    val name: String,
    val phone: String?
)

data class BankImportPreview(
    val expenses: List<CashTransaction>,
    val extraIncomes: List<CashTransaction>,
    val skippedDuesCount: Int
)

object AidatFormatters {
    private val trLocale = Locale.forLanguageTag("tr-TR")

    fun formatTL(value: Double): String {
        val safe = if (value.isNaN() || value.isInfinite()) 0.0 else value
        val hasDecimals = abs(safe % 1.0) > 0.001
        val nf = NumberFormat.getNumberInstance(trLocale).apply {
            minimumFractionDigits = if (hasDecimals) 2 else 0
            maximumFractionDigits = 2
        }
        return "${nf.format(safe)} ₺"
    }

    fun todayISO(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date())
    }

    fun todayShortTR(): String {
        val sdf = SimpleDateFormat("d MMM", trLocale)
        return sdf.format(Date())
    }

    fun formatMillisToISO(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date(millis))
    }

    fun formatDateTR(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val isoRegex = Regex("""^(\d{4})-(\d{2})-(\d{2})$""")
        val match = isoRegex.matchEntire(trimmed) ?: return trimmed
        val y = match.groupValues[1].toIntOrNull() ?: return trimmed
        val m = (match.groupValues[2].toIntOrNull() ?: return trimmed) - 1
        val d = match.groupValues[3].toIntOrNull() ?: return trimmed
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, y)
            set(Calendar.MONTH, m)
            set(Calendar.DAY_OF_MONTH, d)
        }
        return SimpleDateFormat("d MMM", trLocale).format(cal.time)
    }

    fun normalizeTurkishPhone(raw: String): String {
        var digits = raw.filter { it.isDigit() }
        if (digits.startsWith("00")) digits = digits.drop(2)
        if (digits.startsWith("0")) digits = digits.drop(1)
        if (digits.length == 10) digits = "90$digits"
        return digits
    }

    fun formatPhoneDisplay(normalized: String): String {
        if (normalized.isBlank()) return ""
        return if (normalized.startsWith("90") && normalized.length == 12) {
            "0${normalized.substring(2, 5)} ${normalized.substring(5, 8)} ${normalized.substring(8, 10)} ${normalized.substring(10, 12)}"
        } else {
            "+$normalized"
        }
    }

    fun parseTRNumber(raw: String): Double? {
        var cleaned = raw.trim().replace(Regex("""[^\d,.\-]"""), "")
        if (cleaned.isEmpty()) return null
        cleaned = when {
            cleaned.contains(".") && cleaned.contains(",") ->
                cleaned.replace(".", "").replace(",", ".")
            cleaned.contains(",") ->
                cleaned.replace(",", ".")
            else -> cleaned
        }
        return cleaned.toDoubleOrNull()
    }

    fun detectExpenseCategory(text: String): String {
        val t = text.lowercase(trLocale)
        return when {
            t.contains("elektrik") || t.contains("sepas") || t.contains("enerji") || t.contains("ck ") || t.contains("edaş") -> "Elektrik"
            t.contains("su ") || t.contains("aski") || t.contains("iski") || t.contains("su fatura") -> "Su"
            t.contains("doğalgaz") || t.contains("dogalgaz") || t.contains("aksagaz") || t.contains("gaz") -> "Doğalgaz"
            t.contains("temizlik") || t.contains("kapıcı") || t.contains("kapici") || t.contains("görevli") -> "Temizlik"
            t.contains("asansör") || t.contains("asansor") -> "Asansör"
            t.contains("bakım") || t.contains("bakim") || t.contains("onarım") || t.contains("onarim") || t.contains("tamir") -> "Bakım / Onarım"
            else -> "Diğer"
        }
    }

    fun expenseMatchesMonth(dateStr: String, monthIndex: Int): Boolean {
        if (dateStr.isBlank() || monthIndex !in 0..11) return false
        val lower = dateStr.lowercase(trLocale)
        val shortNames = listOf("oca", "şub", "mar", "nis", "may", "haz", "tem", "ağu", "eyl", "eki", "kas", "ara")
        val shortAscii = listOf("oca", "sub", "mar", "nis", "may", "haz", "tem", "agu", "eyl", "eki", "kas", "ara")
        if (lower.contains(shortNames[monthIndex]) || lower.contains(shortAscii[monthIndex])) return true
        val isoRegex = Regex("""^(\d{4})-(\d{2})-(\d{2})""")
        val m = isoRegex.find(lower)
        if (m != null) {
            return (m.groupValues[2].toIntOrNull()?.minus(1)) == monthIndex
        }
        return false
    }

    fun sanitizeFileName(name: String): String {
        val cleaned = name.trim().replace(Regex("""[\\/:*?"<>|\s]+"""), "_")
        return cleaned.ifBlank { "Apartman_Aidat" }
    }

    fun computeAptStats(apt: ApartmentItem, monthlyFee: Double): AptStats {
        val paid = apt.payments.sumOf { max(0.0, it.amount) }
        val annualTarget = if (apt.exempt) 0.0 else max(0.0, monthlyFee) * 12.0
        val remaining = max(0.0, annualTarget - paid)
        val paidMonthsCount = if (monthlyFee > 0.0) {
            apt.payments.count { it.amount >= monthlyFee }
        } else {
            apt.payments.count { it.amount > 0.0 }
        }
        val partialMonthsCount = if (monthlyFee > 0.0) {
            apt.payments.count { it.amount > 0.0 && it.amount < monthlyFee }
        } else 0
        val ratio = if (annualTarget > 0.0) {
            (paid / annualTarget).coerceIn(0.0, 1.0).toFloat()
        } else 1f
        return AptStats(
            paid = paid,
            annualTarget = annualTarget,
            remaining = remaining,
            paidMonthsCount = paidMonthsCount,
            partialMonthsCount = partialMonthsCount,
            progressRatio = ratio
        )
    }

    fun computeGlobalStats(ledger: YearLedger): GlobalStats {
        var totalPaid = 0.0
        var totalTarget = 0.0
        var fullyPaidCount = 0
        var pendingCount = 0
        var activeCount = 0
        var paidAnyCount = 0

        ledger.apartments.forEach { apt ->
            val s = computeAptStats(apt, ledger.monthlyFee)
            totalPaid += s.paid
            totalTarget += s.annualTarget
            if (!apt.exempt) {
                activeCount++
                if (s.paid > 0.0) paidAnyCount++
                if (s.remaining == 0.0 && ledger.monthlyFee > 0.0) fullyPaidCount++
                else pendingCount++
            }
        }

        val totalExpenses = ledger.expenses.sumOf { max(0.0, it.amount) }
        val totalExtraIncome = ledger.extraIncomes.sumOf { max(0.0, it.amount) }
        val netBalance = (totalPaid + totalExtraIncome) - totalExpenses
        val totalRemaining = max(0.0, totalTarget - totalPaid)
        val percent = if (totalTarget > 0.0) {
            min(100.0, round((totalPaid / totalTarget) * 1000.0) / 10.0)
        } else 0.0

        return GlobalStats(
            totalPaid = totalPaid,
            totalTarget = totalTarget,
            totalRemaining = totalRemaining,
            totalExpenses = totalExpenses,
            totalExtraIncome = totalExtraIncome,
            netBalance = netBalance,
            percent = percent,
            fullyPaidCount = fullyPaidCount,
            pendingCount = pendingCount,
            activeCount = activeCount,
            paidAnyCount = paidAnyCount
        )
    }

    fun buildResidentMessage(
        apt: ApartmentItem,
        stats: AptStats,
        settings: BuildingSettings,
        year: Int,
        monthlyFee: Double
    ): String {
        val unpaidMonths = apt.payments.mapIndexedNotNull { idx, p ->
            if (monthlyFee > 0.0 && p.amount < monthlyFee) MONTHS_TR[idx]
            else if (monthlyFee == 0.0 && p.amount <= 0.0) MONTHS_TR[idx]
            else null
        }

        return when {
            apt.exempt -> {
                "Sayın ${apt.name},\n\n${settings.apartmentName} (${settings.location}) $year yılı aidat tablosunda yönetici muafiyetiniz kayıtlıdır. Emeğiniz için teşekkür ederiz."
            }
            stats.remaining == 0.0 && monthlyFee > 0.0 -> {
                "Sayın ${apt.name} (Daire ${apt.no}),\n\n${settings.apartmentName} $year yılı toplam ${formatTL(stats.paid)} aidat ödemenizin tamamı alınmıştır. Duyarlılığınız için teşekkür eder, iyi günler dileriz.\n\nApartman Yönetimi"
            }
            else -> {
                val previewMonths = unpaidMonths.take(6).joinToString(", ") +
                    if (unpaidMonths.size > 6) "..." else ""
                "Sayın ${apt.name} (Daire ${apt.no}),\n\n${settings.apartmentName} $year yılı aidat takip özetiniz aşağıdadır:\n" +
                    "• Toplam Ödenen: ${formatTL(stats.paid)}\n" +
                    "• Kalan Bakiye: ${formatTL(stats.remaining)}\n" +
                    "• Bekleyen Aylar: ${previewMonths.ifBlank { "-" }}\n\n" +
                    "Müsait olduğunuzda ödemenizi iletmenizi rica eder, iyi günler dileriz.\n\nApartman Yönetimi"
            }
        }
    }

    fun isResidentInfoFilled(apt: ApartmentItem): Boolean {
        val defaultPattern = Regex("""^Daire \d+( \(Yönetici\))?$""")
        return apt.phone.isNotBlank() || !defaultPattern.matches(apt.name.trim())
    }
}
