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
/// questions share the page rather than taking turns on it, and the pair a tap makes
/// is visible on both sides at once.
/// Under them, how much of the learning language the learner knows (`PlacementSection`, `docs/placement.md`).
///
/// Two pages: the pair, then where things are and what a round asks of you
/// (`OnboardingView+Story.swift`). Only the last one commits — the pair merely turns
/// the page — so the box is joined once, behind something worth reading.
/// This view opens on `phase == .onboarding` (`RootView`), either the first run
/// or a deliberate restart (Box settings' "restart tutorial" row,
/// `AppModel.restartOnboarding`); a later language change alone is the box's
/// own settings, and takes none of the pages.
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
    @State private var checkingLevel = false
    /// A restart opens a box that already exists, so it asks for no level.
    private let asksLevel: Bool

    @Environment(\.windowPanes) private var panes

    /// The head of the shared scroll, so a page turn opens on the new page's first line.
    private let topAnchor = "onboarding.top"

    /// `skipLanguagePick` starts past the pair's own page — a restart of an
    /// already-made pair (`RootView`) has nothing left for it to ask there.
    init(model: AppModel, skipLanguagePick: Bool = false) {
        self.model = model
        _name = State(initialValue: model.learnerName ?? "")
        let restart = skipLanguagePick && model.targetLanguage != nil
        asksLevel = !restart
        _page = State(initialValue: Onboarding.shared.openingPage(restart: restart))
        if restart, let target = model.targetLanguage {
            _source = State(initialValue: model.sourceLanguage)
            _target = State(initialValue: target)
        } else {
            let source = model.defaultSource
            _source = State(initialValue: source)
            _target = State(initialValue: model.catalog?
                .availableTargets(source: source).first?.code)
        }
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
                // The welcome and the way on in one pane, the two lists in the other.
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
                        placementSection
                    }
                }
            } else {
                pages.readableColumn()
            }
        }
        .background(Theme.colors.background.ignoresSafeArea())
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
                        case .tour: tourPage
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

    /// The picker keeps its own rhythm: a leading-aligned form under a centered hero,
    /// which is why it takes the hero alone and not the story pages' scaffold.
    private var languagesPage: some View {
        VStack(alignment: .leading, spacing: Theme.spacing.lg) {
            hero
            sourceSection
            targetSection
            placementSection
            nameSection
            nextButton
        }
    }

    private var hero: some View {
        OnboardingHero(emoji: page.emoji, title: "onboarding.welcome") {
            // why: a first run only — a restart already has a box the file would replace.
            if model.targetLanguage == nil { OnboardingImport(model: model, source: source) }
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

    // MARK: - How much you already know

    @ViewBuilder
    private var placementSection: some View {
        if asksLevel, let target {
            PlacementSection(pair: placementPair, languageName: LanguageNames.inSentence(target, source: source, catalog: model.catalog),
                             draft: $placement)
        }
    }

    private func loadPlacementPair() async {
        guard asksLevel, let catalog = model.catalog, let target else { return }
        let pair = await PlacementPair.build(catalog: catalog, source: source, target: target)
        guard pair.source == source, pair.target == target else { return }
        placementPair = pair
        placement.rebase(on: pair.ladder)
    }

    /// The baseline the check refines before the page turns; nil asks nothing.
    private var checkFloor: String? {
        guard asksLevel, placementPair?.source == source, placementPair?.target == target else { return nil }
        return placement.checkFloor(on: placementPair?.ladder)
    }

    /// The level asked, where it was asked of the pair being started.
    private var placementPick: PlacementPick? {
        guard asksLevel, placementPair?.source == source, placementPair?.target == target else { return nil }
        return placement.pick(on: placementPair?.ladder)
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
                         spoken: spokenName,
                         onPick: onPick)
        }
    }

    /// The pair's own button: it commits nothing, it turns the page — after the check that refines the level, where one is asked.
    private var nextButton: some View {
        Button {
            guard target != nil else { return }
            if checkFloor == nil { turn(to: page.next) } else { checkingLevel = true }
        } label: {
            Text("common.next")
                .frame(maxWidth: .infinity)
        }
        .buttonStyle(PrimaryButtonStyle())
        .disabled(target == nil)
        .padding(.top, Theme.spacing.lg)
        .placementCheck(isPresented: $checkingLevel, pair: placementPair, floor: checkFloor,
                        languageName: target.map { LanguageNames.inSentence($0, source: source, catalog: model.catalog) } ?? "",
                        onSkip: { turn(to: page.next) }) { reached in
            if let ladder = placementPair?.ladder { placement.checked(through: reached, on: ladder) }
            turn(to: page.next)
        }
    }

    /// The one action that commits: it joins the box AND opens the round it was
    /// picked for, so the spinner covers the join rather than a blank screen.
    // why: internal, not private — the page it sits on is an extension of its own.
    func start() {
        guard !starting, let target else { return }
        starting = true
        // A blank field is no name at all, which is what it looked like.
        model.setLearnerName(name)
        Task {
            await model.completeOnboarding(source: source, target: target, placement: placementPick)
        }
    }
}

#Preview {
    OnboardingView(model: AppModel())
}
