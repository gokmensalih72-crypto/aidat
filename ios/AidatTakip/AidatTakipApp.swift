import SwiftUI
import UniformTypeIdentifiers

@main
struct AidatTakipApp: App {
    @State private var dataStore = AidatStore()

    var body: some Scene {
        WindowGroup {
            RootShellView(dataStore: dataStore)
        }
        #if os(macOS)
        .defaultSize(width: 1100, height: 760)
        #endif
    }
}

private enum ImportKind {
    case residentsCsv
    case bankCsv
    case jsonBackup
}

struct RootShellView: View {
    @Bindable var dataStore: AidatStore
    #if os(iOS)
    @Environment(\.horizontalSizeClass) private var sizeClass
    #endif

    @State private var selectedTab: AppTab = .overview
    @State private var selectedAptId: Int64? = nil
    @State private var showAddAptSheet = false
    @State private var showAddYearSheet = false
    @State private var showQuickPaySheet = false

    // File Importer / Exporter state
    @State private var activeImportKind: ImportKind? = nil
    @State private var showFileImporter = false

    @State private var exportDocument: BinaryExportDocument? = nil
    @State private var exportContentType: UTType = .data
    @State private var exportFilename: String = "rapor"
    @State private var showFileExporter = false

    private var useSidebarLayout: Bool {
        #if os(macOS)
        return true
        #else
        return sizeClass == .regular
        #endif
    }

    var body: some View {
        ZStack(alignment: .top) {
            Group {
                if useSidebarLayout {
                    NavigationSplitView {
                        List(AppTab.allCases, selection: Binding(
                            get: { selectedTab as AppTab? },
                            set: { if let t = $0 { selectedTab = t } }
                        )) { tab in
                            Label(tab.rawValue, systemImage: tab.systemImage)
                                .tag(tab)
                        }
                        .navigationTitle("Aidat Takip")
                    } detail: {
                        mainContentWithHeader
                    }
                } else {
                    TabView(selection: $selectedTab) {
                        ForEach(AppTab.allCases) { tab in
                            mainContentWithHeader
                                .tabItem {
                                    Label(tab.rawValue, systemImage: tab.systemImage)
                                }
                                .tag(tab)
                        }
                    }
                    .tint(AppColors.emerald600)
                }
            }

            if let toast = dataStore.toastMessage {
                Text(toast)
                    .font(.caption.weight(.bold))
                    .foregroundStyle(.white)
                    .padding(.horizontal, 16)
                    .padding(.vertical, 10)
                    .background(AppColors.navy900)
                    .clipShape(Capsule())
                    .shadow(radius: 6)
                    .padding(.top, 12)
                    .transition(.move(edge: .top).combined(with: .opacity))
                    .task(id: toast) {
                        try? await Task.sleep(for: .seconds(2.4))
                        if dataStore.toastMessage == toast {
                            withAnimation { dataStore.toastMessage = nil }
                        }
                    }
            }
        }
        .sheet(isPresented: Binding(
            get: { selectedAptId != nil },
            set: { if !$0 { selectedAptId = nil } }
        )) {
            if let aptId = selectedAptId {
                ApartmentDetailView(dataStore: dataStore, apartmentId: aptId) {
                    selectedAptId = nil
                }
                #if os(macOS)
                .frame(minWidth: 520, minHeight: 620)
                #endif
            }
        }
        .sheet(isPresented: $showAddAptSheet) {
            AddApartmentSheet(dataStore: dataStore)
        }
        .sheet(isPresented: $showAddYearSheet) {
            AddYearSheet(dataStore: dataStore)
        }
        .sheet(isPresented: $showQuickPaySheet) {
            QuickPaySheet(dataStore: dataStore)
        }
        .fileImporter(
            isPresented: $showFileImporter,
            allowedContentTypes: activeImportKind == .jsonBackup ? [.json, .plainText] : [.commaSeparatedText, .plainText, .data]
        ) { result in
            guard let kind = activeImportKind else { return }
            activeImportKind = nil
            switch result {
            case .success(let url):
                let accessed = url.startAccessingSecurityScopedResource()
                defer { if accessed { url.stopAccessingSecurityScopedResource() } }
                guard let data = try? Data(contentsOf: url) else {
                    dataStore.showToast("Dosya okunamadı")
                    return
                }
                switch kind {
                case .residentsCsv: dataStore.importResidentsCsv(data)
                case .bankCsv: dataStore.importBankCsv(data)
                case .jsonBackup: dataStore.importJsonData(data)
                }
            case .failure:
                dataStore.showToast("Dosya seçimi iptal edildi")
            }
        }
        .fileExporter(
            isPresented: $showFileExporter,
            document: exportDocument,
            contentType: exportContentType,
            defaultFilename: exportFilename
        ) { result in
            if case .success = result {
                dataStore.showToast("Dosya kaydedildi")
            }
        }
    }

