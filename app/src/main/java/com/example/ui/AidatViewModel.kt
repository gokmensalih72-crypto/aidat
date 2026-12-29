package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ActiveYearSnapshot
import com.example.data.AidatFormatters
import com.example.data.AidatRepository
import com.example.data.ApartmentItem
import com.example.data.BankImportPreview
import com.example.data.BuildingSettings
import com.example.data.GlobalStats
import com.example.data.MONTHS_TR
import com.example.data.OverviewFilter
import com.example.data.TransactionType
import com.example.data.YearLedger
import com.example.util.CsvTools
import com.example.util.PdfReportGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppTab {
    OVERVIEW,
    APARTMENTS,
    EXPENSES,
    SETTINGS
}

data class AidatUiState(
    val isLoading: Boolean = true,
    val settings: BuildingSettings = BuildingSettings(),
    val availableYears: List<Int> = (2026..2040).toList(),
    val ledger: YearLedger = YearLedger(year = 2026),
    val stats: GlobalStats = AidatFormatters.computeGlobalStats(YearLedger(year = 2026)),
    val currentTab: AppTab = AppTab.OVERVIEW,
    val overviewFilter: OverviewFilter = OverviewFilter.ALL,
    val searchQuery: String = "",
    val selectedAptId: Long? = null,
    val messageTargetAptId: Long? = null,
    val pendingBankImport: BankImportPreview? = null
) {
    val selectedApartment: ApartmentItem?
        get() = ledger.apartments.firstOrNull { it.id == selectedAptId }

    val messageTargetApartment: ApartmentItem?
        get() = ledger.apartments.firstOrNull { it.id == messageTargetAptId }
}

private data class LocalUiOverlay(
    val currentTab: AppTab = AppTab.OVERVIEW,
    val overviewFilter: OverviewFilter = OverviewFilter.ALL,
    val searchQuery: String = "",
    val selectedAptId: Long? = null,
    val messageTargetAptId: Long? = null,
    val pendingBankImport: BankImportPreview? = null
)

class AidatViewModel(private val repository: AidatRepository) : ViewModel() {

