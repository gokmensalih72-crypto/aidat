import Foundation
import SwiftUI
import UniformTypeIdentifiers
#if canImport(UIKit)
import UIKit
#elseif canImport(AppKit)
import AppKit
#endif

struct BinaryExportDocument: FileDocument {
    static var readableContentTypes: [UTType] { [.data, .json, .commaSeparatedText, .pdf] }
    var data: Data

    init(data: Data) {
        self.data = data
    }

    init(configuration: ReadConfiguration) throws {
        self.data = configuration.file.regularFileContents ?? Data()
    }

    func fileWrapper(configuration: WriteConfiguration) throws -> FileWrapper {
        FileWrapper(regularFileWithContents: data)
    }
}

enum CsvTools {
    static func decodeCsvData(_ data: Data) -> String {
        let bytes = [UInt8](data)
        if bytes.count >= 2 && bytes[0] == 0xFF && bytes[1] == 0xFE {
            if let s = String(data: data, encoding: .utf16LittleEndian) { return s }
        }
        if let utf8 = String(data: data, encoding: .utf8) {
            return utf8
        }
        let win1254 = String.Encoding(
            rawValue: CFStringConvertEncodingToNSStringEncoding(
                CFStringEncoding(CFStringEncodings.windowsLatin5.rawValue)
            )
        )
        return String(data: data, encoding: win1254)
            ?? String(data: data, encoding: .isoLatin1)
            ?? ""
    }

    static func parseRows(_ raw: String) -> [[String]] {
        let cleaned = raw.hasPrefix("\u{FEFF}") ? String(raw.dropFirst()) : raw
        let lines = cleaned.components(separatedBy: .newlines).filter { !$0.trimmingCharacters(in: .whitespaces).isEmpty }
        guard let first = lines.first else { return [] }
        let delimiter: Character = first.contains(";") ? ";" : (first.contains("\t") ? "\t" : ",")
        return lines.map { splitLine($0, delimiter: delimiter) }
    }

    private static func splitLine(_ line: String, delimiter: Character) -> [String] {
        var cells: [String] = []
        var current = ""
        var inQuotes = false
        let chars = Array(line)
        var i = 0
        while i < chars.count {
            let ch = chars[i]
            if ch == "\"" {
                if inQuotes && i + 1 < chars.count && chars[i + 1] == "\"" {
                    current.append("\"")
                    i += 1
                } else {
                    inQuotes.toggle()
                }
            } else if ch == delimiter && !inQuotes {
                cells.append(current.trimmingCharacters(in: .whitespaces))
                current = ""
            } else {
                current.append(ch)
            }
            i += 1
        }
        cells.append(current.trimmingCharacters(in: .whitespaces))
        return cells
    }

    static func parseResidentCsv(_ data: Data) -> Result<[ResidentImportRow], Error> {
        let rows = parseRows(decodeCsvData(data))
        guard rows.count >= 2 else {
            return .failure(NSError(domain: "CsvTools", code: 1, userInfo: [NSLocalizedDescriptionKey: "Dosyada sakin satırı bulunamadı"]))
        }
        let headers = rows[0].map { $0.lowercased(with: AidatFormatters.trLocale).trimmingCharacters(in: .whitespaces) }
        let iNo = headers.firstIndex { $0.contains("daire") || $0 == "no" }
        let iAd = headers.firstIndex { $0.hasPrefix("ad") || $0.contains("isim") || $0.contains("sakin") }
        let iTel = headers.firstIndex { $0.contains("tel") || $0.contains("gsm") || $0.contains("cep") }
        guard let noIdx = iNo, (iAd != nil || iTel != nil) else {
            return .failure(NSError(domain: "CsvTools", code: 2, userInfo: [NSLocalizedDescriptionKey: "Başlıklar bulunamadı: Daire No, Ad Soyad, Telefon"]))
        }
        var out: [ResidentImportRow] = []
        for r in rows.dropFirst() {
            let noStr = noIdx < r.count ? r[noIdx].filter(\.isNumber) : ""
            guard let no = Int(noStr), no > 0 else { continue }
            let name = iAd.flatMap { $0 < r.count ? r[$0].trimmingCharacters(in: .whitespaces) : "" } ?? ""
            let telRaw = iTel.flatMap { $0 < r.count ? r[$0].trimmingCharacters(in: .whitespaces) : "" } ?? ""
            let phone = telRaw.isEmpty ? nil : AidatFormatters.normalizeTurkishPhone(telRaw)
            if !name.isEmpty || (phone != nil && !phone!.isEmpty) {
                out.append(ResidentImportRow(no: no, name: name, phone: phone))
            }
        }
        return .success(out)
    }

