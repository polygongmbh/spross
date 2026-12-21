import SwiftUI
import SprossKern

/// Tiny first-launch sheet: pick the language you already speak (source)
/// and the one you want to learn (target), and — if you like — say what to be called.
/// Coverage-driven: sources are languages with at least one learnable
/// target; targets come from `Catalog.availableTargets` (≥ 50 concepts).
/// Chrome speaks the language being picked: the device language greets first
/// (it seeds the source pick), and every later tap re-renders in that pick —
/// English for a source we have no chrome for yet.
/// Neither side hides the other's pick: choosing it swaps the selections.
///
/// Both lists stand open as compact grids of tiles: a tile is one line, so the two
/// questions share the page with the name field without scrolling at default text size,
/// and the pair a tap makes is visible on both sides at once.
///
/// Three pages: the name and pair, how much of the learning language the learner already knows,
/// then the areas to start with (`OnboardingPage`), the level's check full-screen between them (`placementCommit`).
/// Only the end of the flow commits, so the box is joined once.
/// This view opens on `phase == .onboarding` (`RootView`), the first run;
/// a later language change is the box's own settings, and takes none of the pages.
struct OnboardingView: View {
    let model: AppModel

    typealias Page = OnboardingPage

    @State private var source: String
    @State private var target: String?
    /// Worth nothing until the last page commits it, like the pair beside it.
    @State private var name: String
    // why: internal, not private — the story pages live in an extension of their own.
    @State var starting = false
    @State var page: Page
    @State private var placement = PlacementDraft()
    /// The pair's join and ladder, rebuilt when the pair changes.
    @State private var placementPair: PlacementPair?
    @State private var committingLevel = false
    @State private var areasResult: Text? // the line the check ended on, over the areas

    @Environment(\.windowPanes) private var panes

    /// The head of the shared scroll, so a page turn opens on the new page's first line.
    private let topAnchor = "onboarding.top"

    init(model: AppModel) {
        self.model = model
        _name = State(initialValue: model.learnerName ?? "")
        _page = State(initialValue: .languages)
        let source = model.defaultSource
        _source = State(initialValue: source)
        _target = State(initialValue: model.catalog?
            .availableTargets(source: source).first?.code)
    }

    private var sources: [String] {
        model.catalog?.coveredSources() ?? []
    }

    /// The pair as the two lists see it, before anything is persisted.
    private var selection: LanguageChoices.Selection {
        LanguageChoices.Selection(source: source, target: target)
    }

    private func apply(_ next: LanguageChoices.Selection) {
        source = next.source
        target = next.target
    }

    var body: some View {
        Group {
            if let panes, panes.split, page == .languages {
                // The welcome, name and the way on in one pane, the two lists in the other.
                PaneSplit(panes: panes) {
                    paneScroll {
                        hero
                        nameSection
                        nextButton
                    }
                } trailing: {
                    paneScroll {
                        sourceSection
                        targetSection
                    }
                }
            } else if page == .areas, let pair = currentPair {
                OnboardingAreasPage(pair: pair, draft: $placement, result: areasResult, starting: starting, onStart: start(with:))
                    .readableColumn()
            } else {
                pages.readableColumn()
            }
        }
        .background(Theme.colors.background.ignoresSafeArea())
        .systemBarHost()
        .task(id: "\(source)-\(target ?? "")") { await loadPlacementPair() }
        // why: the OUTERMOST view, above the switch — inside a branch, the story pages
        // would fall back to the persisted profile's locale, empty on a first run.
        .environment(\.locale, AppModel.chromeLocale(source: source))
    }

