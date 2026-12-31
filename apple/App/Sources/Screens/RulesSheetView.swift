import SprossKern
import SwiftUI

/// The rules sheet of the language being learned (`catalog/rules/<lang>.json`), read from top to bottom
/// or opened on the one section a card's mark raised. Reading matter: nothing here is asked or graded.
///
/// Kern resolves the reader's wording and parses the markup (`rulesSheet`); this only draws the spans.
struct RulesSheetView: View {
    let sections: [RulesSection]
    /// The section to open at; nil opens at the top.
    var anchor: String?
    /// Brings in the rest of the sheet where `sections` is only a part; nil where it is whole.
    var showAll: (() -> Void)?

    var body: some View {
        ScrollViewReader { scroll in
            ScrollView {
                VStack(alignment: .leading, spacing: Theme.spacing.xl) {
                    ForEach(sections, id: \.id) { section in
                        sectionView(section).id(section.id)
                    }
                    if let showAll {
                        Button("rules.all", action: showAll).buttonStyle(.bordered)
                    }
                }
                .padding(Theme.spacing.xl)
            }
            .onAppear {
                if let anchor { scroll.scrollTo(anchor, anchor: .top) }
            }
        }
        .background(Theme.colors.background.ignoresSafeArea())
    }

    private func sectionView(_ section: RulesSection) -> some View {
        VStack(alignment: .leading, spacing: Theme.spacing.md) {
            Text(verbatim: section.title)
                .font(Theme.typography.title)
                .foregroundStyle(Theme.colors.textPrimary)
                .accessibilityAddTraits(.isHeader)
            ForEach(Array(section.blocks.enumerated()), id: \.offset) { _, block in
                blockView(block)
            }
        }
    }

    @ViewBuilder
    private func blockView(_ block: RulesBlock) -> some View {
        switch onEnum(of: block) {
        case .text(let text):
            Self.text(text.line)
                .font(Theme.typography.body)
                .fixedSize(horizontal: false, vertical: true)
        case .bullets(let bullets):
            VStack(alignment: .leading, spacing: Theme.spacing.sm) {
                ForEach(Array(bullets.items.enumerated()), id: \.offset) { _, item in
                    HStack(alignment: .firstTextBaseline, spacing: Theme.spacing.sm) {
                        Text(verbatim: "•").accessibilityHidden(true)
                        Self.text(item).fixedSize(horizontal: false, vertical: true)
                    }
                    .font(Theme.typography.body)
                }
            }
        case .table(let table):
            Grid(alignment: .leadingFirstTextBaseline, horizontalSpacing: Theme.spacing.lg,
                 verticalSpacing: Theme.spacing.sm) {
                if !table.header.isEmpty {
                    GridRow { cells(table.header).foregroundStyle(Theme.colors.textSecondary) }
                }
                ForEach(Array(table.rows.enumerated()), id: \.offset) { _, row in
                    // why: one row is one VoiceOver stop — a rule and its example belong together.
                    GridRow { cells(row) }
                        .accessibilityElement(children: .combine)
                }
            }
            .font(Theme.typography.body)
            .panelSurface()
        }
    }

    private func cells(_ row: [RulesLine]) -> some View {
        ForEach(Array(row.enumerated()), id: \.offset) { _, cell in
            Self.text(cell).fixedSize(horizontal: false, vertical: true)
        }
    }

    /// A line's spans as one run of text: bold as bold, an article chip in its gender's hue,
    /// set bold so it reads as a mark by its label as well as its color.
    static func text(_ line: RulesLine) -> Text {
        line.spans.reduce(Text(verbatim: "")) { text, span in
            let piece = Text(verbatim: span.text)
            if let gender = span.gender {
                return .concat(text, piece.bold().foregroundStyle(Theme.genderColor(gender)))
            }
            return .concat(text, (span.bold ? piece.bold() : piece).foregroundStyle(Theme.colors.textPrimary))
        }
    }
}

/// The section a link opens, as a sheet's item.
struct RulesAnchor: Identifiable {
    let id: String
}

/// The sheet raised over Home, the Box or the session's card, with its own close, under the sheet's name.
/// Opened from a card's mark it holds that mark's section alone, the whole sheet a tap away.
struct RulesSheetCover: View {
    let title: Text
    let sections: [RulesSection]
    let anchor: String?

    init(title: Text, sections: [RulesSection], anchor: String?) {
        self.title = title
        self.sections = sections
        self.anchor = anchor
    }

    /// The learned language's sheet from the top, or nil where the language has none.
    init?(model: AppModel) {
        guard let target = model.targetLanguage,
              let sections = model.catalog?.rulesSheet(learned: target, reader: model.sourceLanguage) else { return nil }
        self.init(title: Text("rules.title \(LanguageNames.display(target, catalog: model.catalog))"),
                  sections: sections, anchor: nil)
    }

    @Environment(\.dismiss) private var dismiss
    @State private var showsAll = false

    private var linked: [RulesSection]? {
        showsAll ? nil : anchor.map { id in sections.filter { $0.id == id } }
    }

    var body: some View {
        NavigationStack {
            RulesSheetView(sections: linked ?? sections, anchor: anchor,
                           showAll: linked == nil ? nil : { showsAll = true })
                // why: a fresh view scrolls to the anchor, so the section just read stays in place.
                .id(showsAll)
                .navigationTitle(title)
                .navigationBarTitleDisplayMode(.inline)
                .presentationActions(close: BarAction("common.close", .close) { dismiss() }, closeAsIcon: true)
        }
        .tint(Theme.colors.accent)
    }
}
