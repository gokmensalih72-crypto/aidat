package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max

data class ActiveYearSnapshot(
    val settings: BuildingSettings,
    val availableYears: List<Int>,
    val ledger: YearLedger
)

class AidatRepository(private val dao: AidatDao) {

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeSnapshot: Flow<ActiveYearSnapshot> = dao.observeSettings()
        .map { it?.toDomain() ?: BuildingSettings() }
        .flatMapLatest { settings ->
            combine(
                dao.observeYearConfigs(),
                dao.observeApartmentsForYear(settings.selectedYear),
                dao.observeTransactionsForYear(settings.selectedYear)
            ) { configs, aptEntities, txEntities ->
                val yearSet = sortedSetOf<Int>()
                for (y in 2026..2040) yearSet.add(y)
                configs.forEach { yearSet.add(it.year) }
                yearSet.add(settings.selectedYear)

                val fee = configs.firstOrNull { it.year == settings.selectedYear }?.monthlyFee ?: 0.0
                val apartments = aptEntities.map { it.toDomain() }
                val transactions = txEntities.map { it.toDomain() }

                ActiveYearSnapshot(
                    settings = settings,
                    availableYears = yearSet.toList(),
                    ledger = YearLedger(
                        year = settings.selectedYear,
                        monthlyFee = fee,
                        apartments = apartments,
                        expenses = transactions.filter { it.type == TransactionType.EXPENSE },
                        extraIncomes = transactions.filter { it.type == TransactionType.EXTRA_INCOME }
                    )
                )
            }
        }

    suspend fun ensureInitialized() = withContext(Dispatchers.IO) {
        if (dao.getSettings() == null) {
            dao.upsertSettings(BuildingSettingsEntity())
        }
        val configs = dao.getAllYearConfigs()
        if (configs.isEmpty()) {
            dao.upsertYearConfig(YearConfigEntity(year = 2026, monthlyFee = 0.0))
            dao.upsertYearConfig(YearConfigEntity(year = 2027, monthlyFee = 0.0))
        }
    }

    suspend fun switchYear(targetYear: Int) = withContext(Dispatchers.IO) {
        ensureYearExists(targetYear, customFee = null)
        val current = dao.getSettings() ?: BuildingSettingsEntity()
        dao.upsertSettings(current.copy(selectedYear = targetYear))
    }

    suspend fun createAndSwitchYear(targetYear: Int, monthlyFee: Double) = withContext(Dispatchers.IO) {
        ensureYearExists(targetYear, customFee = max(0.0, monthlyFee))
        val current = dao.getSettings() ?: BuildingSettingsEntity()
        dao.upsertSettings(current.copy(selectedYear = targetYear))
    }

    private suspend fun ensureYearExists(targetYear: Int, customFee: Double?) {
        if (dao.getYearConfig(targetYear) != null) return
        val configs = dao.getAllYearConfigs().sortedBy { it.year }
        val sourceConfig = configs.lastOrNull { it.year < targetYear } ?: configs.firstOrNull()
        val inheritedFee = customFee ?: sourceConfig?.monthlyFee ?: 0.0
        dao.upsertYearConfig(YearConfigEntity(year = targetYear, monthlyFee = inheritedFee))

        if (sourceConfig != null) {
            val baseApts = dao.getApartmentsForYear(sourceConfig.year)
            if (baseApts.isNotEmpty()) {
                val cloned = baseApts.map { apt ->
                    ApartmentEntity(
                        year = targetYear,
                        no = apt.no,
                        name = apt.name,
                        exempt = apt.exempt,
                        phone = apt.phone,
                        paymentsJson = emptyPaymentsJson()
                    )
                }
                dao.insertApartments(cloned)
            }
        }
    }

    suspend fun updateBuildingInfo(name: String, location: String) = withContext(Dispatchers.IO) {
        val current = dao.getSettings() ?: BuildingSettingsEntity()
        dao.upsertSettings(
            current.copy(
                apartmentName = name.trim().ifBlank { current.apartmentName },
                location = location.trim().ifBlank { current.location }
            )
        )
    }

