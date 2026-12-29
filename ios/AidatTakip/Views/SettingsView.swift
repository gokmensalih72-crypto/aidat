import SwiftUI

struct SettingsView: View {
    @Bindable var dataStore: AidatStore
    let onDownloadResidentTemplate: () -> Void
    let onImportResidentsCsv: () -> Void
    let onExportMonthlyPdf: (Int, Int) -> Void
    let onExportAnnualPdf: (Int) -> Void
    let onExportDuesCsv: () -> Void
    let onExportJson: () -> Void
    let onImportJson: () -> Void

    @Environment(\.openURL) private var openURL
    @State private var aptName = ""
    @State private var aptLocation = ""
    @State private var monthlyFeeText = ""
    @State private var pdfMonthIdx = 0
    @State private var pdfMonthlyYear = 2026
    @State private var pdfAnnualYear = 2026
    @State private var showResetAlert = false
    @State private var filledExpanded = false
    @State private var emptyExpanded = false

    var body: some View {
        let apts = dataStore.activeYearData.apartments
        let filledResidents = apts.filter { AidatFormatters.isResidentFilled($0) }
        let unfilledResidents = apts.filter { !AidatFormatters.isResidentFilled($0) }

        ScrollView {
            VStack(spacing: 14) {
                // Residents card
                sectionCard(title: "Sakinler ve Telefonlar", subtitle: "Sütunlar: Daire No, Ad Soyad, Telefon") {
                    HStack(spacing: 10) {
                        Button(action: onDownloadResidentTemplate) {
                            Label("Şablon (CSV)", systemImage: "arrow.down.doc")
                                .frame(maxWidth: .infinity)
                        }
                        .buttonStyle(.bordered)

                        Button(action: onImportResidentsCsv) {
                            Label("CSV Yükle", systemImage: "arrow.up.doc")
                                .frame(maxWidth: .infinity)
                        }
                        .buttonStyle(.borderedProminent)
                        .tint(AppColors.emerald600)
                    }

                    if !filledResidents.isEmpty {
                        DisclosureGroup("Sakin Listesi (\(filledResidents.count))", isExpanded: $filledExpanded) {
                            VStack(spacing: 8) {
                                ForEach(filledResidents) { apt in
                                    ResidentPhoneRow(apartment: apt, onSavePhone: { phone in
                                        dataStore.updateResidentPhone(aptNo: apt.no, rawPhone: phone)
                                    }, onCall: { phone in
                                        if let url = PlatformActions.phoneURL(phone) { openURL(url) }
                                    })
                                }
                            }
                            .padding(.top, 8)
                        }
                        .font(.caption.weight(.bold))
                    }

                    if !unfilledResidents.isEmpty {
                        DisclosureGroup("Bilgisi Girilmemiş Daireler (\(unfilledResidents.count))", isExpanded: $emptyExpanded) {
                            VStack(spacing: 8) {
                                ForEach(unfilledResidents) { apt in
                                    ResidentPhoneRow(apartment: apt, onSavePhone: { phone in
                                        dataStore.updateResidentPhone(aptNo: apt.no, rawPhone: phone)
                                    }, onCall: { phone in
                                        if let url = PlatformActions.phoneURL(phone) { openURL(url) }
                                    })
                                }
                            }
                            .padding(.top, 8)
                        }
                        .font(.caption.weight(.bold))
                    }
                }

                // Building & Monthly Fee
                LazyVGrid(columns: [GridItem(.adaptive(minimum: 320), spacing: 14)], spacing: 14) {
                    sectionCard(title: "Apartman Adı ve Konum", subtitle: "Başlıkta ve PDF raporlarında görünür") {
                        TextField("Apartman Adı", text: $aptName).textFieldStyle(.roundedBorder)
                        TextField("Konum", text: $aptLocation).textFieldStyle(.roundedBorder)
                        Button("Kaydet") {
                            dataStore.updateBuildingInfo(name: aptName, location: aptLocation)
                        }
                        .buttonStyle(.borderedProminent)
                        .tint(AppColors.emerald600)
                        .frame(maxWidth: .infinity, alignment: .trailing)
                    }

                    sectionCard(title: "Aylık Aidat Tutarı", subtitle: "\(dataStore.currentYear) yılı için aylık aidat") {
                        HStack {
                            TextField("Tutar (₺)", text: $monthlyFeeText)
                                .textFieldStyle(.roundedBorder)
                            Button("Kaydet") {
                                let val = AidatFormatters.parseTRNumber(monthlyFeeText) ?? -1
                                dataStore.updateMonthlyFee(val)
                            }
                            .buttonStyle(.borderedProminent)
                            .tint(AppColors.emerald600)
                        }
                    }
                }

                // PDF & Backup
                LazyVGrid(columns: [GridItem(.adaptive(minimum: 320), spacing: 14)], spacing: 14) {
                    sectionCard(title: "PDF Gelir & Gider Raporu", subtitle: "Aylık veya yıllık toplu A4 PDF raporu") {
                        HStack {
                            Picker("Ay", selection: $pdfMonthIdx) {
                                ForEach(0..<12, id: \.self) { Text(MONTHS_TR[$0]).tag($0) }
                            }
                            .labelsHidden()
                            Picker("Yıl", selection: $pdfMonthlyYear) {
                                ForEach(dataStore.availableYears, id: \.self) { Text("\($0)").tag($0) }
                            }
                            .labelsHidden()
                        }
                        Button {
                            onExportMonthlyPdf(pdfMonthlyYear, pdfMonthIdx)
                        } label: {
                            Label("\(MONTHS_TR[pdfMonthIdx]) \(pdfMonthlyYear) Aylık PDF", systemImage: "doc.richtext")
                                .frame(maxWidth: .infinity)
                        }
                        .buttonStyle(.borderedProminent)
                        .tint(AppColors.rose600)

                        Divider()

                        HStack {
                            Picker("Yıllık Yıl", selection: $pdfAnnualYear) {
                                ForEach(dataStore.availableYears, id: \.self) { Text("\($0)").tag($0) }
                            }
                            .labelsHidden()
                            Button {
                                onExportAnnualPdf(pdfAnnualYear)
                            } label: {
                                Label("Yıllık Toplu PDF", systemImage: "arrow.down.doc.fill")
                                    .frame(maxWidth: .infinity)
                            }
                            .buttonStyle(.borderedProminent)
                            .tint(AppColors.navy900)
                        }
                    }

                    sectionCard(title: "CSV & JSON Yedekleme", subtitle: "Android ve Web sürümüyle tam uyumlu") {
                        Button(action: onExportDuesCsv) {
                            Label("\(dataStore.currentYear) Aidat CSV Tablosu İndir", systemImage: "tablecells")
                                .frame(maxWidth: .infinity)
                        }
                        .buttonStyle(.borderedProminent)
                        .tint(AppColors.emerald600)

                        Button(action: onExportJson) {
                            Label("JSON Yedeği İndir", systemImage: "externaldrive.badge.plus")
                                .frame(maxWidth: .infinity)
                        }
                        .buttonStyle(.borderedProminent)
                        .tint(AppColors.navy900)

                        Button(action: onImportJson) {
                            Label("Yedekten Geri Yükle (JSON)", systemImage: "arrow.up.doc")
                                .frame(maxWidth: .infinity)
                        }
                        .buttonStyle(.bordered)
                    }
                }

                // Reset Card
                VStack(alignment: .leading, spacing: 8) {
                    Text("SIFIRLA").font(.caption.weight(.bold)).foregroundStyle(AppColors.rose600)
                    Text("Tüm daireleri, ödemeleri, giderleri ve ek gelirleri siler; rakamlar 0 olur. Önce JSON yedeği alın.")
                        .font(.caption)
                        .foregroundStyle(AppColors.rose600)
                    Button(role: .destructive) {
                        showResetAlert = true
                    } label: {
                        Label("Verileri Sıfırla", systemImage: "trash")
                    }
                    .buttonStyle(.bordered)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(16)
                .background(AppColors.rose50)
                .clipShape(RoundedRectangle(cornerRadius: 20))
                .overlay(RoundedRectangle(cornerRadius: 20).stroke(AppColors.rose600.opacity(0.25), lineWidth: 1))
            }
            .padding(16)
        }
        .onAppear { syncFields() }
        .onChange(of: dataStore.currentYear) { _, _ in syncFields() }
        .alert("Tüm Verileri Sıfırla", isPresented: $showResetAlert) {
            Button("İptal", role: .cancel) {}
            Button("Evet, Sıfırla", role: .destructive) { dataStore.resetAllData() }
        } message: {
            Text("Tüm veriler silinecek. Devam etmek istiyor musunuz?")
        }
    }

    private func syncFields() {
        aptName = dataStore.store.apartmentName
        aptLocation = dataStore.store.location
        let fee = dataStore.activeYearData.monthlyFee
        monthlyFeeText = fee == 0 ? "0" : (fee.truncatingRemainder(dividingBy: 1) == 0 ? "\(Int64(fee))" : "\(fee)")
        pdfMonthlyYear = dataStore.currentYear
        pdfAnnualYear = dataStore.currentYear
    }

    private func sectionCard<Content: View>(title: String, subtitle: String, @ViewBuilder content: () -> Content) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(title).font(.subheadline.weight(.bold))
            Text(subtitle).font(.caption).foregroundStyle(.secondary)
            content()
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(16)
        .background(.background)
        .clipShape(RoundedRectangle(cornerRadius: 20))
        .overlay(RoundedRectangle(cornerRadius: 20).stroke(AppColors.cardBorder, lineWidth: 1))
    }
}

private struct ResidentPhoneRow: View {
    let apartment: ApartmentItem
    let onSavePhone: (String) -> Void
    let onCall: (String) -> Void
    @State private var phoneDraft = ""

    var body: some View {
        HStack(spacing: 8) {
            Text("\(apartment.no). \(apartment.name)")
                .font(.caption.weight(.semibold))
                .lineLimit(1)
                .frame(maxWidth: .infinity, alignment: .leading)

            TextField("05xx...", text: $phoneDraft)
                .textFieldStyle(.roundedBorder)
                .frame(width: 120)
                .onSubmit { onSavePhone(phoneDraft) }

            Button {
                onSavePhone(phoneDraft)
            } label: {
                Image(systemName: "checkmark.circle.fill")
                    .foregroundStyle(AppColors.emerald600)
            }
            .buttonStyle(.plain)

            if !apartment.phone.isEmpty {
                Button {
                    onCall(apartment.phone)
                } label: {
                    Image(systemName: "phone.fill")
                        .foregroundStyle(AppColors.emerald600)
                }
                .buttonStyle(.plain)
            }
        }
        .onAppear { phoneDraft = apartment.phone }
    }
}