    static func parseBankStatementCsv(_ data: Data) -> Result<BankImportPreview, Error> {
        let rows = parseRows(decodeCsvData(data))
        guard rows.count >= 2 else {
            return .failure(NSError(domain: "CsvTools", code: 3, userInfo: [NSLocalizedDescriptionKey: "Dosyada içe aktarılacak satır bulunamadı"]))
        }

        var headerIdx = 0
        for i in 0..<min(rows.count, 15) {
            let joined = rows[i].joined(separator: " ").lowercased(with: AidatFormatters.trLocale)
            let hasAmount = joined.contains("tutar") || joined.contains("borç") || joined.contains("borc") || joined.contains("miktar") || joined.contains("amount")
            let hasDesc = joined.contains("açıklama") || joined.contains("aciklama") || joined.contains("tarih") || joined.contains("detay")
            if hasAmount && hasDesc {
                headerIdx = i
                break
            }
        }

        let headers = rows[headerIdx].map { $0.lowercased(with: AidatFormatters.trLocale) }
        let dateIdx = headers.firstIndex { $0.contains("tarih") || $0.contains("date") }
        let titleIdx = headers.firstIndex { $0.contains("açıklama") || $0.contains("aciklama") || $0.contains("detay") || $0.contains("işlem") || $0.contains("islem") }
        let amountIdx = headers.firstIndex { $0.contains("tutar") || $0.contains("borç") || $0.contains("borc") || $0.contains("miktar") || $0.contains("amount") || $0.contains("çıkan") }
        let inIdx = headers.firstIndex { $0.contains("alacak") || $0.contains("gelen") || $0.contains("yatan") }
        let typeIdx = headers.firstIndex { $0 == "tür" || $0 == "tur" || $0 == "tip" }
        let catIdx = headers.firstIndex { $0.contains("kategori") || $0.contains("category") }

        guard amountIdx != nil || inIdx != nil else {
            return .failure(NSError(domain: "CsvTools", code: 4, userInfo: [NSLocalizedDescriptionKey: "Tutar sütunu bulunamadı"]))
        }

        let body = Array(rows.dropFirst(headerIdx + 1))
        let hasNegative = amountIdx.map { idx in
            body.contains { row in
                idx < row.count && (AidatFormatters.parseTRNumber(row[idx]) ?? 0) < 0
            }
        } ?? false

        var expenses: [CashTransaction] = []
        var incomes: [CashTransaction] = []
        var skippedDues = 0
        let baseId = Int64(Date().timeIntervalSince1970 * 1000)

        for (i, row) in body.enumerated() {
            if row.allSatisfy({ $0.trimmingCharacters(in: .whitespaces).isEmpty }) { continue }
            var val = amountIdx.flatMap { $0 < row.count ? AidatFormatters.parseTRNumber(row[$0]) : nil }
            var isIncome = false
            let incoming = inIdx.flatMap { $0 < row.count ? AidatFormatters.parseTRNumber(row[$0]).map(abs) : nil } ?? 0
            let typeStr = typeIdx.flatMap { $0 < row.count ? row[$0].lowercased(with: AidatFormatters.trLocale) : "" } ?? ""

            if incoming > 0 {
                val = incoming
                isIncome = true
            } else if typeStr.contains("gelir") {
                isIncome = true
            } else if typeStr.contains("gider") {
                isIncome = false
            } else if inIdx == nil && hasNegative, let v = val {
                isIncome = v > 0
            }

            guard let amount = val, amount != 0 else { continue }
            let rawTitle = titleIdx.flatMap { $0 < row.count ? row[$0].trimmingCharacters(in: .whitespaces) : "" } ?? ""
            let title = rawTitle.isEmpty ? "Banka Hareketi" : String(rawTitle.prefix(60))
            if isIncome && title.lowercased(with: AidatFormatters.trLocale).contains("aidat") {
                skippedDues += 1
                continue
            }
            let rawCat = catIdx.flatMap { $0 < row.count ? row[$0].trimmingCharacters(in: .whitespaces) : "" } ?? ""
            let category = rawCat.isEmpty ? (isIncome ? "Diğer" : AidatFormatters.detectExpenseCategory(title)) : rawCat
            let rawDate = dateIdx.flatMap { $0 < row.count ? row[$0] : "" } ?? ""
            let dateStr = rawDate.isEmpty ? AidatFormatters.formatDateShortTR() : AidatFormatters.formatISODateToTR(rawDate)

            let tx = CashTransaction(id: baseId + Int64(i), title: title, category: category, amount: abs(amount), date: dateStr)
            if isIncome { incomes.append(tx) } else { expenses.append(tx) }
        }

        return .success(BankImportPreview(expenses: expenses, extraIncomes: incomes, skippedDuesCount: skippedDues))
    }

