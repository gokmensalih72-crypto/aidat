import Foundation

let MONTHS_TR = [
    "Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran",
    "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık"
]

let EXPENSE_CATEGORIES = [
    "Elektrik", "Su", "Doğalgaz", "Temizlik", "Asansör", "Bakım / Onarım", "Diğer"
]

let EXTRA_INCOME_CATEGORIES = [
    "Ek Toplanan / Demirbaş", "Onarım Katkısı", "Kira / Ortak Alan", "Faiz / Nemalandırma", "Diğer"
]

enum AppTab: String, CaseIterable, Identifiable {
    case overview = "Özet"
    case apartments = "Daireler"
    case expenses = "Gider-Gelir"
    case settings = "Ayar & Yedek"

    var id: String { rawValue }

    var systemImage: String {
        switch self {
        case .overview: return "chart.pie.fill"
        case .apartments: return "door.left.hand.closed"
        case .expenses: return "doc.text.fill"
        case .settings: return "gearshape.fill"
        }
    }
}

enum OverviewFilter: String, CaseIterable, Identifiable {
    case all, pending, full, paid
    var id: String { rawValue }
}

struct MonthlyPayment: Codable, Hashable {
    var amount: Double = 0
    var date: String = ""
}

struct ApartmentItem: Codable, Hashable, Identifiable {
    var id: Int64
    var no: Int
    var name: String
    var exempt: Bool = false
    var phone: String = ""
    var payments: [MonthlyPayment] = Array(repeating: MonthlyPayment(), count: 12)

    enum CodingKeys: String, CodingKey {
        case id, no, name, exempt, phone, payments
    }

    init(
        id: Int64,
        no: Int,
        name: String,
        exempt: Bool = false,
        phone: String = "",
        payments: [MonthlyPayment] = Array(repeating: MonthlyPayment(), count: 12)
    ) {
        self.id = id
        self.no = no
        self.name = name
        self.exempt = exempt
        self.phone = phone
        self.payments = Self.normalizedPayments(payments)
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decodeIfPresent(Int64.self, forKey: .id) ?? Int64(Date().timeIntervalSince1970 * 1000)
        no = try c.decodeIfPresent(Int.self, forKey: .no) ?? 1
        name = try c.decodeIfPresent(String.self, forKey: .name) ?? "Daire \(no)"
        exempt = try c.decodeIfPresent(Bool.self, forKey: .exempt) ?? false
        phone = try c.decodeIfPresent(String.self, forKey: .phone) ?? ""
        let rawPayments = try c.decodeIfPresent([MonthlyPayment].self, forKey: .payments) ?? []
        payments = Self.normalizedPayments(rawPayments)
    }

    static func normalizedPayments(_ list: [MonthlyPayment]) -> [MonthlyPayment] {
        var result = Array(list.prefix(12))
        while result.count < 12 {
            result.append(MonthlyPayment())
        }
        return result
    }
}

struct CashTransaction: Codable, Hashable, Identifiable {
    var id: Int64
    var title: String
    var category: String
    var amount: Double
    var date: String

    enum CodingKeys: String, CodingKey {
        case id, title, category, amount, date
    }

    init(id: Int64, title: String, category: String, amount: Double, date: String) {
        self.id = id
        self.title = title
        self.category = category
        self.amount = amount
        self.date = date
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decodeIfPresent(Int64.self, forKey: .id) ?? Int64(Date().timeIntervalSince1970 * 1000)
        title = try c.decodeIfPresent(String.self, forKey: .title) ?? "Kayıt"
        category = try c.decodeIfPresent(String.self, forKey: .category) ?? "Diğer"
        amount = try c.decodeIfPresent(Double.self, forKey: .amount) ?? 0
        date = try c.decodeIfPresent(String.self, forKey: .date) ?? ""
    }
}

struct YearData: Codable, Hashable {
    var monthlyFee: Double = 0
    var apartments: [ApartmentItem] = []
    var expenses: [CashTransaction] = []
    var extraIncomes: [CashTransaction] = []

