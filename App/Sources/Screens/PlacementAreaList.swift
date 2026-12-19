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

    private var inOrder: Bool { selected.isDisjoint(with: areas) }

    var body: some View {
        List {
            Section {
                inOrderCard
                    .listRowBackground(Color.clear)
                    .listRowInsets(EdgeInsets())
                    .listRowSeparator(.hidden)
            } header: {
                VStack(alignment: .leading, spacing: Theme.spacing.xs) {
                    if let result {
                        result
                            .font(Theme.typography.subheadline)
                            .foregroundStyle(Theme.colors.textPrimary)
                            .padding(.bottom, Theme.spacing.xs)
                    }
                    Text("placement.shelf.question")
                        .font(Theme.typography.headline)
                        .foregroundStyle(Theme.colors.textPrimary)
                    Text("placement.shelf.subtitle")
                        .font(Theme.typography.subheadline)
                        .foregroundStyle(Theme.colors.textSecondary)
                }
                .textCase(nil)
                .fixedSize(horizontal: false, vertical: true)
                .padding(.bottom, Theme.spacing.sm)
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

    private var inOrderCard: some View {
        Button {
            onToggle(nil)
        } label: {
            HStack(spacing: Theme.spacing.md) {
                Image(systemName: "list.bullet")
                    .font(Theme.typography.headline)
                    .foregroundStyle(inOrder ? Theme.colors.accent : Theme.colors.textSecondary)
                VStack(alignment: .leading, spacing: 2) {
                    Text("placement.shelf.inOrder")
                        .font(Theme.typography.headline)
                        .foregroundStyle(Theme.colors.textPrimary)
                    Text("placement.shelf.inOrder.subtitle")
                        .font(Theme.typography.caption)
                        .foregroundStyle(inOrder ? Theme.colors.accent : Theme.colors.textSecondary)
                }
                Spacer(minLength: 0)
            }
            .padding(.horizontal, Theme.spacing.lg)
            .padding(.vertical, Theme.spacing.md)
            .frame(maxWidth: .infinity, minHeight: 44, alignment: .leading)
            .background(inOrder ? Theme.colors.surfaceTint : Theme.colors.surface,
                        in: RoundedRectangle(cornerRadius: Theme.radius.tile, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: Theme.radius.tile, style: .continuous)
                    .strokeBorder(inOrder ? Theme.colors.accent : Theme.colors.separator,
                                  lineWidth: inOrder ? 2 : 1)
            )
            .contentShape(RoundedRectangle(cornerRadius: Theme.radius.tile, style: .continuous))
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(inOrder ? .isSelected : [])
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