    static func buildResidentTemplateCsv(_ apartments: [ApartmentItem]) -> Data {
        let rows = apartments.map { a in
            let phone = a.phone.isEmpty ? "" : "0" + (a.phone.hasPrefix("90") ? String(a.phone.dropFirst(2)) : a.phone)
            let name = a.name.replacingOccurrences(of: ";", with: " ").replacingOccurrences(of: "\n", with: " ")
            return "\(a.no);\(name);\(phone)"
        }
        let csv = "\u{FEFF}Daire No;Ad Soyad;Telefon\n" + rows.joined(separator: "\n")
        return Data(csv.utf8)
    }

    static func buildAnnualDuesCsv(_ yearData: YearData) -> Data {
        let headers = ["Daire No", "Ad Soyad", "Durum"] + MONTHS_TR + ["Toplam Ödenen", "Kalan Aidat", "Yıllık Hedef"]
        let rows = yearData.apartments.map { apt in
            let s = AidatFormatters.computeAptStats(apt, monthlyFee: yearData.monthlyFee)
            let status = apt.exempt ? "Yönetici Muaf" : ((s.remaining == 0 && yearData.monthlyFee > 0) ? "Tamamlandı" : "Devam Ediyor")
            let cells = [String(apt.no), "\"\(apt.name.replacingOccurrences(of: "\"", with: "\"\""))\"", status]
                + apt.payments.map { formatCsvNum($0.amount) }
                + [formatCsvNum(s.paid), formatCsvNum(s.remaining), formatCsvNum(s.annualTarget)]
            return cells.joined(separator: ";")
        }
        let csv = "\u{FEFF}" + ([headers.joined(separator: ";")] + rows).joined(separator: "\n")
        return Data(csv.utf8)
    }

    static func buildExpensesCsv(_ yearData: YearData) -> Data {
        let sanitize = { (s: String) in s.replacingOccurrences(of: ";", with: " ").replacingOccurrences(of: "\n", with: " ") }
        let exp = yearData.expenses.map { [sanitize($0.date), sanitize($0.title), sanitize($0.category), "Gider", formatCsvNum($0.amount)].joined(separator: ";") }
        let inc = yearData.extraIncomes.map { [sanitize($0.date), sanitize($0.title), sanitize($0.category), "Gelir", formatCsvNum($0.amount)].joined(separator: ";") }
        let csv = "\u{FEFF}Tarih;Açıklama;Kategori;Tür;Tutar\n" + (exp + inc).joined(separator: "\n")
        return Data(csv.utf8)
    }

    private static func formatCsvNum(_ val: Double) -> String {
        if abs(val.truncatingRemainder(dividingBy: 1)) > 0.001 {
            return String(format: "%.2f", val).replacingOccurrences(of: ".", with: ",")
        }
        return String(Int64(val))
    }
}

