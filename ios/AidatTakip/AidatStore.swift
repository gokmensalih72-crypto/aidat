import Foundation
import Observation

@Observable
final class AidatStore {
    var store: BuildingStore = BuildingStore()
    var toastMessage: String? = nil
    var pendingBankImport: BankImportPreview? = nil

    private let fileURL: URL

    init() {
        let supportDir = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first
            ?? FileManager.default.temporaryDirectory
        let appFolder = supportDir.appendingPathComponent("AidatTakip", isDirectory: true)
        try? FileManager.default.createDirectory(at: appFolder, withIntermediateDirectories: true)
        self.fileURL = appFolder.appendingPathComponent("aidat_store_v2.json")
        load()
    }

    var currentYear: Int {
        store.selectedYear
    }

    var availableYears: [Int] {
        var set = Set(2026...2040)
        for key in store.years.keys {
            if let y = Int(key) { set.insert(y) }
        }
        set.insert(store.selectedYear)
        return set.sorted()
    }

    var activeYearData: YearData {
        store.years[String(currentYear)] ?? YearData()
    }

    var globalStats: GlobalStats {
        AidatFormatters.computeGlobalStats(activeYearData)
    }

    func showToast(_ message: String) {
        toastMessage = message
    }

    private func load() {
        guard let data = try? Data(contentsOf: fileURL),
              let decoded = try? JSONDecoder().decode(BuildingStore.self, from: data) else {
            ensureYearExists(store.selectedYear, customFee: nil)
            save()
            return
        }
        store = decoded
        ensureYearExists(store.selectedYear, customFee: nil)
    }

    func save() {
        let encoder = JSONEncoder()
        encoder.outputFormatting = [.prettyPrinted, .sortedKeys]
        if let data = try? encoder.encode(store) {
            try? data.write(to: fileURL, options: [.atomic])
        }
    }

    private func ensureYearExists(_ year: Int, customFee: Double?) {
        let key = String(year)
        if store.years[key] != nil { return }
        let sortedYears = store.years.keys.compactMap(Int.init).sorted()
        let prevYear = sortedYears.last(where: { $0 < year }) ?? sortedYears.first
        let prevData = prevYear.flatMap { store.years[String($0)] }

        let clonedApts = (prevData?.apartments ?? []).map { apt in
            ApartmentItem(
                id: apt.id,
                no: apt.no,
                name: apt.name,
                exempt: apt.exempt,
                phone: apt.phone,
                payments: Array(repeating: MonthlyPayment(), count: 12)
            )
        }
        store.years[key] = YearData(
            monthlyFee: customFee ?? prevData?.monthlyFee ?? 0,
            apartments: clonedApts,
            expenses: [],
            extraIncomes: []
        )
    }

    func switchYear(_ year: Int) {
        ensureYearExists(year, customFee: nil)
        store.selectedYear = year
        save()
        showToast("\(year) yılı seçildi")
    }

    func createYear(_ year: Int, monthlyFee: Double) {
        guard (2000...2100).contains(year) else {
            showToast("Geçerli bir yıl girin (2000-2100)")
            return
        }
        ensureYearExists(year, customFee: max(0, monthlyFee))
        store.selectedYear = year
        save()
        showToast("\(year) yılı oluşturuldu")
    }

    func updateBuildingInfo(name: String, location: String) {
        let trimmedName = name.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmedName.isEmpty else {
            showToast("Apartman adı boş olamaz")
            return
        }
        store.apartmentName = trimmedName
        let trimmedLoc = location.trimmingCharacters(in: .whitespacesAndNewlines)
        if !trimmedLoc.isEmpty { store.location = trimmedLoc }
        save()
        showToast("Apartman bilgileri güncellendi")
    }

    func updateMonthlyFee(_ fee: Double) {
        guard fee >= 0 else {
            showToast("Geçerli bir tutar girin")
            return
        }
        var data = activeYearData
        data.monthlyFee = fee
        store.years[String(currentYear)] = data
        save()
        showToast("\(currentYear) aylık aidatı \(AidatFormatters.formatTL(fee)) olarak güncellendi")
    }

    func addApartment(no: Int, name: String, exempt: Bool, phone: String) {
        let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
        guard no > 0, !trimmed.isEmpty else {
            showToast("Daire no ve ad soyad girin")
            return
        }
        var data = activeYearData
        let newApt = ApartmentItem(
            id: Int64(Date().timeIntervalSince1970 * 1000) + Int64.random(in: 1...999),
            no: no,
            name: trimmed,
            exempt: exempt,
            phone: AidatFormatters.normalizeTurkishPhone(phone)
        )
        data.apartments.append(newApt)
        data.apartments.sort { $0.no < $1.no }
        store.years[String(currentYear)] = data
        save()
        showToast("Daire \(no) - \(trimmed) eklendi")
    }

