import SwiftUI

struct ApartmentCardView: View {
    let apartment: ApartmentItem
    let monthlyFee: Double
    var isSelected: Bool = false

    private var stats: AptStats {
        AidatFormatters.computeAptStats(apartment, monthlyFee: monthlyFee)
    }

    private var isCompleted: Bool {
        !apartment.exempt && stats.remaining == 0 && monthlyFee > 0
    }

    private var badgeInfo: (text: String, bg: Color, fg: Color) {
        if apartment.exempt {
            return ("Yönetici Muaf", AppColors.indigo50, AppColors.indigo600)
        } else if isCompleted {
            return ("✓ Tamamlandı", AppColors.emerald50, AppColors.emerald600)
        } else if stats.paid > 0 {
            return ("\(stats.paidMonthsCount)/12 Ay", AppColors.amber50, AppColors.amber600)
        } else {
            return ("Ödeme Bekliyor", AppColors.rose50, AppColors.rose600)
        }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 12) {
                Text("\(apartment.no)")
                    .font(.headline.weight(.heavy))
                    .foregroundStyle(isSelected ? .white : AppColors.navy900)
                    .frame(width: 42, height: 42)
                    .background(isSelected ? AppColors.emerald600 : Color.gray.opacity(0.12))
                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))

                VStack(alignment: .leading, spacing: 4) {
                    Text(apartment.name)
                        .font(.subheadline.weight(.bold))
                        .foregroundStyle(.primary)
                        .lineLimit(1)

                    Text(badgeInfo.text)
                        .font(.caption2.weight(.bold))
                        .padding(.horizontal, 8)
                        .padding(.vertical, 3)
                        .background(badgeInfo.bg)
                        .foregroundStyle(badgeInfo.fg)
                        .clipShape(Capsule())
                }

                Spacer()

                VStack(alignment: .trailing, spacing: 2) {
                    Text(apartment.exempt ? "Muaf" : AidatFormatters.formatTL(stats.paid))
                        .font(.subheadline.weight(.heavy))
                        .foregroundStyle(apartment.exempt ? AppColors.indigo600 : AppColors.emerald600)
                    Text(
                        apartment.exempt ? "-" :
                            (stats.remaining > 0 ? "Kalan: \(AidatFormatters.formatTL(stats.remaining))" : "Borcu yok")
                    )
                    .font(.caption)
                    .foregroundStyle(!apartment.exempt && stats.remaining > 0 ? AppColors.rose600 : .secondary)
                }
            }

            if !apartment.exempt {
                GeometryReader { geo in
                    ZStack(alignment: .leading) {
                        Capsule()
                            .fill(Color.gray.opacity(0.15))
                            .frame(height: 6)
                        Capsule()
                            .fill(isCompleted ? AppColors.emerald500 : AppColors.amber600)
                            .frame(width: max(0, geo.size.width * stats.progressRatio), height: 6)
                    }
                }
                .frame(height: 6)
            }
        }
        .padding(14)
        .background(.background)
        .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 18, style: .continuous)
                .stroke(isSelected ? AppColors.emerald600 : AppColors.cardBorder, lineWidth: isSelected ? 1.5 : 1)
        )
    }
}

struct ApartmentDetailView: View {
    @Bindable var dataStore: AidatStore
    let apartmentId: Int64
    var onDismiss: () -> Void

    @Environment(\.openURL) private var openURL
    @State private var editNo: String = ""
    @State private var editName: String = ""
    @State private var editPhone: String = ""
    @State private var showMessageSheet = false
    @State private var showDeleteAlert = false

    private var apartment: ApartmentItem? {
        dataStore.activeYearData.apartments.first { $0.id == apartmentId }
    }