enum PdfReportBuilder {
    static func buildPdfData(
        store: BuildingStore,
        year: Int,
        isMonthly: Bool,
        monthIndex: Int
    ) -> Data {
        let yearData = store.years[String(year)] ?? YearData()
        let monthName = isMonthly && (0..<12).contains(monthIndex) ? MONTHS_TR[monthIndex] : ""
        let pageRect = CGRect(x: 0, y: 0, width: 595, height: 842)

        var totalDues = 0.0
        let duesRows: [[String]] = yearData.apartments.map { apt in
            if isMonthly {
                let p = apt.payments[monthIndex]
                totalDues += p.amount
                return [String(apt.no), apt.name, apt.exempt ? "Muaf" : (p.amount > 0 ? "Ödendi" : "Bekliyor"), p.date.isEmpty ? "-" : p.date, AidatFormatters.formatTL(p.amount)]
            } else {
                let s = AidatFormatters.computeAptStats(apt, monthlyFee: yearData.monthlyFee)
                totalDues += s.paid
                let status = apt.exempt ? "Muaf" : ((s.remaining == 0 && yearData.monthlyFee > 0) ? "Tamamlandı" : "Devam Ediyor")
                return [String(apt.no), apt.name, status, AidatFormatters.formatTL(s.paid), AidatFormatters.formatTL(s.remaining)]
            }
        }

        let extraList = isMonthly ? yearData.extraIncomes.filter { AidatFormatters.expenseMatchesMonth($0.date, monthIndex: monthIndex) } : yearData.extraIncomes
        let totalExtra = extraList.reduce(0.0) { $0 + $1.amount }
        let expList = isMonthly ? yearData.expenses.filter { AidatFormatters.expenseMatchesMonth($0.date, monthIndex: monthIndex) } : yearData.expenses
        let totalExp = expList.reduce(0.0) { $0 + $1.amount }
        let netBalance = (totalDues + totalExtra) - totalExp

        let title = "\(store.apartmentName) - \(year) \(isMonthly ? "\(monthName) Ayı" : "Yıllık Toplu") Gelir & Gider Raporu"
        let df = DateFormatter()
        df.locale = AidatFormatters.trLocale
        df.dateFormat = "dd.MM.yyyy"
        let subtitle = "\(store.location) | Oluşturma Tarihi: \(df.string(from: Date()))"

        let summaryLines = [
            "Toplam Gelir (Aidat + Ek): \(AidatFormatters.formatTL(totalDues + totalExtra))",
            "Toplam Gider: \(AidatFormatters.formatTL(totalExp))",
            "\(isMonthly ? "Ay Net Farkı" : "Net Kasa"): \(AidatFormatters.formatTL(netBalance))"
        ]

        var bodyLines: [String] = []
        bodyLines.append("1. Aidat Tahsilatı")
        if duesRows.isEmpty {
            bodyLines.append("   Kayıtlı daire yok")
        } else {
            duesRows.forEach { r in bodyLines.append("   Daire \(r[0])  |  \(r[1])  |  \(r[2])  |  \(r[3])  |  \(r[4])") }
        }
        if !extraList.isEmpty {
            bodyLines.append("")
            bodyLines.append("2. Ek Gelirler")
            extraList.forEach { e in bodyLines.append("   \(e.date)  |  \(e.title) (\(e.category))  |  +\(AidatFormatters.formatTL(e.amount))") }
        }
        bodyLines.append("")
        bodyLines.append("\(extraList.isEmpty ? "2." : "3.") Apartman Giderleri")
        if expList.isEmpty {
            bodyLines.append("   Bu dönem için kayıtlı gider yok")
        } else {
            expList.forEach { e in bodyLines.append("   \(e.date)  |  \(e.title) (\(e.category))  |  -\(AidatFormatters.formatTL(e.amount))") }
        }

        #if canImport(UIKit)
        let renderer = UIGraphicsPDFRenderer(bounds: pageRect)
        return renderer.pdfData { ctx in
            ctx.beginPage()
            var y: CGFloat = 36
            UIColor(red: 15/255, green: 23/255, blue: 42/255, alpha: 1).setFill()
            ctx.fill(CGRect(x: 0, y: 0, width: pageRect.width, height: 82))

            let titleAttrs: [NSAttributedString.Key: Any] = [
                .font: UIFont.boldSystemFont(ofSize: 14),
                .foregroundColor: UIColor.white
            ]
            let subAttrs: [NSAttributedString.Key: Any] = [
                .font: UIFont.systemFont(ofSize: 9.5),
                .foregroundColor: UIColor(white: 0.85, alpha: 1)
            ]
            title.draw(in: CGRect(x: 36, y: 22, width: 523, height: 24), withAttributes: titleAttrs)
            subtitle.draw(in: CGRect(x: 36, y: 50, width: 523, height: 18), withAttributes: subAttrs)
            y = 100

            let summaryAttrs: [NSAttributedString.Key: Any] = [
                .font: UIFont.boldSystemFont(ofSize: 11),
                .foregroundColor: UIColor(red: 15/255, green: 23/255, blue: 42/255, alpha: 1)
            ]
            for line in summaryLines {
                line.draw(at: CGPoint(x: 36, y: y), withAttributes: summaryAttrs)
                y += 18
            }
            y += 12

            let rowAttrs: [NSAttributedString.Key: Any] = [
                .font: UIFont.systemFont(ofSize: 9.5),
                .foregroundColor: UIColor(red: 30/255, green: 41/255, blue: 59/255, alpha: 1)
            ]
            let headingAttrs: [NSAttributedString.Key: Any] = [
                .font: UIFont.boldSystemFont(ofSize: 11),
                .foregroundColor: UIColor(red: 5/255, green: 150/255, blue: 105/255, alpha: 1)
            ]
            for line in bodyLines {
                if y > 790 {
                    ctx.beginPage()
                    y = 40
                }
                let isHeading = line.hasPrefix("1.") || line.hasPrefix("2.") || line.hasPrefix("3.")
                line.draw(in: CGRect(x: 36, y: y, width: 523, height: 18), withAttributes: isHeading ? headingAttrs : rowAttrs)
                y += 17
            }
        }
        #elseif canImport(AppKit)
        let pdfData = NSMutableData()
        var mediaBox = pageRect
        guard let consumer = CGDataConsumer(data: pdfData as CFMutableData),
              let cgContext = CGContext(consumer: consumer, mediaBox: &mediaBox, nil) else {
            return Data()
        }
        let beginPage = {
            cgContext.beginPDFPage(nil)
            let nsCtx = NSGraphicsContext(cgContext: cgContext, flipped: true)
            NSGraphicsContext.current = nsCtx
            cgContext.translateBy(x: 0, y: pageRect.height)
            cgContext.scaleBy(x: 1, y: -1)
        }
        beginPage()
        NSColor(red: 15/255, green: 23/255, blue: 42/255, alpha: 1).setFill()
        NSBezierPath(rect: CGRect(x: 0, y: 0, width: pageRect.width, height: 82)).fill()

        title.draw(in: CGRect(x: 36, y: 22, width: 523, height: 24), withAttributes: [
            .font: NSFont.boldSystemFont(ofSize: 14),
            .foregroundColor: NSColor.white
        ])
        subtitle.draw(in: CGRect(x: 36, y: 50, width: 523, height: 18), withAttributes: [
            .font: NSFont.systemFont(ofSize: 9.5),
            .foregroundColor: NSColor(white: 0.85, alpha: 1)
        ])

        var y: CGFloat = 100
        for line in summaryLines {
            line.draw(at: CGPoint(x: 36, y: y), withAttributes: [
                .font: NSFont.boldSystemFont(ofSize: 11),
                .foregroundColor: NSColor(red: 15/255, green: 23/255, blue: 42/255, alpha: 1)
            ])
            y += 18
        }
        y += 12
        for line in bodyLines {
            if y > 790 {
                cgContext.endPDFPage()
                beginPage()
                y = 40
            }
            let isHeading = line.hasPrefix("1.") || line.hasPrefix("2.") || line.hasPrefix("3.")
            line.draw(in: CGRect(x: 36, y: y, width: 523, height: 18), withAttributes: [
                .font: isHeading ? NSFont.boldSystemFont(ofSize: 11) : NSFont.systemFont(ofSize: 9.5),
                .foregroundColor: isHeading ? NSColor(red: 5/255, green: 150/255, blue: 105/255, alpha: 1) : NSColor.darkGray
            ])
            y += 17
        }
        cgContext.endPDFPage()
        cgContext.closePDF()
        return pdfData as Data
        #else
        return Data()
        #endif
    }
}

enum PlatformActions {
    static func copyToClipboard(_ text: String) {
        #if canImport(UIKit)
        UIPasteboard.general.string = text
        #elseif canImport(AppKit)
        NSPasteboard.general.clearContents()
        NSPasteboard.general.setString(text, forType: .string)
        #endif
    }

    static func phoneURL(_ normalizedPhone: String) -> URL? {
        guard !normalizedPhone.isEmpty else { return nil }
        return URL(string: "tel://+\(normalizedPhone)")
    }

    static func whatsAppURL(_ normalizedPhone: String, text: String) -> URL? {
        let encoded = text.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? ""
        return URL(string: "https://wa.me/\(normalizedPhone)?text=\(encoded)")
    }

    static func smsURL(_ normalizedPhone: String, text: String) -> URL? {
        let encoded = text.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? ""
        let prefix = normalizedPhone.isEmpty ? "" : "+\(normalizedPhone)"
        return URL(string: "sms:\(prefix)&body=\(encoded)")
    }
}
