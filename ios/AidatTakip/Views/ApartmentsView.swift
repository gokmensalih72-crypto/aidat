import SwiftUI

struct ApartmentsView: View {
    @Bindable var dataStore: AidatStore
    @Binding var selectedAptId: Int64?
    let onAddApartment: () -> Void

    @State private var searchText = ""

    private var filtered: [ApartmentItem] {
        let q = searchText.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        guard !q.isEmpty else { return dataStore.activeYearData.apartments }
        return dataStore.activeYearData.apartments.filter {
            $0.name.lowercased().contains(q) || "\($0.no)".contains(q) || $0.phone.contains(q)
        }
    }

    var body: some View {
        ScrollView {
            VStack(spacing: 12) {
                HStack {
                    VStack(alignment: .leading, spacing: 2) {
                        Text("Tüm Daireler (\(dataStore.activeYearData.apartments.count))")
                            .font(.headline.weight(.bold))
                        Text("\(dataStore.currentYear) Yılı")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                    Spacer()
                    Button(action: onAddApartment) {
                        Label("İsim Ekle", systemImage: "plus")
                            .font(.caption.weight(.bold))
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(AppColors.emerald600)
                }

                if !dataStore.activeYearData.apartments.isEmpty {
                    HStack {
                        Image(systemName: "magnifyingglass").foregroundStyle(.secondary)
                        TextField("Daire no veya sakin adı ara...", text: $searchText)
                        if !searchText.isEmpty {
                            Button { searchText = "" } label: {
                                Image(systemName: "xmark.circle.fill").foregroundStyle(.secondary)
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .padding(10)
                    .background(.background)
                    .clipShape(RoundedRectangle(cornerRadius: 12))
                    .overlay(RoundedRectangle(cornerRadius: 12).stroke(AppColors.cardBorder, lineWidth: 1))
                }

                if filtered.isEmpty {
                    ContentUnavailableView {
                        Label("Daire kaydı bulunmuyor", systemImage: "door.left.hand.closed")
                    } description: {
                        Text("Yeni daire ekleyerek aidat takibini başlatın.")
                    } actions: {
                        Button("Daire Ekle", action: onAddApartment)
                            .buttonStyle(.borderedProminent)
                            .tint(AppColors.emerald600)
                    }
                    .padding(.vertical, 24)
                } else {
                    LazyVGrid(columns: [GridItem(.adaptive(minimum: 310), spacing: 12)], spacing: 10) {
                        ForEach(filtered) { apt in
                            Button {
                                selectedAptId = apt.id
                            } label: {
                                ApartmentCardView(
                                    apartment: apt,
                                    monthlyFee: dataStore.activeYearData.monthlyFee,
                                    isSelected: selectedAptId == apt.id
                                )
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }
            }
            .padding(16)
        }
    }
}