    func updateApartmentInfo(id: Int64, no: Int, name: String, phone: String) {
        let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
        guard no > 0, !trimmed.isEmpty else {
            showToast("Daire no ve ad soyad boş olamaz")
            return
        }
        var data = activeYearData
        guard let idx = data.apartments.firstIndex(where: { $0.id == id }) else { return }
        data.apartments[idx].no = no
        data.apartments[idx].name = trimmed
        data.apartments[idx].phone = AidatFormatters.normalizeTurkishPhone(phone)
        data.apartments.sort { $0.no < $1.no }
        store.years[String(currentYear)] = data
        save()
        showToast("Daire bilgileri güncellendi")
    }

    func toggleExempt(id: Int64, exempt: Bool) {
        var data = activeYearData
        guard let idx = data.apartments.firstIndex(where: { $0.id == id }) else { return }
        data.apartments[idx].exempt = exempt
        store.years[String(currentYear)] = data
        save()
        showToast(exempt ? "Yönetici muafiyeti aktif" : "Muafiyet kaldırıldı")
    }

    func deleteApartment(id: Int64) {
        var data = activeYearData
        guard let removed = data.apartments.first(where: { $0.id == id }) else { return }
        data.apartments.removeAll { $0.id == id }
        store.years[String(currentYear)] = data
        save()
        showToast("Daire \(removed.no) (\(removed.name)) çıkarıldı")
    }

    func toggleMonthPaid(aptId: Int64, monthIndex: Int) {
        var data = activeYearData
        guard (0..<12).contains(monthIndex),
              let idx = data.apartments.firstIndex(where: { $0.id == aptId }) else { return }
        if data.apartments[idx].payments[monthIndex].amount > 0 {
            data.apartments[idx].payments[monthIndex] = MonthlyPayment()
        } else {
            data.apartments[idx].payments[monthIndex] = MonthlyPayment(
                amount: data.monthlyFee,
                date: AidatFormatters.formatDateShortTR()
            )
        }
        store.years[String(currentYear)] = data
        save()
    }

    func updateMonthPayment(aptId: Int64, monthIndex: Int, amount: Double, date: String) {
        var data = activeYearData
        guard (0..<12).contains(monthIndex),
              let idx = data.apartments.firstIndex(where: { $0.id == aptId }) else { return }
        data.apartments[idx].payments[monthIndex] = MonthlyPayment(
            amount: max(0, amount),
            date: AidatFormatters.formatISODateToTR(date)
        )
        store.years[String(currentYear)] = data
        save()
    }

    func markFullYearPaid(aptId: Int64) {
        var data = activeYearData
        guard let idx = data.apartments.firstIndex(where: { $0.id == aptId }) else { return }
        let label = "\(AidatFormatters.formatDateShortTR()) Toplu"
        for m in 0..<12 {
            if data.apartments[idx].payments[m].amount < data.monthlyFee {
                data.apartments[idx].payments[m].amount = data.monthlyFee
                if data.apartments[idx].payments[m].date.isEmpty {
                    data.apartments[idx].payments[m].date = label
                }
            }
        }
        let no = data.apartments[idx].no
        store.years[String(currentYear)] = data
        save()
        showToast("Daire \(no) için tüm yıl ödendi işaretlendi")
    }

    func addTransaction(isExtraIncome: Bool, title: String, category: String, amount: Double, date: Date) {
        let trimmed = title.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty, amount > 0 else {
            showToast("Açıklama ve geçerli tutar girin")
            return
        }
        var data = activeYearData
        let tx = CashTransaction(
            id: Int64(Date().timeIntervalSince1970 * 1000) + Int64.random(in: 1...999),
            title: trimmed,
            category: category,
            amount: amount,
            date: AidatFormatters.formatDateShortTR(date)
        )
        if isExtraIncome {
            data.extraIncomes.insert(tx, at: 0)
        } else {
            data.expenses.insert(tx, at: 0)
        }
        store.years[String(currentYear)] = data
        save()
        showToast(isExtraIncome ? "Ek gelir kaydedildi" : "Gider kaydedildi")
    }

