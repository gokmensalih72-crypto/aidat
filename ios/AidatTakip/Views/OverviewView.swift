import SwiftUI

struct OverviewView: View {
    @Bindable var dataStore: AidatStore
    let onSelectApartment: (Int64) -> Void
    let onNavigateExpenses: () -> Void
    let onNavigateSettings: () -> Void
    let onAddApartment: () -> Void

    @State private var filter: OverviewFilter = .all

    private var filteredApartments: [ApartmentItem] {
        let fee = dataStore.activeYearData.monthlyFee
        return dataStore.activeYearData.apartments.filter { apt in
            let s = AidatFormatters.computeAptStats(apt, monthlyFee: fee)
            switch filter {
            case .all: return true
            case .paid: return !apt.exempt && s.paid > 0
            case .pending: return !apt.exempt && s.remaining > 0
            case .full: return !apt.exempt && s.remaining == 0 && fee > 0
            }
        }
    }

    var body: some View {
        let stats = dataStore.globalStats
        let fee = dataStore.activeYearData.monthlyFee

        ScrollView {
            VStack(spacing: 14) {
                // Hero Financial Summary Card
                VStack(alignment: .leading, spacing: 14) {
                    HStack {
                        Text("\(dataStore.currentYear) TAHSİLAT DURUMU")
                            .font(.caption.weight(.bold))
                            .foregroundStyle(.secondary)
                        Spacer()
                        Text("%\(formatPercent(stats.percent)) Tamamlandı")
                            .font(.caption.weight(.bold))
                            .padding(.horizontal, 10)
                            .padding(.vertical, 4)
                            .background(AppColors.emerald50)
                            .foregroundStyle(AppColors.emerald600)
                            .clipShape(Capsule())
                    }

                    HStack(alignment: .firstTextBaseline) {
                        Text(AidatFormatters.formatTL(stats.totalPaid))
                            .font(.largeTitle.weight(.heavy))
                        Spacer()
                        Button(action: onNavigateSettings) {
                            Label("Aylık: \(AidatFormatters.formatTL(fee))", systemImage: "pencil")
                                .font(.caption.weight(.semibold))
                        }
                        .buttonStyle(.bordered)
                    }

                    GeometryReader { geo in
                        ZStack(alignment: .leading) {
                            Capsule().fill(Color.gray.opacity(0.15)).frame(height: 10)
                            Capsule()
                                .fill(LinearGradient(colors: [AppColors.emerald500, AppColors.teal600], startPoint: .leading, endPoint: .trailing))
                                .frame(width: max(0, geo.size.width * min(1, max(0, stats.percent / 100))), height: 10)
                        }
                    }
                    .frame(height: 10)

                    LazyVGrid(columns: [GridItem(.adaptive(minimum: 140), spacing: 10)], spacing: 10) {
                        kpiBox(title: "Kalan Alacak", value: AidatFormatters.formatTL(stats.totalRemaining), icon: "clock.fill", bg: AppColors.rose50, fg: AppColors.rose600)
                        kpiBox(title: "Yıllık Hedef", value: AidatFormatters.formatTL(stats.totalTarget), icon: "target", bg: Color.gray.opacity(0.1), fg: AppColors.navy900)
                        Button(action: onNavigateExpenses) {
                            kpiBox(title: "Toplam Gider", value: AidatFormatters.formatTL(stats.totalExpenses), icon: "doc.text.fill", bg: AppColors.amber50, fg: AppColors.amber600)
                        }
                        .buttonStyle(.plain)
                        kpiBox(title: "Net Kasa", value: AidatFormatters.formatTL(stats.netBalance), icon: "wallet.pass.fill", bg: AppColors.emerald50, fg: stats.netBalance < 0 ? AppColors.rose600 : AppColors.emerald600)
                    }

                    if stats.totalExtraIncome > 0 {
                        Button(action: onNavigateExpenses) {
                            HStack {
                                Label("Ek Gelirler (Olağan Dışı Toplanan)", systemImage: "plus.circle.fill")
                                    .font(.caption.weight(.semibold))
                                Spacer()
                                Text("+\(AidatFormatters.formatTL(stats.totalExtraIncome))")
                                    .font(.subheadline.weight(.heavy))
                            }
                            .foregroundStyle(AppColors.teal600)
                            .padding(12)
                            .background(AppColors.teal50)
                            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(18)
                .background(.background)
                .clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
                .overlay(RoundedRectangle(cornerRadius: 24).stroke(AppColors.cardBorder, lineWidth: 1))

                // Filter Pills
                LazyVGrid(columns: [GridItem(.adaptive(minimum: 135), spacing: 8)], spacing: 8) {
                    filterChip(.all, "Tümü (\(dataStore.activeYearData.apartments.count))")
                    filterChip(.pending, "Bekleyen (\(stats.pendingCount))")
                    filterChip(.full, "Tamamlandı (\(stats.fullyPaidCount))")
                    filterChip(.paid, "Ödeyen (\(stats.paidAnyCount)/\(stats.activeCount))")
                }

                // Apartment Grid
                if filteredApartments.isEmpty {
                    ContentUnavailableView {
                        Label(
                            dataStore.activeYearData.apartments.isEmpty ? "Henüz daire kaydı yok" : "Bu filtreye uygun daire yok",
                            systemImage: "building.2"
                        )
                    } description: {
                        Text(dataStore.activeYearData.apartments.isEmpty ? "İlk daireyi ekleyerek aidat takibine başlayın." : "Tüm daireler için 'Tümü' filtresini seçin.")
                    } actions: {
                        if dataStore.activeYearData.apartments.isEmpty {
                            Button("İlk Daireyi Ekle", action: onAddApartment)
                                .buttonStyle(.borderedProminent)
                                .tint(AppColors.emerald600)
                        }
                    }
                    .padding(.vertical, 24)
                } else {
                    LazyVGrid(columns: [GridItem(.adaptive(minimum: 310), spacing: 12)], spacing: 10) {
                        ForEach(filteredApartments) { apt in
                            Button {
                                onSelectApartment(apt.id)
                            } label: {
                                ApartmentCardView(apartment: apt, monthlyFee: fee)
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }
            }
            .padding(16)
        }
    }

    private func kpiBox(title: String, value: String, icon: String, bg: Color, fg: Color) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Label(title, systemImage: icon)
                .font(.caption2.weight(.semibold))
                .foregroundStyle(fg)
                .lineLimit(1)
            Text(value)
                .font(.headline.weight(.heavy))
                .foregroundStyle(fg)
                .lineLimit(1)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(12)
        .background(bg)
        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
    }

    private func filterChip(_ target: OverviewFilter, _ label: String) -> some View {
        let selected = filter == target
        return Button {
            filter = target
        } label: {
            Text(label)
                .font(.caption.weight(.semibold))
                .frame(maxWidth: .infinity)
                .padding(.vertical, 10)
                .background(selected ? AppColors.indigo600 : Color.clear)
                .background(.background)
                .foregroundStyle(selected ? .white : .primary)
                .clipShape(Capsule())
                .overlay(Capsule().stroke(selected ? AppColors.indigo600 : AppColors.cardBorder, lineWidth: 1))
        }
        .buttonStyle(.plain)
    }

    private func formatPercent(_ pct: Double) -> String {
        pct.truncatingRemainder(dividingBy: 1) == 0 ? "\(Int(pct))" : String(format: "%.1f", pct)
    }
}
