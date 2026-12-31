import SwiftUI
import SprossKern

struct HomeView: View {
    let model: AppModel
    /// Whether Home is the active tab — keeps sheets presented here off a hidden tab.
    var isActive = true
    /// Opens the Box at an area, or at the top for nil.
    var openBox: (String?) -> Void = { _ in }

    @Environment(\.locale) var locale
    @Environment(\.windowPanes) private var panes

    @State private var listeningPresented = false
    @State private var memoryPresented = false
    /// The topic a drill's result opens the memory game on.
    @State private var memoryTopic: MemoryTopic?
    /// The drill a board's result leads on to, opened once the game has closed.
    @State private var nextDrill: Drill?
    /// The conversation the app does not host (`BriefingSheet`).
    @State private var briefingPresented = false
    @State private var rulesPresented = false
    /// Highlight tapped in the tour sheet, opened once the sheet finishes dismissing.
    @State private var tourSelection: FeatureHighlight?
    /// What the hub has open; held here so the day's card can open a drill too.
    @State private var drillDestination: HubDestination?
    /// Bumped by a hub run's celebrated close.
    @State private var celebrations = 0

    var body: some View {
        let offer = model.homeOffer
        let hub = TrainerHubView(model: model, destination: $drillDestination,
                                 celebrate: { celebrations += 1 },
                                 onPageClosed: { if memoryTopic != nil { memoryPresented = true } })
        let pick = hub.suggestedDrill
        let lead = dayLead(pick)
        let split = panes?.split == true
        let columns = HomeColumns(split: split)
        let column = { (sections: [HomeSection]) in
            ForEach(sections, id: \.self) { section($0, offer: offer, hub: hub, pick: pick, lead: lead) }
        }
        // why: the primary page holds the one column too, so the hub keeps its place
        // and its sheet and cover survive a fold or a rotation.
        HStack(alignment: .top, spacing: panes?.gutter ?? 0) {
            if let panes, split, Self.primaryEdge == .trailing {
                page(panes.leading) { column(columns.secondary) }
            }
            page(split ? (Self.primaryEdge == .trailing ? panes?.trailing : panes?.leading) : panes?.single) {
                column(columns.primary)
            }
            if let panes, split, Self.primaryEdge == .leading {
                page(panes.trailing) { column(columns.secondary) }
            }
        }
        // why: centered at the measured width, so a tab page still sized for the last window cannot stretch the column past the screen.
        .frame(maxWidth: .infinity, alignment: split ? .trailing : .center)
        .background(Theme.colors.background.ignoresSafeArea())
        .pageTitle(greeting)
        .overlay { ClosedRunConfetti(celebrations: celebrations) }
        .environment(\.playTopic, PlayTopicAction(play: play))
        #if DEBUG
        // UI-test hook: `-uitest-memory numbers` opens the memory game on that topic.
        .onAppear {
            guard let raw = UserDefaults.standard.string(forKey: "uitest-memory"), memoryTopic == nil,
                  let topic = MemoryTopic.allCases.first(where: { $0.name.lowercased() == raw.lowercased() }) else { return }
            play(topic)
        }
        #endif
        .fullScreenCover(isPresented: $listeningPresented) {
            ListeningView(model: model)
                .environment(\.locale, model.knownLocale)
        }
        // why: one screen opens only after the other has closed.
        .fullScreenCover(isPresented: $memoryPresented, onDismiss: {
            memoryTopic = nil
            if let drill = nextDrill { drillDestination = hub.destination(for: drill) }
            nextDrill = nil
        }) {
            MemoryGameView(model: model, topic: memoryTopic,
                           drills: Drill.allCases.filter { hub.destination(for: $0) != nil },
                           practice: { nextDrill = $0; memoryPresented = false })
                .environment(\.locale, model.knownLocale)
        }
        .paneSheet(isPresented: $briefingPresented) {
            BriefingSheet(model: model)
        }
        .paneSheet(isPresented: $rulesPresented) {
            RulesSheetCover(model: model)
                .environment(\.locale, locale)
        }
        // why: opening Memory, Listening or Box waits for the tour sheet to finish dismissing.
        .paneSheet(isPresented: tourPresented, onDismiss: openTourSelection) {
            if let page = model.tourPage {
                FeatureTourSheet(model: model, page: page) { tourSelection = $0 }
                    .environment(\.locale, locale)
            }
        }
        // why: a challenge link opens the numbers page, which accepts the code itself.
        .onChange(of: model.pendingChallengeCode, initial: true) { _, code in
            guard code != nil else { return }
            drillDestination = TrainerHubView(model: model, destination: $drillDestination)
                .destination(for: .numbers) ?? drillDestination
        }
        // why: first arrival at Home and updates with new highlights present the tour once.
        .onAppear { model.showTourIfDue() }
    }