    func deleteTransaction(id: Int64, isExtraIncome: Bool) {
        var data = activeYearData
        if isExtraIncome {
            data.extraIncomes.removeAll { $0.id == id }
        } else {
            data.expenses.removeAll { $0.id == id }
        }
        store.years[String(currentYear)] = data
        save()
        showToast(isExtraIncome ? "Ek gelir silindi" : "Gider silindi")
    }

    func updateResidentPhone(aptNo: Int, rawPhone: String) {
        let normalized = AidatFormatters.normalizeTurkishPhone(rawPhone)
        applyResidentRow(ResidentImportRow(no: aptNo, name: "", phone: normalized))
        save()
        showToast("Telefon kaydedildi")
    }

    private func applyResidentRow(_ row: ResidentImportRow) {
        let targetKeys = store.years.keys.filter { (Int($0) ?? 0) >= currentYear }
        for key in targetKeys {
            var data = store.years[key] ?? YearData()
            if let idx = data.apartments.firstIndex(where: { $0.no == row.no }) {
                if !row.name.isEmpty { data.apartments[idx].name = row.name }
                if let phone = row.phone { data.apartments[idx].phone = phone }
            } else if !row.name.isEmpty {
                let nextId = (data.apartments.map(\.id).max() ?? 0) + 1
                data.apartments.append(
                    ApartmentItem(
                        id: nextId,
                        no: row.no,
                        name: row.name,
                        exempt: false,
                        phone: row.phone ?? ""
                    )
                )
                data.apartments.sort { $0.no < $1.no }
            }
            store.years[key] = data
        }
    }

    func importResidentsCsv(_ data: Data) {
        switch CsvTools.parseResidentCsv(data) {
        case .success(let rows):
            rows.forEach { applyResidentRow($0) }
            save()
            showToast("\(rows.count) daire güncellendi")
        case .failure(let err):
            showToast(err.localizedDescription)
        }
    }

    func importBankCsv(_ data: Data) {
        switch CsvTools.parseBankStatementCsv(data) {
        case .success(let preview):
            if preview.expenses.isEmpty && preview.extraIncomes.isEmpty {
                showToast("İçe aktarılacak satır bulunamadı")
            } else if !preview.extraIncomes.isEmpty {
                pendingBankImport = preview
            } else {
                commitBankImport(preview, includeExtraIncome: false)
            }
        case .failure(let err):
            showToast(err.localizedDescription)
        }
    }

    func commitBankImport(_ preview: BankImportPreview, includeExtraIncome: Bool) {
        pendingBankImport = nil
        var data = activeYearData
        data.expenses.insert(contentsOf: preview.expenses, at: 0)
        if includeExtraIncome {
            data.extraIncomes.insert(contentsOf: preview.extraIncomes, at: 0)
        }
        store.years[String(currentYear)] = data
        save()
        let extraCount = includeExtraIncome ? preview.extraIncomes.count : 0
        let skipNote = preview.skippedDuesCount > 0 ? ", \(preview.skippedDuesCount) aidat satırı atlandı" : ""
        showToast("\(preview.expenses.count) gider, \(extraCount) gelir eklendi\(skipNote)")
    }

    func exportJsonData() -> Data {
        let encoder = JSONEncoder()
        encoder.outputFormatting = [.prettyPrinted, .sortedKeys]
        return (try? encoder.encode(store)) ?? Data()
    }

    func importJsonData(_ data: Data) {
        let decoder = JSONDecoder()
        if let v2 = try? decoder.decode(BuildingStore.self, from: data), !v2.years.isEmpty {
            store = v2
            ensureYearExists(store.selectedYear, customFee: nil)
            save()
            showToast("Yedek başarıyla geri yüklendi")
        } else if let v1 = try? decoder.decode(LegacyV1Backup.self, from: data) {
            var next = BuildingStore()
            let fee = v1.monthlyFee ?? 400
            next.years["2026"] = YearData(monthlyFee: fee, apartments: v1.apartments)
            next.years["2027"] = YearData(
                monthlyFee: fee,
                apartments: v1.apartments.map {
                    ApartmentItem(id: $0.id, no: $0.no, name: $0.name, exempt: $0.exempt, phone: $0.phone)
                }
            )
            store = next
            save()
            showToast("2026 yedeği başarıyla aktarıldı")
        } else {
            showToast("Geçersiz JSON yedek dosyası")
        }
    }

    func resetAllData() {
        store = BuildingStore()
        save()
        showToast("Tüm veriler sıfırlandı")
    }
}
