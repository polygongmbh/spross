import SwiftUI
import SprossKern

/// How long the group's fold is given to lay its areas out before the box is asked to
/// scroll to one — just past the 0.2 s the fold itself animates for.
private let FOLD_SETTLE_MS = 220

/// How many times the box asks to be scrolled to the revealed area. See the loop.
private let SCROLL_ATTEMPTS = 6

/// Browse the box: areas with their stats, per-area queue controls, card lists
/// with phase badges, then what the learner wrote themselves
/// (`BoxOwnContentSection`). The magnifier in the bar opens
/// the same box by typing (`BoxSearchView`), which hands an area back here to be
/// revealed; the book beside it opens the learned language's rules sheet.
struct BoxView: View {
    let model: AppModel
    /// The area to open on, when the box was reached by naming one —
    /// a tree in Home's Trees picture.
    /// Revealed once, on appear, exactly as a search hit is.
    var revealArea: String?

    @Environment(\.locale) private var locale
    @State private var expandedGroups: Set<String>
    /// Which areas stand open — lifted out of the sections themselves, because a
    /// search hit has to be able to open the one it landed in.
    @State private var expandedAreas: Set<String> = []
    @State private var searchPresented = false
    @State private var rulesPresented = false
    /// The area the box should bring into view; cleared the moment it has.
    @State private var scrollTarget: String?
    /// The area a search hit named, held until its sheet is actually gone.
    @State private var revealAfterSearch: String?
    /// The area (or own-words) row nearest the top of the visible box, tracked
    /// by SwiftUI itself (`scrollTargetLayout`/`scrollPosition`). A target-language
    /// switch changes every row's height under a fixed pixel offset — this keeps
    /// the same ROW in view instead, which is the shelf the learner actually
    /// scrolled to.
    @State private var scrollPositionID: String?
    /// The area whose words the second pane shows, in a split window.
    @State private var selectedArea: String?
    @Environment(\.windowPanes) private var panes

    init(model: AppModel, revealArea: String? = nil) {
        self.model = model
        self.revealArea = revealArea
        // why: the opening fold reads the box once, at construction (`BoxFold.opening`).
        let opening = model.openingFold(revealArea: revealArea)
        _expandedGroups = State(initialValue: opening.groups)
        _expandedAreas = State(initialValue: opening.areas)
        _selectedArea = State(initialValue: revealArea
            ?? model.areaGroupSections.flatMap(\.areas).first(where: opening.areas.contains))
    }

    private var split: Bool { panes?.split == true }

    var body: some View {
        Group {
            if let panes, panes.split {
                // The areas in one pane, the chosen area's words in the other.
                PaneSplit(panes: panes) {
                    list
                } trailing: {
                    detail
                }
            } else {
                // why: at the measured width, centered, so a tab page still sized for the last window cannot stretch the list past the screen.
                list
                    .frame(width: panes?.single.width)
                    .frame(maxWidth: .infinity, alignment: .center)
            }
        }
        .background(Theme.colors.background.ignoresSafeArea())
        .toolbar {
            if let rules = RulesSheetCover(model: model) {
                ToolbarItem(placement: .topBarTrailing) {
                    Button {
                        rulesPresented = true
                    } label: {
                        Image(systemName: "book")
                    }
                    .accessibilityLabel(rules.title)
                }
            }
            ToolbarItem(placement: .topBarTrailing) {
                Button {
                    searchPresented = true
                } label: {
                    Image(systemName: "magnifyingglass")
                }
                .accessibilityLabel("box.search.button")
            }
        }
        .pageTitle(Text("box.title"))
        // why: the reveal waits for the sheet to be GONE. Unfolding behind it is
        // harmless, but the scroll is not: the row it names is a lazy one that the
        // covered box has not laid out, so the proxy finds nothing and the box stays
        // where it was — the area opened and the learner never saw it.
        .paneSheet(isPresented: $searchPresented, onDismiss: revealWhatSearchNamed) {
            BoxSearchView(model: model, reveal: { revealAfterSearch = $0 })
        }
        .paneSheet(isPresented: $rulesPresented) {
            RulesSheetCover(model: model)
                .environment(\.locale, locale)
        }
    }

    /// The chosen area, opened on its words.
    @ViewBuilder
    private var detail: some View {
        let area = selectedArea ?? model.areaGroupSections.first?.areas.first
        ScrollView {
            if let area {
                BoxAreaSection(model: model, area: area, expanded: .constant(true))
                    .padding([.horizontal, .bottom], Theme.spacing.xl)
                    .padding(.top, Theme.spacing.sm)
            }
        }
    }