    private val overlay = MutableStateFlow(LocalUiOverlay())
    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    val uiState: StateFlow<AidatUiState> = combine(
        repository.activeSnapshot,
        overlay
    ) { snapshot: ActiveYearSnapshot, ui: LocalUiOverlay ->
        val validSelectedId = if (snapshot.ledger.apartments.any { it.id == ui.selectedAptId }) {
            ui.selectedAptId
        } else null
        val validMsgId = if (snapshot.ledger.apartments.any { it.id == ui.messageTargetAptId }) {
            ui.messageTargetAptId
        } else null

        AidatUiState(
            isLoading = false,
            settings = snapshot.settings,
            availableYears = snapshot.availableYears,
            ledger = snapshot.ledger,
            stats = AidatFormatters.computeGlobalStats(snapshot.ledger),
            currentTab = ui.currentTab,
            overviewFilter = ui.overviewFilter,
            searchQuery = ui.searchQuery,
            selectedAptId = validSelectedId,
            messageTargetAptId = validMsgId,
            pendingBankImport = ui.pendingBankImport
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AidatUiState()
    )

    init {
        viewModelScope.launch {
            repository.ensureInitialized()
        }
    }

    fun emitMessage(message: String) {
        _toastEvents.tryEmit(message)
    }

    fun selectTab(tab: AppTab) {
        overlay.update { it.copy(currentTab = tab) }
    }

    fun selectFilter(filter: OverviewFilter) {
        overlay.update { it.copy(overviewFilter = filter) }
    }

    fun updateSearchQuery(query: String) {
        overlay.update { it.copy(searchQuery = query) }
    }

    fun openApartmentDetail(aptId: Long?) {
        overlay.update { it.copy(selectedAptId = aptId) }
    }

    fun openMessageModal(aptId: Long?) {
        overlay.update { it.copy(messageTargetAptId = aptId) }
    }

    fun switchYear(year: Int) {
        viewModelScope.launch {
            repository.switchYear(year)
            overlay.update { it.copy(selectedAptId = null, messageTargetAptId = null) }
            emitMessage("$year yılı seçildi")
        }
    }

    fun createNewYear(year: Int, monthlyFee: Double) {
        if (year !in 2000..2100) {
            emitMessage("Lütfen geçerli bir yıl girin (2000-2100)")
            return
        }
        viewModelScope.launch {
            repository.createAndSwitchYear(year, monthlyFee)
            overlay.update { it.copy(selectedAptId = null) }
            emitMessage("$year yılı oluşturuldu ve seçildi")
        }
    }

    fun updateBuildingInfo(name: String, location: String) {
        if (name.isBlank()) {
            emitMessage("Apartman adı boş olamaz")
            return
        }
        viewModelScope.launch {
            repository.updateBuildingInfo(name, location)
            emitMessage("Apartman bilgileri güncellendi")
        }
    }

    fun updateMonthlyFee(fee: Double) {
        if (fee < 0.0) {
            emitMessage("Geçerli bir aidat tutarı girin")
            return
        }
        val year = uiState.value.ledger.year
        viewModelScope.launch {
            repository.updateMonthlyFee(year, fee)
            emitMessage("$year aylık aidatı ${AidatFormatters.formatTL(fee)} olarak güncellendi")
        }
    }

    fun addApartment(no: Int, name: String, exempt: Boolean, phone: String) {
        if (no <= 0 || name.isBlank()) {
            emitMessage("Lütfen daire no ve ad soyad girin")
            return
        }
        val year = uiState.value.ledger.year
        viewModelScope.launch {
            repository.addApartment(year, no, name, exempt, phone)
            emitMessage("Daire $no - ${name.trim()} eklendi")
        }
    }

    fun updateApartmentInfo(aptId: Long, no: Int, name: String, phone: String) {
        if (no <= 0 || name.isBlank()) {
            emitMessage("Daire no ve ad soyad boş bırakılamaz")
            return
        }
        viewModelScope.launch {
            repository.updateApartmentInfo(aptId, no, name, phone)
            emitMessage("Daire bilgileri güncellendi")
        }
    }

    fun toggleExempt(aptId: Long, exempt: Boolean) {
        viewModelScope.launch {
            repository.toggleExempt(aptId, exempt)
            emitMessage(if (exempt) "Yönetici muafiyeti aktif" else "Muafiyet kaldırıldı")
        }
    }

    fun deleteApartment(aptId: Long, label: String) {
        viewModelScope.launch {
            repository.deleteApartment(aptId)
            overlay.update {
                it.copy(
                    selectedAptId = if (it.selectedAptId == aptId) null else it.selectedAptId,
                    messageTargetAptId = if (it.messageTargetAptId == aptId) null else it.messageTargetAptId
                )
            }
            emitMessage("$label listeden çıkarıldı")
        }
    }

    fun toggleMonthPaid(aptId: Long, monthIndex: Int) {
        val fee = uiState.value.ledger.monthlyFee
        viewModelScope.launch {
            repository.toggleMonthPaid(aptId, monthIndex, fee)
        }
    }

    fun updateMonthPayment(aptId: Long, monthIndex: Int, amount: Double, date: String) {
        viewModelScope.launch {
            repository.updateMonthPayment(aptId, monthIndex, amount, date)
        }
    }

    fun saveQuickPayment(aptId: Long, monthIndex: Int, amount: Double, isoDate: String) {
        val apt = uiState.value.ledger.apartments.firstOrNull { it.id == aptId } ?: return
        viewModelScope.launch {
            repository.updateMonthPayment(aptId, monthIndex, amount, isoDate)
            emitMessage("Daire ${apt.no} - ${MONTHS_TR[monthIndex]} ödemesi kaydedildi")
        }
    }

    fun markFullYearPaid(aptId: Long, aptNo: Int) {
        val fee = uiState.value.ledger.monthlyFee
        viewModelScope.launch {
            repository.markFullYearPaid(aptId, fee)
            emitMessage("Daire $aptNo için tüm yıl ödendi işaretlendi")
        }
    }

    fun addTransaction(type: TransactionType, title: String, category: String, amount: Double, isoDate: String) {
        if (title.isBlank() || amount <= 0.0) {
            emitMessage("Lütfen açıklama ve geçerli tutar girin")
            return
        }
        val year = uiState.value.ledger.year
        viewModelScope.launch {
            repository.addTransaction(year, type, title, category, amount, isoDate)
            emitMessage(if (type == TransactionType.EXPENSE) "Gider kaydedildi" else "Ek gelir kaydedildi")
        }
    }

    fun deleteTransaction(id: Long, type: TransactionType) {
        viewModelScope.launch {
            repository.deleteTransaction(id)
            emitMessage(if (type == TransactionType.EXPENSE) "Gider silindi" else "Ek gelir silindi")
        }
    }

    fun updateResidentPhone(aptNo: Int, rawPhone: String) {
        val year = uiState.value.ledger.year
        viewModelScope.launch {
            repository.updateResidentPhoneAcrossYears(year, aptNo, rawPhone)
            emitMessage("Telefon numarası kaydedildi")
        }
    }

    // --- CSV, PDF & JSON I/O ---

    fun importResidentsFromUri(context: Context, uri: Uri) {
        val year = uiState.value.ledger.year
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: return@withContext Result.failure<Int>(IllegalStateException("Dosya okunamadı"))
                    val parsed = CsvTools.parseResidentCsv(bytes).getOrElse { return@withContext Result.failure(it) }
                    val updatedCount = repository.applyResidentBatch(year, parsed)
                    Result.success(updatedCount)
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
            result.fold(
                onSuccess = { count -> emitMessage("$count daire sakin bilgisi güncellendi") },
                onFailure = { err -> emitMessage(err.message ?: "CSV dosyası okunamadı") }
            )
        }
    }

