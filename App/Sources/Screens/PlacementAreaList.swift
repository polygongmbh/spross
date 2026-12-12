import SwiftUI
import SprossKern

/// The areas a new box starts with, queued right after placing in the list's order: any of `areas`
/// (`PlacementFlow.startAreas`), under the catalog's group titles, or none to take them in order,
/// under the line the check ended on (`result`). Each tap toggles one.
struct PlacementAreaList: View {
    let pair: PlacementPair
    let areas: [String]
    let selected: Set<String>
    let result: Text?
    let onToggle: (String?) -> Void

    var body: some View {
        List {
            Section {
                row(nil, checked: selected.isDisjoint(with: areas)) { Text("placement.shelf.inOrder") }
            } header: {
                VStack(alignment: .leading, spacing: Theme.spacing.sm) {
                    if let result {
                        result
                            .font(Theme.typography.subheadline)
                            .foregroundStyle(Theme.colors.textPrimary)
                    }
                    Text("placement.shelf.question")
                        .font(Theme.typography.headline)
                        .foregroundStyle(Theme.colors.textPrimary)
                }
                .textCase(nil)
                .fixedSize(horizontal: false, vertical: true)
            }
            ForEach(pair.startSections(areas: areas), id: \.title) { section in
                Section(section.title) {
                    ForEach(section.areas, id: \.self) { area in
                        row(area, checked: selected.contains(area)) {
                            Text(verbatim: "\(pair.naming.emoji(area: area)) \(pair.naming.title(area: area))")
                        }
                    }
                }
            }
        }
    }

    private func row<Label: View>(_ area: String?, checked: Bool, @ViewBuilder label: () -> Label) -> some View {
        Button {
            onToggle(area)
        } label: {
            HStack {
                label().foregroundStyle(Theme.colors.textPrimary)
                Spacer(minLength: 0)
                if checked {
                    Image(systemName: "checkmark").foregroundStyle(Theme.colors.accent)
                }
            }
        }
        .accessibilityAddTraits(checked ? .isSelected : [])
    }
}