    private var list: some View {
        ScrollViewReader { proxy in
            ScrollView {
                LazyVStack(alignment: .leading, spacing: Theme.spacing.xl) {
                    header
                    // Areas grouped under their areas.json groups, manifest order.
                    ForEach(model.areaGroupSections, id: \.id) { group in
                        VStack(alignment: .leading, spacing: Theme.spacing.lg) {
                            groupHeader(group)
                            if expandedGroups.contains(group.id) {
                                ForEach(group.areas, id: \.self) { area in
                                    BoxAreaSection(model: model, area: area,
                                                   expanded: fold(of: area), showsCards: !split)
                                        .id(area)
                                }
                            }
                        }
                    }
                    // why: no manifest group owns what the learner wrote, and none
                    // should — it stands on its own, after everything the catalog
                    // brought, and unlike a shelf it is always there.
                    BoxOwnContentSection(model: model)
                        .id(model.ownArea)
                    if !settlingIn {
                        PlacementAdjustRow(model: model, early: false)
                    }
                }
                .padding([.horizontal, .bottom], Theme.spacing.xl)
                .padding(.top, Theme.spacing.sm)
                .scrollTargetLayout()
            }
            .scrollPosition(id: $scrollPositionID)
            // why: revealing an area is two moves — open it, then bring it up to
            // the thumb; the second one needs the proxy the scroll view owns.
            // The scroll waits for the FOLD, not just a turn: the row it names is a
            // lazy one inside the group that just opened, and asked for before that
            // insertion has laid out, the proxy finds nothing and the box stays put.
            .onChange(of: scrollTarget) { _, area in
                guard let area else { return }
                scrollTarget = nil
                Task { @MainActor in
                    // why: one ask is not enough. The list is lazy, so a row three
                    // screens down is not laid out for the proxy to find; each ask
                    // realizes the rows it passes, and the next one reaches further.
                    for _ in 0..<SCROLL_ATTEMPTS {
                        try? await Task.sleep(for: .milliseconds(FOLD_SETTLE_MS))
                        withAnimation(.easeInOut(duration: 0.25)) {
                            proxy.scrollTo(area, anchor: .top)
                        }
                    }
                }
            }
            // why: the fold is already set by init — this only brings the named
            // area up to the thumb, and only on the first appearance.
            .onAppear {
                if let revealArea, scrollTarget == nil { scrollTarget = revealArea }
            }
            // why: the tab keeps this screen alive, so a tree tapped after the box has
            // once stood open reaches a view whose `init` will not run again. The area
            // it names gets the unfold a search hit gets.
            .onChange(of: revealArea) { _, area in
                if let area { reveal(area: area) }
            }
        }
    }

    private func revealWhatSearchNamed() {
        guard let area = revealAfterSearch else { return }
        revealAfterSearch = nil
        reveal(area: area)
    }

    /// One area's fold, held by the screen so both the header and a search hit
    /// can move it.
    /// In a split window an area opens by being chosen, its words standing in the other pane.
    private func fold(of area: String) -> Binding<Bool> {
        if split {
            return Binding(get: { selectedArea == area },
                           set: { if $0 { selectedArea = area } })
        }
        return Binding(
            get: { expandedAreas.contains(area) },
            set: { open in
                if open { expandedAreas.insert(area) } else { expandedAreas.remove(area) }
            }
        )
    }

    /// A search hit names the area it lives in: the fold moves to it (`BoxFold.revealing`),
    /// and the box scrolls it into reach.
    private func reveal(area: String) {
        let fold = BoxFold(groups: expandedGroups, areas: expandedAreas)
            .revealing(area: area, sections: model.areaGroupSections)
        withAnimation(.easeInOut(duration: 0.2)) {
            expandedGroups = fold.groups
            expandedAreas = fold.areas
        }
        selectedArea = area
        scrollTarget = area
    }

    /// Foldable group row — a hairline rule and no card of its own, so the
    /// area cards below it stay the heaviest thing on the screen.
    private func groupHeader(_ group: AreaGroupSection) -> some View {
        let open = expandedGroups.contains(group.id)
        return VStack(alignment: .leading, spacing: Theme.spacing.xs) {
            Button {
                withAnimation(.easeInOut(duration: 0.2)) {
                    if open { expandedGroups.remove(group.id) } else { expandedGroups.insert(group.id) }
                }
            } label: {
                HStack(spacing: Theme.spacing.sm) {
                    FoldChevron(open: open)
                    Text(group.title)
                        .font(Theme.typography.headline)
                        .lineLimit(1)
                    Spacer(minLength: Theme.spacing.sm)
                    // why: folded shut, these emojis hint at what is inside.
                    Text(model.groupEmojis(group))
                        .font(Theme.typography.subheadline)
                        .lineLimit(1)
                        .accessibilityHidden(true)
                }
                .foregroundStyle(Theme.colors.textSecondary)
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            Divider().overlay(Theme.colors.separator)
        }
    }

    private var header: some View {
        VStack(alignment: .leading, spacing: Theme.spacing.xs) {
            subtitle
                .font(Theme.typography.subheadline)
                .foregroundStyle(Theme.colors.textSecondary)
            // why: same disclosure as the number/country reference tables — said
            // once for the page rather than as a glyph competing with every row.
            if anyWordCanBeHeard {
                ReferenceTapHint(textKey: "box.tapToHear")
            }
            if settlingIn {
                PlacementAdjustRow(model: model, early: true)
                    .padding(.top, Theme.spacing.md)
            }
        }
    }

    /// The level row stands on top while this holds, and ends the page after.
    private var settlingIn: Bool { model.stats?.settlingIn ?? false }

    private var subtitle: Text {
        let active = model.stats?.activeCards ?? 0
        let total = model.cardTotal
        return Text("box.subtitle \(active.counted(locale)) \(total.counted(locale))")
    }

    /// Whether the hint is worth showing at all — a box whose language has
    /// neither a recording nor a device voice for a single word must not
    /// promise a tap that would do nothing everywhere.
    private var anyWordCanBeHeard: Bool { model.anyWordAudible }
}