    var body: some View {
        if let apt = apartment {
            let fee = dataStore.activeYearData.monthlyFee
            let stats = AidatFormatters.computeAptStats(apt, monthlyFee: fee)

            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    // Header summary
                    HStack {
                        VStack(alignment: .leading, spacing: 4) {
                            Text("Daire \(apt.no) • \(apt.name)")
                                .font(.title3.weight(.bold))
                            HStack(spacing: 8) {
                                Text("Ödenen: \(AidatFormatters.formatTL(stats.paid))")
                                    .foregroundStyle(AppColors.emerald600)
                                Text("•").foregroundStyle(.secondary)
                                Text("Kalan: \(AidatFormatters.formatTL(stats.remaining))")
                                    .foregroundStyle(stats.remaining > 0 ? AppColors.rose600 : .secondary)
                            }
                            .font(.caption.weight(.semibold))
                        }
                        Spacer()
                        Button(action: onDismiss) {
                            Image(systemName: "xmark.circle.fill")
                                .font(.title2)
                                .foregroundStyle(.secondary)
                        }
                        .buttonStyle(.plain)
                    }

                    if !apt.phone.isEmpty, let url = PlatformActions.phoneURL(apt.phone) {
                        Button {
                            openURL(url)
                        } label: {
                            Label("Ara: \(AidatFormatters.formatPhoneDisplay(apt.phone))", systemImage: "phone.fill")
                                .font(.subheadline.weight(.semibold))
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 12)
                        }
                        .buttonStyle(.borderedProminent)
                        .tint(AppColors.emerald600)
                    }

                    HStack(spacing: 10) {
                        Button {
                            dataStore.markFullYearPaid(aptId: apt.id)
                        } label: {
                            Label("Tüm Yılı Öde", systemImage: "checkmark.circle.fill")
                                .font(.caption.weight(.semibold))
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 10)
                        }
                        .buttonStyle(.borderedProminent)
                        .tint(AppColors.emerald600)

                        Button {
                            showMessageSheet = true
                        } label: {
                            Label("Mesaj Gönder", systemImage: "message.fill")
                                .font(.caption.weight(.semibold))
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 10)
                        }
                        .buttonStyle(.borderedProminent)
                        .tint(AppColors.navy900)
                    }

                    // Edit card
                    VStack(spacing: 10) {
                        HStack(spacing: 8) {
                            TextField("No", text: $editNo)
                                .textFieldStyle(.roundedBorder)
                                .frame(width: 68)
                            TextField("Ad Soyad", text: $editName)
                                .textFieldStyle(.roundedBorder)
                        }
                        HStack(spacing: 8) {
                            TextField("Telefon (05xx...)", text: $editPhone)
                                .textFieldStyle(.roundedBorder)
                            Button("Kaydet") {
                                dataStore.updateApartmentInfo(
                                    id: apt.id,
                                    no: Int(editNo) ?? apt.no,
                                    name: editName,
                                    phone: editPhone
                                )
                            }
                            .buttonStyle(.borderedProminent)
                            .tint(AppColors.navy900)
                        }

                        Divider()

                        HStack {
                            Toggle("Yönetici Muafiyeti (Aidat Dışı)", isOn: Binding(
                                get: { apt.exempt },
                                set: { dataStore.toggleExempt(id: apt.id, exempt: $0) }
                            ))
                            .font(.caption.weight(.semibold))

                            Button(role: .destructive) {
                                showDeleteAlert = true
                            } label: {
                                Label("Çıkar", systemImage: "trash")
                                    .font(.caption.weight(.semibold))
                            }
                            .buttonStyle(.bordered)
                        }
                    }
                    .padding(14)
                    .background(.background)
                    .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                    .overlay(RoundedRectangle(cornerRadius: 16).stroke(AppColors.cardBorder, lineWidth: 1))

                    // 12 months
                    ForEach(0..<12, id: \.self) { mIdx in
                        MonthPaymentRow(
                            title: "\(MONTHS_TR[mIdx]) \(dataStore.currentYear)",
                            payment: apt.payments[mIdx],
                            onToggle: { dataStore.toggleMonthPaid(aptId: apt.id, monthIndex: mIdx) },
                            onUpdate: { amt, date in
                                dataStore.updateMonthPayment(aptId: apt.id, monthIndex: mIdx, amount: amt, date: date)
                            }
                        )
                    }
                }
                .padding(16)
            }
            .onAppear {
                editNo = "\(apt.no)"
                editName = apt.name
                editPhone = apt.phone
            }
            .onChange(of: apt.id) { _, _ in
                editNo = "\(apt.no)"
                editName = apt.name
                editPhone = apt.phone
            }
            .sheet(isPresented: $showMessageSheet) {
                MessageComposerSheet(
                    apartment: apt,
                    store: dataStore.store,
                    year: dataStore.currentYear,
                    monthlyFee: fee,
                    onCopied: { dataStore.showToast("Mesaj panoya kopyalandı") }
                )
            }
            .alert("Daireyi Çıkar", isPresented: $showDeleteAlert) {
                Button("İptal", role: .cancel) {}
                Button("Sil", role: .destructive) {
                    dataStore.deleteApartment(id: apt.id)
                    onDismiss()
                }
            } message: {
                Text("Daire \(apt.no) (\(apt.name)) listeden çıkarılacak. Onaylıyor musunuz?")
            }
        } else {
            ContentUnavailableView("Daire Seçin", systemImage: "door.left.hand.closed")
        }
    }
}