    /// Opens the memory game on `topic`, closing the drill page it was asked from first.
    private func play(_ topic: MemoryTopic) {
        memoryTopic = topic
        if drillDestination == nil { memoryPresented = true } else { drillDestination = nil }
    }

    private var tourPresented: Binding<Bool> {
        Binding(
            get: { isActive && model.tourPage != nil },
            set: { if !$0 { model.dismissTour() } }
        )
    }

    private func openTourSelection() {
        guard let highlight = tourSelection else { return }
        tourSelection = nil
        switch highlight {
        case .memory: memoryPresented = true
        case .listening: listeningPresented = true
        case .box: openBox(nil)
        case .meadow: break
        }
    }

    /// Home's primary pane stands beside the system's vertical bar.
    private static let primaryEdge: HorizontalEdge = .trailing

    /// One of kern's sections (`HomeSection`).
    @ViewBuilder
    private func section(_ section: HomeSection, offer: SessionOffer, hub: TrainerHubView,
                         pick: DrillSuggestion.Pick?, lead: DayLead) -> some View {
        switch section {
        // The greeting is the page's title.
        case .header: EmptyView()
        case .voiceUpgrade: voiceUpgradeBanner
        case .reminderOffer: reminderOfferBanner
        case .day: day(offer: offer, hub: hub, pick: pick, lead: lead)
        case .listening: listeningCard
        case .memory: memoryCard
        case .drills: hub
        case .conversation: briefingCard
        case .rules: rulesCard
        case .trees: trees()
        }
    }

    /// The day's card.
    @ViewBuilder
    private func day(offer: SessionOffer, hub: TrainerHubView, pick: DrillSuggestion.Pick?,
                     lead: DayLead) -> some View {
        if let failure = model.loadFailure {
            stateCard(emoji: "🫤",
                      title: "error.title",
                      message: failure.text)
        } else if lead == .drill, let pick {
            leadCard(emoji: pick.drill.emoji,
                     title: Text("home.suggestion.title \(ChromeStrings.string(pick.drill.titleKeyName, locale: locale))"),
                     reason: pick.reasonText) { drillDestination = hub.destination(for: pick.drill) }
        } else if lead == .listening {
            leadCard(emoji: "🎧", title: Text("home.suggestion.listening"),
                     reason: Text("home.suggestion.reason.listening")) { listeningPresented = true }
        } else if lead == .conversation {
            leadCard(emoji: "💬", title: Text("home.suggestion.conversation"),
                     reason: Text("home.suggestion.reason.conversation")) { briefingPresented = true }
        } else if lead == .round {
            sessionCard(offer)
        } else {
            doneCard
        }
    }