    fun importBankCsvFromUri(context: Context, uri: Uri) {
        val year = uiState.value.ledger.year
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: return@withContext Result.failure<BankImportPreview>(IllegalStateException("Dosya okunamadı"))
                    CsvTools.parseBankStatementCsv(bytes, year)
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
            result.fold(
                onSuccess = { preview ->
                    if (preview.expenses.isEmpty() && preview.extraIncomes.isEmpty()) {
                        emitMessage("İçe aktarılacak gider veya gelir satırı bulunamadı")
                    } else if (preview.extraIncomes.isNotEmpty()) {
                        overlay.update { it.copy(pendingBankImport = preview) }
                    } else {
                        commitBankImport(preview, includeExtraIncome = false)
                    }
                },
                onFailure = { err -> emitMessage(err.message ?: "Dosya okunamadı") }
            )
        }
    }

    fun confirmBankImport(includeExtraIncome: Boolean) {
        val preview = overlay.value.pendingBankImport ?: return
        overlay.update { it.copy(pendingBankImport = null) }
        commitBankImport(preview, includeExtraIncome)
    }

    fun dismissBankImport() {
        overlay.update { it.copy(pendingBankImport = null) }
    }

    private fun commitBankImport(preview: BankImportPreview, includeExtraIncome: Boolean) {
        val year = uiState.value.ledger.year
        viewModelScope.launch {
            val itemsToSave = if (includeExtraIncome) {
                preview.expenses + preview.extraIncomes
            } else {
                preview.expenses
            }
            repository.addTransactionsBatch(year, itemsToSave)
            val incomeAdded = if (includeExtraIncome) preview.extraIncomes.size else 0
            val skippedNote = if (preview.skippedDuesCount > 0) ", ${preview.skippedDuesCount} aidat satırı atlandı" else ""
            emitMessage("${preview.expenses.size} gider, $incomeAdded gelir eklendi$skippedNote")
        }
    }

    fun exportTextToUri(context: Context, uri: Uri, contentProvider: suspend () -> String, successMsg: String) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    val content = contentProvider()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(content.toByteArray(Charsets.UTF_8))
                    } != null
                } catch (_: Exception) {
                    false
                }
            }
            emitMessage(if (ok) successMsg else "Dosya kaydedilemedi")
        }
    }

    fun exportJsonToUri(context: Context, uri: Uri) {
        exportTextToUri(
            context = context,
            uri = uri,
            contentProvider = { repository.exportFullJson() },
            successMsg = "JSON yedeği kaydedildi"
        )
    }

    fun importJsonFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    val text = context.contentResolver.openInputStream(uri)?.use {
                        it.bufferedReader(Charsets.UTF_8).readText()
                    } ?: return@withContext Result.failure<String>(IllegalStateException("Dosya okunamadı"))
                    repository.importFullJson(text)
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
            result.fold(
                onSuccess = { msg -> emitMessage(msg) },
                onFailure = { err -> emitMessage(err.message ?: "Yedek dosyası okunamadı") }
            )
        }
    }

    fun exportPdfToUri(context: Context, uri: Uri, reportYear: Int, isMonthly: Boolean, monthIndex: Int) {
        viewModelScope.launch {
            val settings = uiState.value.settings
            val res = withContext(Dispatchers.IO) {
                val ledger = repository.getYearLedgerForReport(reportYear)
                    ?: return@withContext Result.failure<String>(IllegalStateException("$reportYear yılında kayıt bulunamadı"))
                try {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        PdfReportGenerator.generateReportPdf(
                            outputStream = out,
                            settings = settings,
                            ledger = ledger,
                            isMonthly = isMonthly,
                            monthIndex = monthIndex
                        )
                    } ?: return@withContext Result.failure(IllegalStateException("PDF dosyası açılamadı"))
                    val label = if (isMonthly) "${MONTHS_TR[monthIndex]} $reportYear PDF raporu kaydedildi"
                    else "$reportYear yıllık PDF raporu kaydedildi"
                    Result.success(label)
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
            res.fold(
                onSuccess = { emitMessage(it) },
                onFailure = { emitMessage(it.message ?: "PDF oluşturulamadı") }
            )
        }
    }

    fun resetAllData() {
        viewModelScope.launch {
            repository.resetAllData()
            overlay.update {
                LocalUiOverlay(currentTab = AppTab.OVERVIEW)
            }
            emitMessage("Tüm veriler sıfırlandı")
        }
    }

    class Factory(private val repository: AidatRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AidatViewModel(repository) as T
        }
    }
}