    suspend fun updateMonthlyFee(year: Int, fee: Double) = withContext(Dispatchers.IO) {
        dao.upsertYearConfig(YearConfigEntity(year = year, monthlyFee = max(0.0, fee)))
    }

    suspend fun addApartment(
        year: Int,
        no: Int,
        name: String,
        exempt: Boolean,
        phone: String = ""
    ) = withContext(Dispatchers.IO) {
        ensureYearExists(year, customFee = null)
        dao.insertApartment(
            ApartmentEntity(
                year = year,
                no = no,
                name = name.trim(),
                exempt = exempt,
                phone = AidatFormatters.normalizeTurkishPhone(phone),
                paymentsJson = emptyPaymentsJson()
            )
        )
    }

    suspend fun updateApartmentInfo(
        aptId: Long,
        no: Int,
        name: String,
        phone: String
    ) = withContext(Dispatchers.IO) {
        val existing = dao.getApartmentById(aptId) ?: return@withContext
        val normalizedPhone = AidatFormatters.normalizeTurkishPhone(phone)
        dao.updateApartment(
            existing.copy(
                no = no,
                name = name.trim(),
                phone = normalizedPhone
            )
        )
    }

    suspend fun toggleExempt(aptId: Long, exempt: Boolean) = withContext(Dispatchers.IO) {
        val existing = dao.getApartmentById(aptId) ?: return@withContext
        dao.updateApartment(existing.copy(exempt = exempt))
    }

    suspend fun deleteApartment(aptId: Long) = withContext(Dispatchers.IO) {
        dao.deleteApartmentById(aptId)
    }

    suspend fun toggleMonthPaid(aptId: Long, monthIndex: Int, monthlyFee: Double) = withContext(Dispatchers.IO) {
        val existing = dao.getApartmentById(aptId) ?: return@withContext
        val payments = deserializePayments(existing.paymentsJson).toMutableList()
        if (monthIndex !in 0..11) return@withContext
        val current = payments[monthIndex]
        payments[monthIndex] = if (current.amount > 0.0) {
            MonthlyPayment(monthIndex, 0.0, "")
        } else {
            MonthlyPayment(
                monthIndex = monthIndex,
                amount = max(0.0, monthlyFee),
                date = AidatFormatters.todayShortTR()
            )
        }
        dao.updateApartment(existing.copy(paymentsJson = serializePayments(payments)))
    }

    suspend fun updateMonthPayment(
        aptId: Long,
        monthIndex: Int,
        amount: Double,
        date: String
    ) = withContext(Dispatchers.IO) {
        val existing = dao.getApartmentById(aptId) ?: return@withContext
        val payments = deserializePayments(existing.paymentsJson).toMutableList()
        if (monthIndex !in 0..11) return@withContext
        payments[monthIndex] = MonthlyPayment(
            monthIndex = monthIndex,
            amount = max(0.0, amount),
            date = AidatFormatters.formatDateTR(date)
        )
        dao.updateApartment(existing.copy(paymentsJson = serializePayments(payments)))
    }

    suspend fun markFullYearPaid(aptId: Long, monthlyFee: Double) = withContext(Dispatchers.IO) {
        val existing = dao.getApartmentById(aptId) ?: return@withContext
        val payments = deserializePayments(existing.paymentsJson).toMutableList()
        val label = "${AidatFormatters.todayShortTR()} Toplu"
        for (i in 0 until 12) {
            val p = payments[i]
            if (p.amount < monthlyFee) {
                payments[i] = MonthlyPayment(
                    monthIndex = i,
                    amount = max(0.0, monthlyFee),
                    date = p.date.ifBlank { label }
                )
            }
        }
        dao.updateApartment(existing.copy(paymentsJson = serializePayments(payments)))
    }

