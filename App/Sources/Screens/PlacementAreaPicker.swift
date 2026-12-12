import SwiftUI
import SprossKern

/// The areas a new box starts with, queued right after placing in the list's order: any of the areas the placement leaves
/// (`PlacementLadder.areasAfter`), under the catalog's group titles, or none to take them in order.
/// Each tap toggles one; done closes the list.
struct PlacementAreaPicker: View {
    let pair: PlacementPair
    let throughArea: String?
    let selected: Set<String>
    let onToggle: (String?) -> Void

    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            List {
                Section {
                    row(nil, checked: selected.isEmpty) { Text("placement.shelf.inOrder") }
                }
                ForEach(pair.startSections(after: throughArea), id: \.title) { section in
                    Section(section.title) {
                        ForEach(section.areas, id: \.self) { area in
                            row(area, checked: selected.contains(area)) {
                                Text(verbatim: "\(pair.naming.emoji(area: area)) \(pair.naming.title(area: area))")
                            }
                        }
                    }
                }
            }
            .navigationTitle("placement.shelf.pick")
            .navigationBarTitleDisplayMode(.inline)
            .presentationActions(confirm: BarAction("common.done", .done) { dismiss() })
        }
        .tint(Theme.colors.accent)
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