    enum CodingKeys: String, CodingKey {
        case monthlyFee, apartments, expenses, extraIncomes
    }

    init(
        monthlyFee: Double = 0,
        apartments: [ApartmentItem] = [],
        expenses: [CashTransaction] = [],
        extraIncomes: [CashTransaction] = []
    ) {
        self.monthlyFee = monthlyFee
        self.apartments = apartments
        self.expenses = expenses
        self.extraIncomes = extraIncomes
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        monthlyFee = try c.decodeIfPresent(Double.self, forKey: .monthlyFee) ?? 0
        apartments = try c.decodeIfPresent([ApartmentItem].self, forKey: .apartments) ?? []
        expenses = try c.decodeIfPresent([CashTransaction].self, forKey: .expenses) ?? []
        extraIncomes = try c.decodeIfPresent([CashTransaction].self, forKey: .extraIncomes) ?? []
    }
}

struct BuildingStore: Codable, Hashable {
    var apartmentName: String = "Apartman Aidat Takip"
    var location: String = "Konum belirtilmedi"
    var selectedYear: Int = 2026
    var years: [String: YearData] = [
        "2026": YearData(),
        "2027": YearData()
    ]
}

struct LegacyV1Backup: Codable {
    var monthlyFee: Double?
    var apartments: [ApartmentItem]
}

struct AptStats {
    let paid: Double
    let annualTarget: Double
    let remaining: Double
    let paidMonthsCount: Int
    let partialMonthsCount: Int
    let progressRatio: Double
}

struct GlobalStats {
    let totalPaid: Double
    let totalTarget: Double
    let totalRemaining: Double
    let totalExpenses: Double
    let totalExtraIncome: Double
    let netBalance: Double
    let percent: Double
    let fullyPaidCount: Int
    let pendingCount: Int
    let activeCount: Int
    let paidAnyCount: Int
}

struct ResidentImportRow {
    let no: Int
    let name: String
    let phone: String?
}

struct BankImportPreview: Identifiable {
    let id = UUID()
    let expenses: [CashTransaction]
    let extraIncomes: [CashTransaction]
    let skippedDuesCount: Int
}

enum AidatFormatters {
    static let trLocale = Locale(identifier: "tr_TR")

    static func formatTL(_ value: Double) -> String {
        let safe = value.isFinite ? value : 0
        let hasDecimals = abs(safe.truncatingRemainder(dividingBy: 1)) > 0.001
        let nf = NumberFormatter()
        nf.locale = trLocale
        nf.numberStyle = .decimal
        nf.minimumFractionDigits = hasDecimals ? 2 : 0
        nf.maximumFractionDigits = 2
        let formatted = nf.string(from: NSNumber(value: safe)) ?? "0"
        return "\(formatted) ₺"
    }

    static func formatDateShortTR(_ date: Date = Date()) -> String {
        let df = DateFormatter()
        df.locale = trLocale
        df.dateFormat = "d MMM"
        return df.string(from: date)
    }