    private func paneScroll<Content: View>(@ViewBuilder _ content: () -> Content) -> some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Theme.spacing.lg) { content() }
                .padding(Theme.spacing.lg)
        }
        .scrollBounceBehavior(.basedOnSize)
    }

    private var pages: some View {
        ScrollViewReader { proxy in
            ScrollView {
                VStack(alignment: .leading, spacing: 0) {
                    Color.clear.frame(height: 0).id(topAnchor)
                    Group {
                        switch page {
                        case .languages: languagesPage
                        case .level: levelPage
                        case .areas: EmptyView()
                        }
                    }
                }
                .padding(Theme.spacing.lg)
            }
            .scrollBounceBehavior(.basedOnSize)
            // why: a page turn from a scrolled picker to a shorter page — the offset
            // it kept would open that page mid-sentence at large Dynamic Type.
            .onChange(of: page) { _, _ in proxy.scrollTo(topAnchor, anchor: .top) }
        }
    }

    // why: internal, not private — the story page turns to the pair from its own extension.
    func turn(to next: Page?) {
        guard let next else { return }
        withAnimation(.easeInOut(duration: Double(Onboarding.shared.PAGE_FADE_MS) / 1000)) { page = next }
    }

    // MARK: - The pair

    /// Name first, then both language pickers, keeping the first page compact enough to fit without scrolling.
    private var languagesPage: some View {
        VStack(alignment: .leading, spacing: Theme.spacing.lg) {
            hero
            nameSection
            sourceSection
            targetSection
            nextButton
        }
    }

    // MARK: - How much you already know

    private var levelPage: some View {
        VStack(alignment: .leading, spacing: Theme.spacing.lg) {
            OnboardingHero(emoji: page.emoji, title: "onboarding.level.question \(learningLanguageName)")
            VStack(alignment: .leading, spacing: Theme.spacing.sm) {
                PlacementLevelList(pair: currentPair, selected: placement.level) {
                    placement.choose($0, on: currentPair?.ladder)
                }
                PlacementCountLine(ladder: currentPair?.ladder, throughArea: placement.throughArea)
            }
            levelButton
        }
    }

    private var learningLanguageName: String {
        target.map { LanguageNames.display($0, catalog: model.catalog) } ?? ""
    }

    private var hero: some View {
        OnboardingHero(emoji: page.emoji, title: "onboarding.welcome") {
            OnboardingImport(model: model, source: source)
        }
    }

    private func languageName(_ code: String) -> String {
        LanguageNames.tile(code, catalog: model.catalog)
    }

    /// What a screen reader calls the same tile: both names, since a flag alone
    /// is not identifiable by ear.
    private func spokenName(_ code: String) -> String {
        LanguageNames.pickerRow(code, catalog: model.catalog)
    }

    // MARK: - Which language you already speak

    private var sourceSection: some View {
        picker(question: "onboarding.known.question",
               options: sources,
               selected: source) { candidate in
            guard let catalog = model.catalog else { return }
            apply(LanguageChoices.shared.pickSource(catalog: catalog,
                                                    selection: selection,
                                                    code: candidate))
        }
    }

    // MARK: - Which language you want to learn

    /// Learnable targets, plus the current source where the swapped pair teaches
    /// something — the rows are `LanguageChoices.targetChoices`.
    private var targetChoices: [String] {
        guard let catalog = model.catalog else { return [] }
        return LanguageChoices.shared.targetChoices(catalog: catalog, selection: selection)
    }

    private var targetSection: some View {
        picker(question: "onboarding.learning.question",
               options: targetChoices,
               selected: target) { candidate in
            apply(LanguageChoices.shared.pickTarget(selection: selection, code: candidate))
        }
    }

    private func loadPlacementPair() async {
        guard let catalog = model.catalog, let target else { return }
        let pair = await PlacementPair.build(catalog: catalog, source: source, target: target)
        guard pair.source == source, pair.target == target else { return }
        placementPair = pair
        placement.rebase(on: pair.ladder)
    }

    /// The pair's join, where it is the pair being started.
    private var currentPair: PlacementPair? {
        guard placementPair?.source == source, placementPair?.target == target else { return nil }
        return placementPair
    }

    // MARK: - What to call you

    /// The one question this page does not need answered: it gates nothing.
    /// The greeting has a wording for a learner it cannot name.
    ///
    /// It opens with the saved name, else empty. `UIDevice.current.name` returns the MODEL ("iPhone") on iOS 16 and
    /// later for any app without the user-assigned-device-name entitlement, which is a
    /// granted one and not among this app's — a model name is nobody, so there is nothing
    /// here to prefill from. Android fills the same field in from its device name
    /// (`DeviceName.kt`), where that name is someone's.
    private var nameSection: some View {
        VStack(alignment: .leading, spacing: Theme.spacing.sm) {
            Text("onboarding.name.question")
                .font(Theme.typography.headline)
                .foregroundStyle(Theme.colors.textPrimary)
            NameField(placeholder: "settings.name.placeholder", text: $name)
        }
    }

    // MARK: - One side of the pair

    /// The question, and its languages as tiles. Both sides stand open, so a tap on
    /// either is answered where the learner made it and the other side keeps its pick in view.
    private func picker(question: LocalizedStringKey,
                        options: [String],
                        selected: String?,
                        onPick: @escaping (String) -> Void) -> some View {
        VStack(alignment: .leading, spacing: Theme.spacing.sm) {
            Text(question)
                .font(Theme.typography.headline)
                .foregroundStyle(Theme.colors.textPrimary)
            LanguageGrid(codes: options,
                         selected: selected,
                         title: languageName,
                         subtitle: { code in
                             model.catalog.flatMap {
                                 LanguageChoices.shared.tileSubtitle(
                                     catalog: $0, code: code,
                                     reader: LanguageChoices.shared.chromeLanguage(source: source))
                             }
                         },
                         spoken: spokenName,
                         onPick: onPick)
        }
    }

    /// The pair's own button: it commits nothing, it turns to the level page.
    private var nextButton: some View {
        Button(action: turnOn) {
            Text("common.next")
                .frame(maxWidth: .infinity)
        }
        .buttonStyle(.borderedProminent)
        .controlSize(.large)
        .disabled(target == nil)
        .padding(.top, Theme.spacing.sm)
        .alsoInSystemBar(go: BarAction("common.next", .next, enabled: target != nil, action: turnOn))
    }

    private func turnOn() {
        guard target != nil else { return }
        turn(to: page.next)
    }

    /// Commits the level: the full-screen check, then the areas page where any are left, else joins the box at once.
    private var levelButton: some View {
        let leadsOn = currentPair.map { placement.leadsOn(on: $0.ladder) } ?? true
        let ready = target != nil && currentPair != nil && !starting
        let commit = { if ready { committingLevel = true } }
        return Button(action: commit) {
            Group {
                if starting {
                    ProgressView().tint(Theme.colors.onAccent)
                } else {
                    Text(leadsOn ? "common.next" : "onboarding.start")
                }
            }
            .frame(maxWidth: .infinity)
        }
        .buttonStyle(.borderedProminent)
        .controlSize(.large)
        .disabled(!ready)
        .padding(.top, Theme.spacing.sm)
        .alsoInSystemBar(go: BarAction(leadsOn ? "common.next" : "onboarding.start", leadsOn ? .next : .start,
                                       enabled: ready, action: commit))
        .placementCommit($committingLevel, pair: currentPair, languageName: learningLanguageName, draft: $placement, coached: true,
                         onAreas: { areasResult = $0; turn(to: page.next) }, onDone: start(with:))
    }

    /// The one action that commits: it joins the box AND opens the first round when no assessment ran,
    /// so the spinner covers the join rather than a blank screen.
    func start(with pick: PlacementPick) {
        guard !starting, let target else { return }
        starting = true
        // A blank field is no name at all, which is what it looked like.
        model.setLearnerName(name)
        Task {
            await model.completeOnboarding(source: source, target: target, placement: pick)
        }
    }
}

#Preview {
    OnboardingView(model: AppModel())
}