private struct MonthPaymentRow: View {
    let title: String
    let payment: MonthlyPayment
    let onToggle: () -> Void
    let onUpdate: (Double, String) -> Void

    @State private var amountText: String = ""
    @State private var selectedDate: Date = Date()
    @State private var showDatePicker = false

    private var isPaid: Bool { payment.amount > 0 }

    var body: some View {
        VStack(spacing: 8) {
            HStack {
                Text(title)
                    .font(.subheadline.weight(.bold))
                Spacer()
                Button(action: onToggle) {
                    Text(isPaid ? "✓ Ödendi" : "Ödendi Yap")
                        .font(.caption.weight(.semibold))
                }
                .buttonStyle(.borderedProminent)
                .tint(isPaid ? AppColors.emerald600 : Color.gray.opacity(0.25))
                .foregroundStyle(isPaid ? .white : .primary)
            }

            HStack(spacing: 8) {
                TextField("Tutar (₺)", text: $amountText)
                    .textFieldStyle(.roundedBorder)
                    .onSubmit {
                        let val = AidatFormatters.parseTRNumber(amountText) ?? 0
                        onUpdate(val, payment.date)
                    }

                Button {
                    showDatePicker.toggle()
                } label: {
                    Label(payment.date.isEmpty ? "Tarih seç" : payment.date, systemImage: "calendar")
                        .font(.caption)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 6)
                }
                .buttonStyle(.bordered)
            }

            if showDatePicker {
                DatePicker("Ödeme Tarihi", selection: $selectedDate, displayedComponents: .date)
                    .datePickerStyle(.compact)
                    .onChange(of: selectedDate) { _, newVal in
                        let amt = AidatFormatters.parseTRNumber(amountText) ?? payment.amount
                        onUpdate(amt, AidatFormatters.formatDateShortTR(newVal))
                        showDatePicker = false
                    }
            }
        }
        .padding(12)
        .background(isPaid ? AppColors.emerald50.opacity(0.6) : Color.clear)
        .background(.background)
        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 14)
                .stroke(isPaid ? AppColors.emerald500.opacity(0.45) : AppColors.cardBorder, lineWidth: 1)
        )
        .onAppear { syncText() }
        .onChange(of: payment.amount) { _, _ in syncText() }
    }

    private func syncText() {
        if payment.amount == 0 {
            amountText = ""
        } else if payment.amount.truncatingRemainder(dividingBy: 1) == 0 {
            amountText = String(Int64(payment.amount))
        } else {
            amountText = String(payment.amount)
        }
    }
}

struct AddApartmentSheet: View {
    @Bindable var dataStore: AidatStore
    @Environment(\.dismiss) private var dismiss

    @State private var noText = ""
    @State private var nameText = ""
    @State private var phoneText = ""
    @State private var exempt = false

    var body: some View {
        NavigationStack {
            Form {
                Section("Daire Bilgileri") {
                    TextField("Daire No", text: $noText)
                    TextField("Ad Soyad (Örn: Ahmet YILMAZ)", text: $nameText)
                    TextField("Telefon (Opsiyonel)", text: $phoneText)
                    Toggle("Yönetici Muafiyeti (Aidat Dışı)", isOn: $exempt)
                }
            }
            .navigationTitle("Yeni Daire Ekle")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("İptal") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Ekle") {
                        let no = Int(noText) ?? 0
                        dataStore.addApartment(no: no, name: nameText, exempt: exempt, phone: phoneText)
                        if no > 0 && !nameText.trimmingCharacters(in: .whitespaces).isEmpty {
                            dismiss()
                        }
                    }
                    .fontWeight(.bold)
                }
            }
            .onAppear {
                let nextNo = (dataStore.activeYearData.apartments.map(\.no).max() ?? 0) + 1
                noText = "\(nextNo)"
            }
        }
    }
}

struct AddYearSheet: View {
    @Bindable var dataStore: AidatStore
    @Environment(\.dismiss) private var dismiss

    @State private var yearText = ""
    @State private var feeText = ""