    static func formatISODateToTR(_ raw: String) -> String {
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return "" }
        let df = DateFormatter()
        df.locale = Locale(identifier: "en_US_POSIX")
        df.dateFormat = "yyyy-MM-dd"
        if let parsed = df.date(from: trimmed) {
            return formatDateShortTR(parsed)
        }
        return trimmed
    }

    static func normalizeTurkishPhone(_ raw: String) -> String {
        var digits = raw.filter { $0.isNumber }
        if digits.hasPrefix("00") { digits.removeFirst(2) }
        if digits.hasPrefix("0") { digits.removeFirst() }
        if digits.count == 10 { digits = "90" + digits }
        return digits
    }

    static func formatPhoneDisplay(_ normalized: String) -> String {
        guard !normalized.isEmpty else { return "" }
        if normalized.hasPrefix("90") && normalized.count == 12 {
            let chars = Array(normalized)
            return "0\(String(chars[2...4])) \(String(chars[5...7])) \(String(chars[8...9])) \(String(chars[10...11]))"
        }
        return "+\(normalized)"
    }

    static func parseTRNumber(_ raw: String) -> Double? {
        var cleaned = raw.trimmingCharacters(in: .whitespacesAndNewlines)
            .filter { "0123456789,.-".contains($0) }
        guard !cleaned.isEmpty else { return nil }
        if cleaned.contains(".") && cleaned.contains(",") {
            cleaned = cleaned.replacingOccurrences(of: ".", with: "")
                .replacingOccurrences(of: ",", with: ".")
        } else if cleaned.contains(",") {
            cleaned = cleaned.replacingOccurrences(of: ",", with: ".")
        }
        return Double(cleaned)
    }

    static func detectExpenseCategory(_ text: String) -> String {
        let t = text.lowercased(with: trLocale)
        if t.contains("elektrik") || t.contains("sepas") || t.contains("enerji") || t.contains("ck ") || t.contains("edaş") {
            return "Elektrik"
        }
        if t.contains("su ") || t.contains("aski") || t.contains("iski") || t.contains("su fatura") {
            return "Su"
        }
        if t.contains("doğalgaz") || t.contains("dogalgaz") || t.contains("aksagaz") || t.contains("gaz") {
            return "Doğalgaz"
        }
        if t.contains("temizlik") || t.contains("kapıcı") || t.contains("kapici") || t.contains("görevli") {
            return "Temizlik"
        }
        if t.contains("asansör") || t.contains("asansor") {
            return "Asansör"
        }
        if t.contains("bakım") || t.contains("bakim") || t.contains("onarım") || t.contains("onarim") || t.contains("tamir") {
            return "Bakım / Onarım"
        }
        return "Diğer"
    }

    static func expenseMatchesMonth(_ dateStr: String, monthIndex: Int) -> Bool {
        guard !dateStr.isEmpty, (0..<12).contains(monthIndex) else { return false }
        let d = dateStr.lowercased(with: trLocale)
        let shortTR = ["oca", "şub", "mar", "nis", "may", "haz", "tem", "ağu", "eyl", "eki", "kas", "ara"]
        let shortAscii = ["oca", "sub", "mar", "nis", "may", "haz", "tem", "agu", "eyl", "eki", "kas", "ara"]
        if d.contains(shortTR[monthIndex]) || d.contains(shortAscii[monthIndex]) {
            return true
        }
        let parts = d.split(separator: "-")
        if parts.count >= 2, parts[0].count == 4, let month = Int(parts[1]) {
            return month - 1 == monthIndex
        }
        return false
    }

    static func sanitizeFileName(_ name: String) -> String {
        let forbidden = CharacterSet(charactersIn: "\\/:*?\"<>| \t\n")
        let parts = name.trimmingCharacters(in: .whitespacesAndNewlines)
            .components(separatedBy: forbidden)
            .filter { !$0.isEmpty }
        return parts.isEmpty ? "Apartman_Aidat" : parts.joined(separator: "_")
    }

    static func computeAptStats(_ apt: ApartmentItem, monthlyFee: Double) -> AptStats {
        let paid = apt.payments.reduce(0.0) { $0 + max(0.0, $1.amount) }
        let annualTarget = apt.exempt ? 0.0 : max(0.0, monthlyFee) * 12.0
        let remaining = max(0.0, annualTarget - paid)
        let paidMonths = monthlyFee > 0
            ? apt.payments.filter { $0.amount >= monthlyFee }.count
            : apt.payments.filter { $0.amount > 0 }.count
        let partialMonths = monthlyFee > 0
            ? apt.payments.filter { $0.amount > 0 && $0.amount < monthlyFee }.count
            : 0
        let ratio = annualTarget > 0 ? min(1.0, max(0.0, paid / annualTarget)) : 1.0
        return AptStats(
            paid: paid,
            annualTarget: annualTarget,
            remaining: remaining,
            paidMonthsCount: paidMonths,
            partialMonthsCount: partialMonths,
            progressRatio: ratio
        )
    }

    static func computeGlobalStats(_ yearData: YearData) -> GlobalStats {
        var totalPaid = 0.0
        var totalTarget = 0.0
        var fullyPaid = 0
        var pending = 0
        var active = 0
        var paidAny = 0

        for apt in yearData.apartments {
            let s = computeAptStats(apt, monthlyFee: yearData.monthlyFee)
            totalPaid += s.paid
            totalTarget += s.annualTarget
            if !apt.exempt {
                active += 1
                if s.paid > 0 { paidAny += 1 }
                if s.remaining == 0 && yearData.monthlyFee > 0 {
                    fullyPaid += 1
                } else {
                    pending += 1
                }
            }
        }

        let totalExpenses = yearData.expenses.reduce(0.0) { $0 + max(0.0, $1.amount) }
        let totalExtra = yearData.extraIncomes.reduce(0.0) { $0 + max(0.0, $1.amount) }
        let netBalance = (totalPaid + totalExtra) - totalExpenses
        let totalRemaining = max(0.0, totalTarget - totalPaid)
        let percent = totalTarget > 0 ? min(100.0, (totalPaid / totalTarget * 1000.0).rounded() / 10.0) : 0.0

        return GlobalStats(
            totalPaid: totalPaid,
            totalTarget: totalTarget,
            totalRemaining: totalRemaining,
            totalExpenses: totalExpenses,
            totalExtraIncome: totalExtra,
            netBalance: netBalance,
            percent: percent,
            fullyPaidCount: fullyPaid,
            pendingCount: pending,
            activeCount: active,
            paidAnyCount: paidAny
        )
    }

    static func buildResidentMessage(
        apt: ApartmentItem,
        store: BuildingStore,
        year: Int,
        monthlyFee: Double
    ) -> String {
        let s = computeAptStats(apt, monthlyFee: monthlyFee)
        let unpaidMonths = apt.payments.enumerated().compactMap { idx, p -> String? in
            if monthlyFee > 0 && p.amount < monthlyFee { return MONTHS_TR[idx] }
            if monthlyFee == 0 && p.amount <= 0 { return MONTHS_TR[idx] }
            return nil
        }

        if apt.exempt {
            return "Sayın \(apt.name),\n\n\(store.apartmentName) (\(store.location)) \(year) yılı aidat tablosunda yönetici muafiyetiniz kayıtlıdır. Emeğiniz için teşekkür ederiz."
        } else if s.remaining == 0 && monthlyFee > 0 {
            return "Sayın \(apt.name) (Daire \(apt.no)),\n\n\(store.apartmentName) \(year) yılı toplam \(formatTL(s.paid)) aidat ödemenizin tamamı alınmıştır. Duyarlılığınız için teşekkür eder, iyi günler dileriz.\n\nApartman Yönetimi"
        } else {
            let preview = unpaidMonths.prefix(6).joined(separator: ", ") + (unpaidMonths.count > 6 ? "..." : "")
            return """
            Sayın \(apt.name) (Daire \(apt.no)),

            \(store.apartmentName) \(year) yılı aidat takip özetiniz aşağıdadır:
            • Toplam Ödenen: \(formatTL(s.paid))
            • Kalan Bakiye: \(formatTL(s.remaining))
            • Bekleyen Aylar: \(preview.isEmpty ? "-" : preview)

            Müsait olduğunuzda ödemenizi iletmenizi rica eder, iyi günler dileriz.

            Apartman Yönetimi
            """
        }
    }

    static func isResidentFilled(_ apt: ApartmentItem) -> Bool {
        if !apt.phone.isEmpty { return true }
        let pattern = #"^Daire \d+( \(Yönetici\))?$"#
        return apt.name.trimmingCharacters(in: .whitespaces).range(of: pattern, options: .regularExpression) == nil
    }
}
