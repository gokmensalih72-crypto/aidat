package com.example.util

import com.example.data.AidatFormatters
import com.example.data.ApartmentItem
import com.example.data.BankImportPreview
import com.example.data.CashTransaction
import com.example.data.MONTHS_TR
import com.example.data.ResidentImportRow
import com.example.data.TransactionType
import com.example.data.YearLedger
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

object CsvTools {
    private val trLocale = Locale.forLanguageTag("tr-TR")

    fun decodeCsvBytes(bytes: ByteArray): String {
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return String(bytes, Charsets.UTF_16LE)
        }
        return try {
            val decoder = Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            decoder.decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: CharacterCodingException) {
            try {
                String(bytes, Charset.forName("windows-1254"))
            } catch (_: Exception) {
                String(bytes, Charsets.ISO_8859_1)
            }
        }
    }

    fun parseCsvRows(rawText: String): List<List<String>> {
        val cleaned = rawText.removePrefix("\uFEFF")
        val lines = cleaned.split(Regex("""\r?\n""")).filter { it.isNotBlank() }
        if (lines.isEmpty()) return emptyList()

        val firstNonEmpty = lines.first()
        val delimiter = when {
            firstNonEmpty.contains(';') -> ';'
            firstNonEmpty.contains('\t') -> '\t'
            else -> ','
        }

        return lines.map { line -> splitCsvLine(line, delimiter) }
    }

    private fun splitCsvLine(line: String, delimiter: Char): List<String> {
        val cells = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        sb.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == delimiter && !inQuotes -> {
                    cells.add(sb.toString().trim())
                    sb.clear()
                }
                else -> sb.append(ch)
            }
            i++
        }
        cells.add(sb.toString().trim())
        return cells
    }

    fun parseResidentCsv(bytes: ByteArray): Result<List<ResidentImportRow>> {
        val rows = parseCsvRows(decodeCsvBytes(bytes))
        if (rows.size < 2) {
            return Result.failure(IllegalArgumentException("Dosyada içe aktarılacak sakin satırı bulunamadı"))
        }
        val headers = rows.first().map { it.lowercase(trLocale).trim() }
        val iNo = headers.indexOfFirst { it.contains("daire") || it == "no" }
        val iName = headers.indexOfFirst { it.startsWith("ad") || it.contains("isim") || it.contains("sakin") }
        val iPhone = headers.indexOfFirst { it.contains("tel") || it.contains("gsm") || it.contains("cep") }

        if (iNo < 0 || (iName < 0 && iPhone < 0)) {
            return Result.failure(IllegalArgumentException("Başlıklar bulunamadı: Daire No, Ad Soyad, Telefon"))
        }

        val result = mutableListOf<ResidentImportRow>()
        rows.drop(1).forEach { r ->
            val no = r.getOrNull(iNo)?.filter { it.isDigit() }?.toIntOrNull() ?: 0
            val name = if (iName >= 0) r.getOrNull(iName)?.trim().orEmpty() else ""
            val phoneRaw = if (iPhone >= 0) r.getOrNull(iPhone)?.trim().orEmpty() else ""
            val normalizedPhone = if (iPhone >= 0 && phoneRaw.isNotBlank()) {
                AidatFormatters.normalizeTurkishPhone(phoneRaw)
            } else null

            if (no > 0 && (name.isNotBlank() || !normalizedPhone.isNullOrBlank())) {
                result.add(ResidentImportRow(no = no, name = name, phone = normalizedPhone))
            }
        }
        return Result.success(result)
    }

    fun parseBankStatementCsv(bytes: ByteArray, year: Int): Result<BankImportPreview> {
        val rows = parseCsvRows(decodeCsvBytes(bytes))
        if (rows.size < 2) {
            return Result.failure(IllegalArgumentException("Dosyada içe aktarılacak satır bulunamadı"))
        }

        var headerIdx = 0
        for (i in 0 until minOf(rows.size, 15)) {
            val joined = rows[i].joinToString(" ") { it.lowercase(trLocale) }
            val hasAmount = joined.contains("tutar") || joined.contains("borç") || joined.contains("borc") ||
                joined.contains("işlem") || joined.contains("islem") || joined.contains("miktar") || joined.contains("amount")
            val hasDescOrDate = joined.contains("açıklama") || joined.contains("aciklama") ||
                joined.contains("tarih") || joined.contains("detay") || joined.contains("date")
            if (hasAmount && hasDescOrDate) {
                headerIdx = i
                break
            }
        }

        val headers = rows[headerIdx].map { it.lowercase(trLocale).trim() }
        val dateIdx = headers.indexOfFirst { it.contains("tarih") || it.contains("date") }
        val titleIdx = headers.indexOfFirst {
            it.contains("açıklama") || it.contains("aciklama") || it.contains("detay") ||
                it.contains("işlem") || it.contains("islem") || it.contains("alıcı") || it.contains("description")
        }
        val amountIdx = headers.indexOfFirst {
            it.contains("tutar") || it.contains("borç") || it.contains("borc") ||
                it.contains("miktar") || it.contains("amount") || it.contains("çıkan") || it.contains("cikan")
        }
        val catIdx = headers.indexOfFirst { it.contains("kategori") || it.contains("category") || it.contains("tür") || it.contains("tur") }
        val inIdx = headers.indexOfFirst { it.contains("alacak") || it.contains("gelen") || it.contains("yatan") }
        val typeIdx = headers.indexOfFirst { it == "tür" || it == "tur" || it == "tip" }

        if (amountIdx == -1 && inIdx == -1) {
            return Result.failure(IllegalArgumentException("Tutar sütunu bulunamadı (Başlıkta 'Tutar' veya 'Borç' olmalı)"))
        }

        val body = rows.drop(headerIdx + 1)
        val hasNegativeValues = amountIdx != -1 && body.any { row ->
            (AidatFormatters.parseTRNumber(row.getOrNull(amountIdx).orEmpty()) ?: 0.0) < 0.0
        }

        val expenses = mutableListOf<CashTransaction>()
        val extraIncomes = mutableListOf<CashTransaction>()
        var skippedDues = 0

        body.forEach { row ->
            if (row.all { it.isBlank() }) return@forEach
            var rawVal = if (amountIdx != -1) AidatFormatters.parseTRNumber(row.getOrNull(amountIdx).orEmpty()) else null
            var isIncome = false
            val incomingVal = if (inIdx != -1) abs(AidatFormatters.parseTRNumber(row.getOrNull(inIdx).orEmpty()) ?: 0.0) else 0.0
            val typeStr = if (typeIdx != -1) row.getOrNull(typeIdx)?.lowercase(trLocale).orEmpty() else ""

            when {
                incomingVal > 0.0 -> {
                    rawVal = incomingVal
                    isIncome = true
                }
                typeStr.contains("gelir") -> isIncome = true
                typeStr.contains("gider") -> isIncome = false
                inIdx == -1 && hasNegativeValues && rawVal != null -> isIncome = rawVal > 0.0
            }

            if (rawVal == null || rawVal == 0.0) return@forEach

            val title = if (titleIdx != -1) {
                row.getOrNull(titleIdx)?.trim().orEmpty().take(60).ifBlank { "Banka Hareketi" }
            } else {
                "Banka Hareketi"
            }

            if (isIncome && title.lowercase(trLocale).contains("aidat")) {
                skippedDues++
                return@forEach
            }

            val explicitCat = if (catIdx != -1 && catIdx != typeIdx) row.getOrNull(catIdx)?.trim().orEmpty() else ""
            val category = explicitCat.ifBlank {
                if (isIncome) "Diğer" else AidatFormatters.detectExpenseCategory(title)
            }

            val formattedDate = formatImportedDate(if (dateIdx != -1) row.getOrNull(dateIdx).orEmpty() else "")
            val tx = CashTransaction(
                id = 0L,
                year = year,
                type = if (isIncome) TransactionType.EXTRA_INCOME else TransactionType.EXPENSE,
                title = title,
                category = category,
                amount = abs(rawVal),
                date = formattedDate
            )

            if (isIncome) extraIncomes.add(tx) else expenses.add(tx)
        }

        return Result.success(
            BankImportPreview(
                expenses = expenses,
                extraIncomes = extraIncomes,
                skippedDuesCount = skippedDues
            )
        )
    }

    private fun formatImportedDate(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return AidatFormatters.todayShortTR()
        if (Regex("""^\d{4}-\d{2}-\d{2}""").containsMatchIn(trimmed)) {
            return AidatFormatters.formatDateTR(trimmed.take(10))
        }
        val dm = Regex("""^(\d{1,2})[./-](\d{1,2})[./-](\d{2,4})""").find(trimmed)
        if (dm != null) {
            val day = dm.groupValues[1].toIntOrNull() ?: 1
            val month = (dm.groupValues[2].toIntOrNull() ?: 1) - 1
            val yearRaw = dm.groupValues[3]
            val year = if (yearRaw.length == 2) 2000 + (yearRaw.toIntOrNull() ?: 26) else (yearRaw.toIntOrNull() ?: 2026)
            val cal = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month.coerceIn(0, 11))
                set(Calendar.DAY_OF_MONTH, day.coerceIn(1, 31))
            }
            return SimpleDateFormat("d MMM", trLocale).format(cal.time)
        }
        return trimmed.take(12)
    }

    private fun sanitizeCsvField(value: String): String =
        value.replace(Regex("""[\r\n]+"""), " ").replace("\"", "\"\"").trim()

    fun buildResidentTemplateCsv(apartments: List<ApartmentItem>): String {
        val rows = apartments.map { a ->
            val phoneFormatted = if (a.phone.isNotBlank()) "0${a.phone.removePrefix("90")}" else ""
            val cleanName = a.name.replace(Regex("""[;"\r\n]"""), " ")
            "${a.no};$cleanName;$phoneFormatted"
        }
        return "\uFEFFDaire No;Ad Soyad;Telefon\n" + rows.joinToString("\n")
    }

    fun buildAnnualDuesCsv(ledger: YearLedger): String {
        val headers = listOf("Daire No", "Ad Soyad", "Durum") + MONTHS_TR + listOf("Toplam Ödenen", "Kalan Aidat", "Yıllık Hedef")
        val rows = ledger.apartments.map { apt ->
            val s = AidatFormatters.computeAptStats(apt, ledger.monthlyFee)
            val status = when {
                apt.exempt -> "Yönetici Muaf"
                s.remaining == 0.0 && ledger.monthlyFee > 0.0 -> "Tamamlandı"
                else -> "Devam Ediyor"
            }
            val paymentCells = apt.payments.map { formatCsvNumber(it.amount) }
            (listOf(apt.no.toString(), "\"${sanitizeCsvField(apt.name)}\"", status) +
                paymentCells +
                listOf(formatCsvNumber(s.paid), formatCsvNumber(s.remaining), formatCsvNumber(s.annualTarget)))
                .joinToString(";")
        }
        return "\uFEFF" + (listOf(headers.joinToString(";")) + rows).joinToString("\n")
    }

    fun buildExpensesAndIncomeCsv(ledger: YearLedger): String {
        val sanitizeSimple = { v: String -> v.replace(Regex("""[;"\r\n]"""), " ").trim() }
        val expenseRows = ledger.expenses.map { ex ->
            listOf(sanitizeSimple(ex.date), sanitizeSimple(ex.title), sanitizeSimple(ex.category), "Gider", formatCsvNumber(ex.amount)).joinToString(";")
        }
        val incomeRows = ledger.extraIncomes.map { inc ->
            listOf(sanitizeSimple(inc.date), sanitizeSimple(inc.title), sanitizeSimple(inc.category), "Gelir", formatCsvNumber(inc.amount)).joinToString(";")
        }
        val allRows = expenseRows + incomeRows
        return "\uFEFFTarih;Açıklama;Kategori;Tür;Tutar\n" + allRows.joinToString("\n")
    }

    private fun formatCsvNumber(value: Double): String {
        val hasDec = abs(value % 1.0) > 0.001
        return if (hasDec) String.format(Locale.US, "%.2f", value).replace('.', ',')
        else value.toLong().toString()
    }
}