    var body: some View {
        NavigationStack {
            Form {
                Section("Yeni Yıl Ayarları") {
                    TextField("Yıl (Örn: 2028)", text: $yearText)
                    TextField("Aylık Aidat Tutarı (₺)", text: $feeText)
                }
            }
            .navigationTitle("Yeni Yıl Ekle")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("İptal") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Oluştur") {
                        let y = Int(yearText) ?? 0
                        let f = AidatFormatters.parseTRNumber(feeText) ?? dataStore.activeYearData.monthlyFee
                        dataStore.createYear(y, monthlyFee: f)
                        if (2000...2100).contains(y) { dismiss() }
                    }
                    .fontWeight(.bold)
                }
            }
            .onAppear {
                yearText = "\((dataStore.availableYears.max() ?? dataStore.currentYear) + 1)"
                let fee = dataStore.activeYearData.monthlyFee
                feeText = fee > 0 ? String(Int64(fee)) : ""
            }
        }
    }
}

struct QuickPaySheet: View {
    @Bindable var dataStore: AidatStore
    @Environment(\.dismiss) private var dismiss

    @State private var selectedAptId: Int64 = 0
    @State private var selectedMonthIdx: Int = 0
    @State private var amountText: String = ""
    @State private var paymentDate: Date = Date()

    var body: some View {
        NavigationStack {
            Form {
                if dataStore.activeYearData.apartments.isEmpty {
                    Text("Önce en az bir daire eklemelisiniz.")
                } else {
                    Picker("Daire", selection: $selectedAptId) {
                        ForEach(dataStore.activeYearData.apartments) { apt in
                            Text("Daire \(apt.no) - \(apt.name)").tag(apt.id)
                        }
                    }
                    Picker("Ay", selection: $selectedMonthIdx) {
                        ForEach(0..<12, id: \.self) { idx in
                            Text("\(MONTHS_TR[idx]) \(dataStore.currentYear)").tag(idx)
                        }
                    }
                    TextField("Tutar (₺)", text: $amountText)
                    DatePicker("Ödeme Tarihi", selection: $paymentDate, displayedComponents: .date)
                }
            }
            .navigationTitle("Hızlı Tahsilat")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("İptal") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Kaydet") {
                        guard selectedAptId != 0 else { return }
                        let amt = AidatFormatters.parseTRNumber(amountText) ?? 0
                        dataStore.updateMonthPayment(
                            aptId: selectedAptId,
                            monthIndex: selectedMonthIdx,
                            amount: amt,
                            date: AidatFormatters.formatDateShortTR(paymentDate)
                        )
                        dataStore.showToast("Tahsilat kaydedildi")
                        dismiss()
                    }
                    .fontWeight(.bold)
                }
            }
            .onAppear {
                selectedAptId = dataStore.activeYearData.apartments.first?.id ?? 0
                let fee = dataStore.activeYearData.monthlyFee
                amountText = fee > 0 ? String(Int64(fee)) : "400"
            }
        }
    }
}

struct MessageComposerSheet: View {
    let apartment: ApartmentItem
    let store: BuildingStore
    let year: Int
    let monthlyFee: Double
    let onCopied: () -> Void

    @Environment(\.dismiss) private var dismiss
    @Environment(\.openURL) private var openURL
    @State private var text: String = ""

    var body: some View {
        NavigationStack {
            VStack(spacing: 12) {
                TextEditor(text: $text)
                    .font(.footnote)
                    .padding(8)
                    .overlay(RoundedRectangle(cornerRadius: 12).stroke(AppColors.cardBorder, lineWidth: 1))
                    .frame(minHeight: 180)

                Button {
                    if let url = PlatformActions.whatsAppURL(apartment.phone, text: text) {
                        openURL(url)
                    }
                } label: {
                    Label("WhatsApp ile Gönder", systemImage: "paperplane.fill")
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 10)
                }
                .buttonStyle(.borderedProminent)
                .tint(AppColors.emerald600)

                Button {
                    if let url = PlatformActions.smsURL(apartment.phone, text: text) {
                        openURL(url)
                    }
                } label: {
                    Label("Normal Mesaj (SMS)", systemImage: "message.fill")
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 10)
                }
                .buttonStyle(.borderedProminent)
                .tint(AppColors.navy900)

                Button {
                    PlatformActions.copyToClipboard(text)
                    onCopied()
                } label: {
                    Label("Metni Kopyala", systemImage: "doc.on.doc")
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 8)
                }
                .buttonStyle(.bordered)
            }
            .padding(16)
            .navigationTitle("Mesaj Gönder")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Kapat") { dismiss() }
                }
            }
            .onAppear {
                text = AidatFormatters.buildResidentMessage(
                    apt: apartment,
                    store: store,
                    year: year,
                    monthlyFee: monthlyFee
                )
            }
        }
    }
}
