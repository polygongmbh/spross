import SwiftUI
import SprossKern

/// The area a new box starts with, queued right after placing: one of the areas the placement leaves
/// (`PlacementLadder.areasAfter`), under the catalog's group titles, or none to take them in order.
struct PlacementAreaPicker: View {
    let pair: PlacementPair
    let throughArea: String?
    let selected: String?
    let onPick: (String?) -> Void

    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            List {
                Section {
                    row(nil) { Text("placement.shelf.inOrder") }
                }
                ForEach(pair.startSections(after: throughArea), id: \.title) { section in
                    Section(section.title) {
                        ForEach(section.areas, id: \.self) { area in
                            row(area) {
                                Text(verbatim: "\(pair.naming.emoji(area: area)) \(pair.naming.title(area: area))")
                            }
                        }
                    }
                }
            }
            .navigationTitle("placement.shelf.pick")
            .navigationBarTitleDisplayMode(.inline)
            .presentationActions(close: BarAction("common.cancel", .close) { dismiss() })
        }
        .tint(Theme.colors.accent)
    }

    private func row<Label: View>(_ area: String?, @ViewBuilder label: () -> Label) -> some View {
        Button {
            onPick(area)
            dismiss()
        } label: {
            HStack {
                label().foregroundStyle(Theme.colors.textPrimary)
                Spacer(minLength: 0)
                if selected == area {
                    Image(systemName: "checkmark").foregroundStyle(Theme.colors.accent)
                }
            }
        }
        .accessibilityAddTraits(selected == area ? .isSelected : [])
    }
}