    private var mainContentWithHeader: some View {
        VStack(spacing: 0) {
            topHeaderBar
            Group {
                switch selectedTab {
                case .overview:
                    OverviewView(
                        dataStore: dataStore,
                        onSelectApartment: { selectedAptId = $0 },
                        onNavigateExpenses: { selectedTab = .expenses },
                        onNavigateSettings: { selectedTab = .settings },
                        onAddApartment: { showAddAptSheet = true }
                    )
                case .apartments:
                    ApartmentsView(
                        dataStore: dataStore,
                        selectedAptId: $selectedAptId,
                        onAddApartment: { showAddAptSheet = true }
                    )
                case .expenses:
                    ExpensesView(
                        dataStore: dataStore,
                        onImportBankCsv: {
                            activeImportKind = .bankCsv
                            showFileImporter = true
                        },
                        onExportExpensesCsv: {
                            let yData = dataStore.activeYearData
                            guard !yData.expenses.isEmpty || !yData.extraIncomes.isEmpty else {
                                dataStore.showToast("İndirilecek gider veya gelir kaydı yok")
                                return
                            }
                            let base = AidatFormatters.sanitizeFileName(dataStore.store.apartmentName)
                            triggerExport(
                                data: CsvTools.buildExpensesCsv(yData),
                                type: .commaSeparatedText,
                                filename: "\(base)_Gider_Gelir_\(dataStore.currentYear).csv"
                            )
                        }
                    )
                case .settings:
                    SettingsView(
                        dataStore: dataStore,
                        onDownloadResidentTemplate: {
                            triggerExport(
                                data: CsvTools.buildResidentTemplateCsv(dataStore.activeYearData.apartments),
                                type: .commaSeparatedText,
                                filename: "sakin_listesi.csv"
                            )
                        },
                        onImportResidentsCsv: {
                            activeImportKind = .residentsCsv
                            showFileImporter = true
                        },
                        onExportMonthlyPdf: { year, monthIdx in
                            let base = AidatFormatters.sanitizeFileName(dataStore.store.apartmentName)
                            let data = PdfReportBuilder.buildPdfData(store: dataStore.store, year: year, isMonthly: true, monthIndex: monthIdx)
                            triggerExport(data: data, type: .pdf, filename: "\(base)_\(year)_\(MONTHS_TR[monthIdx])_Rapor.pdf")
                        },
                        onExportAnnualPdf: { year in
                            let base = AidatFormatters.sanitizeFileName(dataStore.store.apartmentName)
                            let data = PdfReportBuilder.buildPdfData(store: dataStore.store, year: year, isMonthly: false, monthIndex: -1)
                            triggerExport(data: data, type: .pdf, filename: "\(base)_\(year)_Yillik_Toplu_Rapor.pdf")
                        },
                        onExportDuesCsv: {
                            let base = AidatFormatters.sanitizeFileName(dataStore.store.apartmentName)
                            triggerExport(
                                data: CsvTools.buildAnnualDuesCsv(dataStore.activeYearData),
                                type: .commaSeparatedText,
                                filename: "\(base)_\(dataStore.currentYear)_Aidat.csv"
                            )
                        },
                        onExportJson: {
                            let base = AidatFormatters.sanitizeFileName(dataStore.store.apartmentName)
                            triggerExport(
                                data: dataStore.exportJsonData(),
                                type: .json,
                                filename: "\(base)_Yedek.json"
                            )
                        },
                        onImportJson: {
                            activeImportKind = .jsonBackup
                            showFileImporter = true
                        }
                    )
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(AppColors.pageBg)
        }
    }

    private var topHeaderBar: some View {
        VStack(spacing: 10) {
            HStack(spacing: 12) {
                Image(systemName: "building.2.fill")
                    .font(.title3)
                    .foregroundStyle(AppColors.emerald400)
                    .frame(width: 40, height: 40)
                    .background(AppColors.emerald500.opacity(0.2))
                    .clipShape(RoundedRectangle(cornerRadius: 12))

                VStack(alignment: .leading, spacing: 2) {
                    Text(dataStore.store.apartmentName)
                        .font(.headline.weight(.bold))
                        .foregroundStyle(.white)
                        .lineLimit(1)
                    Label("\(dataStore.store.location) • \(dataStore.currentYear)", systemImage: "mappin.and.ellipse")
                        .font(.caption)
                        .foregroundStyle(Color.white.opacity(0.75))
                        .lineLimit(1)
                }

                Spacer()

                if !dataStore.activeYearData.apartments.isEmpty {
                    Button {
                        showQuickPaySheet = true
                    } label: {
                        Label("Tahsilat", systemImage: "turkishlirasign.circle.fill")
                            .font(.caption.weight(.bold))
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(AppColors.emerald600)
                }
            }

            HStack(spacing: 8) {
                Picker("Yıl", selection: Binding(
                    get: { dataStore.currentYear },
                    set: { dataStore.switchYear($0) }
                )) {
                    ForEach(dataStore.availableYears, id: \.self) { year in
                        Text("\(year) Yılı").tag(year)
                    }
                }
                .labelsHidden()
                .tint(.white)
                .padding(.horizontal, 10)
                .padding(.vertical, 6)
                .background(Color.white.opacity(0.1))
                .clipShape(RoundedRectangle(cornerRadius: 10))

                Spacer()

                Button {
                    showAddYearSheet = true
                } label: {
                    Label("Yeni Yıl", systemImage: "plus")
                        .font(.caption.weight(.bold))
                }
                .buttonStyle(.bordered)
                .tint(AppColors.emerald400)
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 14)
        .background(
            LinearGradient(colors: [AppColors.navy900, AppColors.navy800], startPoint: .topLeading, endPoint: .bottomTrailing)
        )
    }

    private func triggerExport(data: Data, type: UTType, filename: String) {
        exportDocument = BinaryExportDocument(data: data)
        exportContentType = type
        exportFilename = filename
        showFileExporter = true
    }
}