    suspend fun addTransaction(
        year: Int,
        type: TransactionType,
        title: String,
        category: String,
        amount: Double,
        date: String
    ) = withContext(Dispatchers.IO) {
        ensureYearExists(year, customFee = null)
        dao.insertTransaction(
            TransactionEntity(
                year = year,
                isExtraIncome = type == TransactionType.EXTRA_INCOME,
                title = title.trim(),
                category = category.trim().ifBlank { "Diğer" },
                amount = max(0.0, amount),
                date = AidatFormatters.formatDateTR(date.ifBlank { AidatFormatters.todayISO() }),
                createdAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun addTransactionsBatch(year: Int, items: List<CashTransaction>) = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext
        ensureYearExists(year, customFee = null)
        val now = System.currentTimeMillis()
        val entities = items.mapIndexed { idx, item ->
            TransactionEntity(
                year = year,
                isExtraIncome = item.type == TransactionType.EXTRA_INCOME,
                title = item.title,
                category = item.category,
                amount = max(0.0, item.amount),
                date = item.date,
                createdAt = now + idx
            )
        }
        dao.insertTransactions(entities)
    }

    suspend fun deleteTransaction(id: Long) = withContext(Dispatchers.IO) {
        dao.deleteTransactionById(id)
    }

    suspend fun applyResidentBatch(fromYear: Int, rows: List<ResidentImportRow>): Int = withContext(Dispatchers.IO) {
        ensureYearExists(fromYear, customFee = null)
        val targetYears = dao.getAllYearConfigs()
            .map { it.year }
            .filter { it >= fromYear }
            .ifEmpty { listOf(fromYear) }

        var count = 0
        rows.forEach { row ->
            if (row.no <= 0 || (row.name.isBlank() && row.phone.isNullOrBlank())) return@forEach
            targetYears.forEach { y ->
                val list = dao.getApartmentsForYear(y)
                val existing = list.firstOrNull { it.no == row.no }
                if (existing == null) {
                    if (row.name.isNotBlank()) {
                        dao.insertApartment(
                            ApartmentEntity(
                                year = y,
                                no = row.no,
                                name = row.name.trim(),
                                exempt = false,
                                phone = row.phone ?: "",
                                paymentsJson = emptyPaymentsJson()
                            )
                        )
                    }
                } else {
                    dao.updateApartment(
                        existing.copy(
                            name = if (row.name.isNotBlank()) row.name.trim() else existing.name,
                            phone = if (row.phone != null) row.phone else existing.phone
                        )
                    )
                }
            }
            count++
        }
        count
    }

    suspend fun updateResidentPhoneAcrossYears(fromYear: Int, aptNo: Int, rawPhone: String) = withContext(Dispatchers.IO) {
        val normalized = AidatFormatters.normalizeTurkishPhone(rawPhone)
        val targetYears = dao.getAllYearConfigs().map { it.year }.filter { it >= fromYear }
        targetYears.forEach { y ->
            val apt = dao.getApartmentsForYear(y).firstOrNull { it.no == aptNo }
            if (apt != null) {
                dao.updateApartment(apt.copy(phone = normalized))
            }
        }
    }

    suspend fun getYearLedgerForReport(year: Int): YearLedger? = withContext(Dispatchers.IO) {
        val config = dao.getYearConfig(year) ?: return@withContext null
        val apartments = dao.getApartmentsForYear(year).map { it.toDomain() }
        val txs = dao.getTransactionsForYear(year).map { it.toDomain() }
        YearLedger(
            year = year,
            monthlyFee = config.monthlyFee,
            apartments = apartments,
            expenses = txs.filter { it.type == TransactionType.EXPENSE },
            extraIncomes = txs.filter { it.type == TransactionType.EXTRA_INCOME }
        )
    }

    suspend fun exportFullJson(): String = withContext(Dispatchers.IO) {
        val settings = dao.getSettings()?.toDomain() ?: BuildingSettings()
        val configs = dao.getAllYearConfigs().sortedBy { it.year }
        val allApts = dao.getAllApartments().groupBy { it.year }
        val allTxs = dao.getAllTransactions().groupBy { it.year }

        val root = JSONObject()
        root.put("apartmentName", settings.apartmentName)
        root.put("location", settings.location)
        root.put("selectedYear", settings.selectedYear)

        val yearsObj = JSONObject()
        configs.forEach { cfg ->
            val yObj = JSONObject()
            yObj.put("monthlyFee", cfg.monthlyFee)

            val aptsArr = JSONArray()
            (allApts[cfg.year] ?: emptyList()).sortedBy { it.no }.forEach { apt ->
                val aObj = JSONObject()
                aObj.put("id", apt.id)
                aObj.put("no", apt.no)
                aObj.put("name", apt.name)
                aObj.put("exempt", apt.exempt)
                aObj.put("phone", apt.phone)
                val pArr = JSONArray()
                deserializePayments(apt.paymentsJson).forEach { p ->
                    val pObj = JSONObject()
                    pObj.put("amount", p.amount)
                    pObj.put("date", p.date)
                    pArr.put(pObj)
                }
                aObj.put("payments", pArr)
                aptsArr.put(aObj)
            }
            yObj.put("apartments", aptsArr)

            val txsForYear = allTxs[cfg.year] ?: emptyList()
            val expArr = JSONArray()
            val incArr = JSONArray()
            txsForYear.forEach { tx ->
                val tObj = JSONObject()
                tObj.put("id", tx.id)
                tObj.put("title", tx.title)
                tObj.put("category", tx.category)
                tObj.put("amount", tx.amount)
                tObj.put("date", tx.date)
                if (tx.isExtraIncome) incArr.put(tObj) else expArr.put(tObj)
            }
            yObj.put("expenses", expArr)
            yObj.put("extraIncomes", incArr)

            yearsObj.put(cfg.year.toString(), yObj)
        }
        root.put("years", yearsObj)
        root.toString(2)
    }

    suspend fun importFullJson(rawJson: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val root = JSONObject(rawJson)
            if (root.has("years")) {
                val aptName = root.optString("apartmentName", "Apartman Aidat Takip")
                    .ifBlank { "Apartman Aidat Takip" }
                val location = root.optString("location", "Konum belirtilmedi")
                    .ifBlank { "Konum belirtilmedi" }
                val selectedYear = root.optInt("selectedYear", 2026)

                val yearsObj = root.getJSONObject("years")
                val configs = mutableListOf<YearConfigEntity>()
                val apartments = mutableListOf<ApartmentEntity>()
                val transactions = mutableListOf<TransactionEntity>()

                val keys = yearsObj.keys()
                var orderSeed = System.currentTimeMillis()
                while (keys.hasNext()) {
                    val yKey = keys.next()
                    val yInt = yKey.toIntOrNull() ?: continue
                    val yObj = yearsObj.optJSONObject(yKey) ?: continue
                    val fee = yObj.optDouble("monthlyFee", 0.0).let { if (it.isNaN()) 0.0 else it }
                    configs.add(YearConfigEntity(year = yInt, monthlyFee = fee))

                    val aptArr = yObj.optJSONArray("apartments")
                    if (aptArr != null) {
                        for (i in 0 until aptArr.length()) {
                            val a = aptArr.optJSONObject(i) ?: continue
                            val paymentsList = MutableList(12) { MonthlyPayment(it) }
                            val pArr = a.optJSONArray("payments")
                            if (pArr != null) {
                                for (m in 0 until minOf(12, pArr.length())) {
                                    val p = pArr.optJSONObject(m) ?: continue
                                    paymentsList[m] = MonthlyPayment(
                                        monthIndex = m,
                                        amount = p.optDouble("amount", 0.0).let { if (it.isNaN()) 0.0 else it },
                                        date = p.optString("date", "")
                                    )
                                }
                            }
                            apartments.add(
                                ApartmentEntity(
                                    year = yInt,
                                    no = a.optInt("no", i + 1),
                                    name = a.optString("name", "Daire ${i + 1}"),
                                    exempt = a.optBoolean("exempt", false),
                                    phone = AidatFormatters.normalizeTurkishPhone(a.optString("phone", "")),
                                    paymentsJson = serializePayments(paymentsList)
                                )
                            )
                        }
                    }

                    val expArr = yObj.optJSONArray("expenses")
                    if (expArr != null) {
                        for (i in 0 until expArr.length()) {
                            val ex = expArr.optJSONObject(i) ?: continue
                            transactions.add(
                                TransactionEntity(
                                    year = yInt,
                                    isExtraIncome = false,
                                    title = ex.optString("title", "Gider"),
                                    category = ex.optString("category", "Diğer"),
                                    amount = ex.optDouble("amount", 0.0).let { if (it.isNaN()) 0.0 else it },
                                    date = ex.optString("date", ""),
                                    createdAt = orderSeed--
                                )
                            )
                        }
                    }

                    val incArr = yObj.optJSONArray("extraIncomes")
                    if (incArr != null) {
                        for (i in 0 until incArr.length()) {
                            val inc = incArr.optJSONObject(i) ?: continue
                            transactions.add(
                                TransactionEntity(
                                    year = yInt,
                                    isExtraIncome = true,
                                    title = inc.optString("title", "Ek Gelir"),
                                    category = inc.optString("category", "Diğer"),
                                    amount = inc.optDouble("amount", 0.0).let { if (it.isNaN()) 0.0 else it },
                                    date = inc.optString("date", ""),
                                    createdAt = orderSeed--
                                )
                            )
                        }
                    }
                }

                if (configs.isEmpty()) {
                    return@withContext Result.failure(IllegalArgumentException("Yedek dosyasında geçerli yıl verisi yok"))
                }

                dao.replaceAllData(
                    settings = BuildingSettingsEntity(
                        id = 1,
                        apartmentName = aptName,
                        location = location,
                        selectedYear = selectedYear
                    ),
                    years = configs,
                    apartments = apartments,
                    transactions = transactions
                )
                Result.success("Yedek başarıyla geri yüklendi")
            } else if (root.has("apartments")) {
                // Legacy v1 single-year backup compatibility
                val fee = root.optDouble("monthlyFee", 400.0).let { if (it.isNaN()) 400.0 else it }
                val aptArr = root.getJSONArray("apartments")
                val importedApts = mutableListOf<ApartmentEntity>()
                for (i in 0 until aptArr.length()) {
                    val a = aptArr.optJSONObject(i) ?: continue
                    val paymentsList = MutableList(12) { MonthlyPayment(it) }
                    val pArr = a.optJSONArray("payments")
                    if (pArr != null) {
                        for (m in 0 until minOf(12, pArr.length())) {
                            val p = pArr.optJSONObject(m) ?: continue
                            paymentsList[m] = MonthlyPayment(
                                monthIndex = m,
                                amount = p.optDouble("amount", 0.0).let { if (it.isNaN()) 0.0 else it },
                                date = p.optString("date", "")
                            )
                        }
                    }
                    importedApts.add(
                        ApartmentEntity(
                            year = 2026,
                            no = a.optInt("no", i + 1),
                            name = a.optString("name", "Daire ${i + 1}"),
                            exempt = a.optBoolean("exempt", false),
                            phone = AidatFormatters.normalizeTurkishPhone(a.optString("phone", "")),
                            paymentsJson = serializePayments(paymentsList)
                        )
                    )
                }
                val current = dao.getSettings() ?: BuildingSettingsEntity()
                dao.replaceAllData(
                    settings = current.copy(selectedYear = 2026),
                    years = listOf(
                        YearConfigEntity(2026, fee),
                        YearConfigEntity(2027, fee)
                    ),
                    apartments = importedApts + importedApts.map {
                        it.copy(id = 0L, year = 2027, paymentsJson = emptyPaymentsJson())
                    },
                    transactions = emptyList()
                )
                Result.success("2026 yedeği başarıyla aktarıldı")
            } else {
                Result.failure(IllegalArgumentException("Geçersiz yedek dosyası"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun resetAllData() = withContext(Dispatchers.IO) {
        dao.replaceAllData(
            settings = BuildingSettingsEntity(),
            years = listOf(
                YearConfigEntity(2026, 0.0),
                YearConfigEntity(2027, 0.0)
            ),
            apartments = emptyList(),
            transactions = emptyList()
        )
    }
}