    /// One scrolling page: the pane's readable column, centered in the pane.
    private func page<Content: View>(_ pane: WindowPanes.Pane?,
                                     @ViewBuilder _ content: () -> Content) -> some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Theme.spacing.xl) {
                content()
            }
            .padding([.horizontal, .bottom], Theme.spacing.xl)
            .padding(.top, Theme.spacing.sm)
            .frame(maxWidth: pane?.columnWidth)
            .frame(maxWidth: .infinity)
        }
        .scrollBounceBehavior(.basedOnSize)
        .frame(width: pane?.width)
    }

    private func trees() -> some View {
        Trees(model: model, open: { openBox($0) })
    }

    /// Kern's answer to what leads the day (`DayLead`).
    private func dayLead(_ pick: DrillSuggestion.Pick?) -> DayLead {
        #if DEBUG
        // UI-test hook: `-uitest-suggestion 1` leads with the named drill
        // whatever the day has answered, so a screenshot needs no worked day.
        if pick != nil, UserDefaults.standard.bool(forKey: "uitest-suggestion") {
            return .drill
        }
        #endif
        return model.home?.lead(pick: pick, listening: model.listeningOffered, conversation: model.hasBriefing,
                                nowEpochMillis: Date().epochMillis, tzId: currentTzId()) ?? .done
    }

    // MARK: - Conversation

    /// `docs/design.md` § The companion.
    @ViewBuilder
    private var briefingCard: some View {
        if model.hasBriefing {
            Button { briefingPresented = true } label: {
                WayInCard(emoji: "💬", title: Text("briefing.title"), subtitle: Text("briefing.row.subtitle"))
            }
            .buttonStyle(.plain)
        }
    }

    // MARK: - Rules sheet

    /// The learned language's rules sheet, where one is written (`catalog/rules/README.md`).
    @ViewBuilder
    private var rulesCard: some View {
        if let cover = RulesSheetCover(model: model) {
            Button { rulesPresented = true } label: {
                WayInCard(emoji: "📖", title: cover.title, subtitle: Text("rules.subtitle"))
            }
            .buttonStyle(.plain)
        }
    }

    // MARK: - Listening

    /// `docs/design.md`, `docs/drills.md`.
    @ViewBuilder
    private var listeningCard: some View {
        // why: the check is two lookups and two voice probes; dealing the playlist waits for the run to open.
        if model.listeningOffered {
            Button { listeningPresented = true } label: {
                WayInCard(emoji: "🎧", title: Text("listen.title"), subtitle: Text("listen.subtitle"))
            }
            .buttonStyle(.plain)
        }
    }

    // MARK: - Memory game

    /// A game over the learner's own words, beside listening: it grades nothing, so it earns no hub chip (`docs/drills.md`).
    @ViewBuilder
    private var memoryCard: some View {
        if model.box != nil {
            Button { memoryPresented = true } label: {
                WayInCard(emoji: "🃏", title: Text("memory.title"), subtitle: Text("memory.subtitle"))
            }
            .buttonStyle(.plain)
        }
    }

    // MARK: - Banners

    private var voiceUpgradeVisible: Bool {
        VoiceUpgradeHint.shared.suggestsBanner(language: model.targetLanguage,
                                               activeCards: model.stats?.activeCards ?? 0)
    }

    /// Above the day's card while the compact system voice reads the words and a better one is a free download.
    /// Dismissing is permanent; the settings row keeps the hint.
    @ViewBuilder
    private var voiceUpgradeBanner: some View {
        let hint = VoiceUpgradeHint.shared
        if voiceUpgradeVisible {
            HomeBanner(icon: "speaker.wave.2",
                       title: "home.voiceUpgrade.title \(targetLanguageName ?? "?")",
                       subtitle: "home.voiceUpgrade.path",
                       action: { hint.openSettings() },
                       dismiss: { hint.dismissBanner() })
        }
    }

    /// Quiet offer to turn on usual-time reminders whenever no voice hint is shown.
    @ViewBuilder
    private var reminderOfferBanner: some View {
        let reminders = ReminderStanding.shared
        if !voiceUpgradeVisible && reminders.suggestsBanner {
            HomeBanner(icon: "bell",
                       title: "home.reminderOffer.title",
                       subtitle: "home.reminderOffer.body",
                       action: { reminders.choose(mode: .usual, setMinutes: reminders.setMinutes, model: model) },
                       dismiss: { reminders.dismissBanner() })
        }
    }
}

/// A compact, dismissible Home nudge: an icon, a headline and hint, and a close button.
private struct HomeBanner: View {
    let icon: String
    let title: LocalizedStringKey
    let subtitle: LocalizedStringKey
    let action: () -> Void
    let dismiss: () -> Void

    var body: some View {
        HStack(alignment: .top, spacing: Theme.spacing.md) {
            Button(action: action) {
                HStack(alignment: .top, spacing: Theme.spacing.md) {
                    Image(systemName: icon)
                        .foregroundStyle(Theme.colors.accent)
                        .accessibilityHidden(true)
                    VStack(alignment: .leading, spacing: Theme.spacing.xs) {
                        Text(title)
                            .font(Theme.typography.headline)
                            .foregroundStyle(Theme.colors.textPrimary)
                        Text(subtitle)
                            .font(Theme.typography.caption)
                            .foregroundStyle(Theme.colors.textSecondary)
                    }
                    Spacer(minLength: 0)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            Button {
                withAnimation { dismiss() }
            } label: {
                Image(systemName: "xmark")
                    .font(.caption)
                    .foregroundStyle(Theme.colors.textSecondary)
            }
            .accessibilityLabel(Text("common.dismiss"))
        }
        .panelSurface()
    }
}

extension LoadFailure {
    /// Error chrome as `Text`, resolved in the environment locale; the system `reason` stays as the OS wrote it.
    var text: Text {
        switch self {
        case .catalogMissing:
            return Text("error.catalogMissing")
        case .unknownProfile(let source, let target):
            return Text("error.unknownProfile \(source) \(target)")
        case .contentUnavailable(let reason):
            return Text("error.contentUnavailable \(reason)")
        case .resetFailed(let reason):
            return Text("error.resetFailed \(reason)")
        }
    }
}
