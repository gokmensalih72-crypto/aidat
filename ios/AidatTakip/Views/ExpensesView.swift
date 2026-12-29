import SwiftUI

struct ExpensesView: View {
    @Bindable var dataStore: AidatStore
    let onImportBankCsv: () -> Void
    let onExportExpensesCsv: () -> Void

    @State private var expTitle = ""
    @State private var expCategory = EXPENSE_CATEGORIES[0]
    @State private var expAmount = ""
    @State private var expDate = Date()

    @State private var incTitle = ""
    @State private var incCategory = EXTRA_INCOME_CATEGORIES[0]
    @State private var incAmount = ""
    @State private var incDate = Date()

    var body: some View {
        let stats = dataStore.globalStats
        let yearData = dataStore.activeYearData

        ScrollView {
            VStack(spacing: 14) {
                // Summary bar
                HStack(spacing: 0) {
                    metricCol("EK GELİR", "+\(AidatFormatters.formatTL(stats.totalExtraIncome))", AppColors.teal600)
                    Divider().frame(height: 36)
                    metricCol("GİDER", "-\(AidatFormatters.formatTL(stats.totalExpenses))", AppColors.rose600)
                    Divider().frame(height: 36)
                    metricCol("NET KASA", AidatFormatters.formatTL(stats.netBalance), stats.netBalance < 0 ? AppColors.rose600 : AppColors.emerald600)
                }
                .padding(.vertical, 16)
                .background(.background)
                .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
                .overlay(RoundedRectangle(cornerRadius: 20).stroke(AppColors.cardBorder, lineWidth: 1))

                // Entry cards (adaptive 1 or 2 columns)
                LazyVGrid(columns: [GridItem(.adaptive(minimum: 320), spacing: 14)], spacing: 14) {
                    // Expense form
                    VStack(alignment: .leading, spacing: 10) {
                        Label("Yeni Gider Ekle", systemImage: "plus.circle.fill")
                            .font(.subheadline.weight(.bold))
                        TextField("Açıklama (örn: Merdiven elektriği)", text: $expTitle)
                            .textFieldStyle(.roundedBorder)
                        HStack {
                            Picker("Kategori", selection: $expCategory) {
                                ForEach(EXPENSE_CATEGORIES, id: \.self) { Text($0) }
                            }
                            .labelsHidden()
                            TextField("Tutar (₺)", text: $expAmount)
                                .textFieldStyle(.roundedBorder)
                        }
                        HStack {
                            DatePicker("", selection: $expDate, displayedComponents: .date)
                                .labelsHidden()
                            Spacer()
                            Button("Gideri Kaydet") {
                                let amt = AidatFormatters.parseTRNumber(expAmount) ?? 0
                                dataStore.addTransaction(isExtraIncome: false, title: expTitle, category: expCategory, amount: amt, date: expDate)
                                if !expTitle.isEmpty && amt > 0 { expTitle = ""; expAmount = "" }
                            }
                            .buttonStyle(.borderedProminent)
                            .tint(AppColors.navy900)
                        }
                    }
                    .padding(16)
                    .background(.background)
                    .clipShape(RoundedRectangle(cornerRadius: 20))
                    .overlay(RoundedRectangle(cornerRadius: 20).stroke(AppColors.cardBorder, lineWidth: 1))

                    // Extra Income form
                    VStack(alignment: .leading, spacing: 10) {
                        Label("Ek Gelir Ekle", systemImage: "plus.circle.fill")
                            .font(.subheadline.weight(.bold))
                            .foregroundStyle(AppColors.teal600)
                        TextField("Açıklama (örn: Çatı onarımı ek toplama)", text: $incTitle)
                            .textFieldStyle(.roundedBorder)
                        HStack {
                            Picker("Kategori", selection: $incCategory) {
                                ForEach(EXTRA_INCOME_CATEGORIES, id: \.self) { Text($0) }
                            }
                            .labelsHidden()
                            TextField("Tutar (₺)", text: $incAmount)
                                .textFieldStyle(.roundedBorder)
                        }
                        HStack {
                            DatePicker("", selection: $incDate, displayedComponents: .date)
                                .labelsHidden()
                            Spacer()
                            Button("Ek Geliri Kaydet") {
                                let amt = AidatFormatters.parseTRNumber(incAmount) ?? 0
                                dataStore.addTransaction(isExtraIncome: true, title: incTitle, category: incCategory, amount: amt, date: incDate)
                                if !incTitle.isEmpty && amt > 0 { incTitle = ""; incAmount = "" }
                            }
                            .buttonStyle(.borderedProminent)
                            .tint(AppColors.emerald600)
                        }
                    }
                    .padding(16)
                    .background(AppColors.emerald50.opacity(0.45))
                    .background(.background)
                    .clipShape(RoundedRectangle(cornerRadius: 20))
                    .overlay(RoundedRectangle(cornerRadius: 20).stroke(AppColors.emerald500.opacity(0.35), lineWidth: 1))
                }

                // Bank CSV card
                VStack(alignment: .leading, spacing: 10) {
                    HStack {
                        Label("Banka CSV (Gider-Gelir)", systemImage: "tablecells")
                            .font(.subheadline.weight(.bold))
                        Spacer()
                        Button("CSV İndir", action: onExportExpensesCsv)
                            .font(.caption.weight(.bold))
                    }
                    Text("Bankadan indirdiğiniz CSV hesap hareketleri tablosunu seçerek gider ve ek gelirleri topluca ekleyebilirsiniz.")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                    Button(action: onImportBankCsv) {
                        Label("CSV Dosyası Seç ve İçe Aktar", systemImage: "square.and.arrow.down")
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 8)
                    }
                    .buttonStyle(.bordered)
                }
                .padding(16)
                .background(.background)
                .clipShape(RoundedRectangle(cornerRadius: 20))
                .overlay(RoundedRectangle(cornerRadius: 20).stroke(AppColors.cardBorder, lineWidth: 1))

                // Saved Extra Incomes
                sectionHeader("KAYITLI EK GELİRLER (\(yearData.extraIncomes.count))", AppColors.teal600)
                if yearData.extraIncomes.isEmpty {
                    emptyBox("\(dataStore.currentYear) yılı için henüz ek gelir kaydı yok.")
                } else {
                    ForEach(yearData.extraIncomes) { inc in
                        txRow(inc, isExtra: true) {
                            dataStore.deleteTransaction(id: inc.id, isExtraIncome: true)
                        }
                    }
                }

                // Saved Expenses
                sectionHeader("KAYITLI GİDERLER (\(yearData.expenses.count))", .secondary)
                if yearData.expenses.isEmpty {
                    emptyBox("\(dataStore.currentYear) yılı için henüz gider kaydı eklenmedi.")
                } else {
                    ForEach(yearData.expenses) { ex in
                        txRow(ex, isExtra: false) {
                            dataStore.deleteTransaction(id: ex.id, isExtraIncome: false)
                        }
                    }
                }
            }
            .padding(16)
        }
        .alert("Gelir Satırları Bulundu", isPresented: Binding(
            get: { dataStore.pendingBankImport != nil },
            set: { if !$0 { dataStore.pendingBankImport = nil } }
        )) {
            Button("Sadece Giderler", role: .cancel) {
                if let p = dataStore.pendingBankImport {
                    dataStore.commitBankImport(p, includeExtraIncome: false)
                }
            }
            Button("Ek Gelirleri de Ekle") {
                if let p = dataStore.pendingBankImport {
                    dataStore.commitBankImport(p, includeExtraIncome: true)
                }
            }
        } message: {
            if let p = dataStore.pendingBankImport {
                Text("\(p.expenses.count) gider ve \(p.extraIncomes.count) gelir satırı bulundu. Gelir satırları Ek Gelir olarak eklensin mi?")
            }
        }
    }

    private func metricCol(_ label: String, _ value: String, _ color: Color) -> some View {
        VStack(spacing: 4) {
            Text(label).font(.caption2.weight(.bold)).foregroundStyle(.secondary)
            Text(value).font(.subheadline.weight(.heavy)).foregroundStyle(color).lineLimit(1)
        }
        .frame(maxWidth: .infinity)
    }

    private func sectionHeader(_ text: String, _ color: Color) -> some View {
        Text(text)
            .font(.caption.weight(.bold))
            .foregroundStyle(color)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, 4)
    }

    private func emptyBox(_ text: String) -> some View {
        Text(text)
            .font(.caption)
            .foregroundStyle(.secondary)
            .frame(maxWidth: .infinity)
            .padding(18)
            .background(.background)
            .clipShape(RoundedRectangle(cornerRadius: 16))
            .overlay(RoundedRectangle(cornerRadius: 16).stroke(AppColors.cardBorder, lineWidth: 1))
    }

    private func txRow(_ tx: CashTransaction, isExtra: Bool, onDelete: @escaping () -> Void) -> some View {
        HStack(spacing: 12) {
            Image(systemName: isExtra ? "arrow.up.right.circle.fill" : "doc.text.fill")
                .font(.title3)
                .foregroundStyle(isExtra ? AppColors.emerald600 : AppColors.amber600)
                .frame(width: 40, height: 40)
                .background(isExtra ? AppColors.emerald50 : AppColors.amber50)
                .clipShape(RoundedRectangle(cornerRadius: 10))

            VStack(alignment: .leading, spacing: 2) {
                Text(tx.title).font(.subheadline.weight(.bold)).lineLimit(1)
                Text("\(tx.category) • \(tx.date.isEmpty ? "-" : tx.date)")
                    .font(.caption).foregroundStyle(.secondary)
            }
            Spacer()
            Text("\(isExtra ? "+" : "-")\(AidatFormatters.formatTL(tx.amount))")
                .font(.subheadline.weight(.heavy))
                .foregroundStyle(isExtra ? AppColors.emerald600 : AppColors.rose600)
            Button(role: .destructive, action: onDelete) {
                Image(systemName: "trash").font(.footnote)
            }
            .buttonStyle(.borderless)
        }
        .padding(12)
        .background(.background)
        .clipShape(RoundedRectangle(cornerRadius: 16))
        .overlay(RoundedRectangle(cornerRadius: 16).stroke(AppColors.cardBorder, lineWidth: 1))
    }
}
