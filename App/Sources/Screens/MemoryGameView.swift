import SwiftUI
import SprossKern

/// The memory game, opened from its Home card: the setup first, then the board, then the board again.
/// Which words lie on it, what a flip does and who wins are kern's (`MemoryPool`, `MemoryGames`);
/// this draws the setup form, the grid and the flips, and books what a cleared board leaves (`AppModel.finishMemory`).
struct MemoryGameView: View {
    let model: AppModel

    @Environment(\.dismiss) private var dismiss
    @State private var pool: MemoryPool?
    @State private var setup: MemorySetup?
    @State private var game: MemoryGame?
    /// Bumped per deal, so a new board starts with a fresh view.
    @State private var deals = 0

    var body: some View {
        NavigationStack {
            Group {
                if let pool, let game {
                    MemoryBoardView(model: model, game: game, again: {
                        self.game = pool.deal(setup: game.setup, seed: Date().epochMillis)
                        deals += 1
                    })
                    .id(deals)
                } else if let pool, let setup {
                    MemorySetupView(model: model, pool: pool, setup: Binding(get: { setup }, set: { self.setup = $0 })) {
                        model.rememberMemoryTable(setup)
                        game = pool.deal(setup: setup, seed: Date().epochMillis)
                    }
                }
            }
            .navigationTitle(Text("memory.title"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(role: .close) { dismiss() }
                }
            }
        }
        .measuresWindowPanes()
        .onAppear {
            guard pool == nil, let fresh = model.memoryPool() else { return }
            pool = fresh
            setup = MemorySetup.companion.opening(pool: fresh, remembered: model.memoryTable)
        }
    }
}

/// One board in play, and its result once cleared.
struct MemoryBoardView: View {
    let model: AppModel
    let again: () -> Void

    @Environment(\.locale) private var locale
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var game: MemoryGame
    @State private var hide: Task<Void, Never>?
    @State private var result: MemoryResult?
    @State private var record = false
    @State private var viewport: CGSize?
    @State private var headerHeight: CGFloat = 0
    /// Per card index, how often it popped and shook (`MemoryCardFace.pop`, `.shake`).
    @State private var pops: [Int: Int] = [:]
    @State private var shakes: [Int: Int] = [:]
    /// The run of pairs called out over the board while it lasts (`MemoryEffect.Matched.run`).
    @State private var runCall: Int?
    @State private var runCallEnd: Task<Void, Never>?
    /// Bumped per confetti wave over a cleared board.
    @State private var confetti = 0

    init(model: AppModel, game: MemoryGame, again: @escaping () -> Void) {
        self.model = model
        self.again = again
        _game = State(initialValue: game)
    }

    var body: some View {
        ScrollViewReader { reader in
            ScrollView {
                VStack(spacing: Theme.spacing.lg) {
                    header
                        .onGeometryChange(for: CGFloat.self) { $0.size.height } action: { headerHeight = $0 }
                    LazyVGrid(columns: Array(repeating: column, count: Int(game.setup.size.columns)),
                              spacing: Theme.spacing.sm) {
                        ForEach(game.cards.indices, id: \.self) { cell($0) }
                    }
                    .overlay { runBanner }
                    if let result { resultPanel(result).id(Self.resultID) }
                }
                .padding(Theme.spacing.lg)
            }
            .onGeometryChange(for: CGSize.self) { $0.size } action: { viewport = $0 }
            .onChange(of: result != nil) { _, shown in
                guard shown else { return }
                withAnimation(reduceMotion ? nil : .default) { reader.scrollTo(Self.resultID, anchor: .bottom) }
            }
        }
        .overlay {
            if result != nil {
                ConfettiView(run: confetti).ignoresSafeArea().allowsHitTesting(false)
            }
        }
        .background(Theme.colors.background.ignoresSafeArea())
        .onDisappear {
            hide?.cancel()
            runCallEnd?.cancel()
        }
    }

    // MARK: - Grid

    private static let resultID = "result"

    /// A column as wide as a card that lets the whole grid fit the screen's height as well as its width,
    /// so no board scrolls while it is played; never narrower than `minimumCard`, where a short window scrolls instead.
    private var column: GridItem {
        let columns = CGFloat(game.setup.size.columns)
        let rows = (CGFloat(game.cards.count) / columns).rounded(.up)
        let gap = Theme.spacing.sm
        guard let viewport else { return GridItem(.flexible(), spacing: gap) }
        let width = viewport.width - 2 * Theme.spacing.lg
        let height = viewport.height - 2 * Theme.spacing.lg - headerHeight - Theme.spacing.lg
        let byWidth = (width - gap * (columns - 1)) / columns
        let byHeight = (height - gap * (rows - 1)) / rows * MemoryBoardView.cardAspect
        return GridItem(.fixed(max(min(byWidth, byHeight), Self.minimumCard)), spacing: gap)
    }

    /// A card's width over its height, as `MemoryCardFace` lays it.
    private static let cardAspect: CGFloat = 3 / 4

    /// The narrowest card a 16-letter face still reads on.
    private static let minimumCard: CGFloat = 64

    // MARK: - Header

    @ViewBuilder
    private var header: some View {
        if game.players.count == 1 {
            Text(verbatim: "\(game.scores.first?.intValue ?? 0) / \(game.cards.count / 2)")
                .font(Theme.typography.headline)
                .foregroundStyle(Theme.colors.textSecondary)
                .accessibilityHidden(true)
        } else {
            VStack(spacing: Theme.spacing.sm) {
                HStack(spacing: Theme.spacing.sm) {
                    ForEach(game.players.indices, id: \.self) { playerChip($0) }
                }
                if !game.finished {
                    Text("memory.turn \(name(Int(game.turn)))")
                        .font(Theme.typography.headline)
                        .foregroundStyle(MemoryGame.companion.ink(player: game.turn).color)
                        .id(game.turn)
                        .transition(.push(from: .trailing))
                }
            }
        }
    }

    private func playerChip(_ index: Int) -> some View {
        let current = index == Int(game.turn) && !game.finished
        let ink = MemoryGame.companion.ink(player: Int32(index)).color
        let crowned = game.players.count > 1 && game.winners.contains(KotlinInt(value: Int32(index)))
        return VStack(spacing: Theme.spacing.xs) {
            Text(verbatim: crowned ? "👑 \(name(index))" : name(index))
                .font(Theme.typography.caption)
                .lineLimit(1)
            Text(verbatim: "\(game.scores[index].intValue)")
                .font(Theme.typography.headline)
                .contentTransition(.numericText(value: Double(game.scores[index].intValue)))
        }
        .scaleEffect(current ? 1.05 : 1)
        .foregroundStyle(ink)
        .padding(.vertical, Theme.spacing.xs)
        .frame(maxWidth: .infinity)
        .background(
            RoundedRectangle(cornerRadius: Theme.radius.tile, style: .continuous)
                .fill(ink.opacity(current ? Palette.shared.WASH : 0))
        )
        .overlay(
            RoundedRectangle(cornerRadius: Theme.radius.tile, style: .continuous)
                .strokeBorder(ink, lineWidth: current ? 2 : 0)
        )
        .accessibilityElement(children: .combine)
    }

    /// A player's typed name, or "Player 2".
    private func name(_ index: Int) -> String {
        if let typed = game.players[index].name, !typed.isEmpty { return typed }
        return String(format: ChromeStrings.string("memory.player.default %lld", locale: locale), index + 1)
    }

    // MARK: - Cells

    private func cell(_ index: Int) -> some View {
        let card = game.cards[index]
        let state = game.state(index: Int32(index))
        return Button { reduce(MemoryIntent.Flip(index: Int32(index), atMillis: Date().epochMillis)) } label: {
            MemoryCardFace(face: card.face, state: state, finder: finder(index), pop: pops[index] ?? 0, shake: shakes[index] ?? 0)
        }
        .buttonStyle(.plain)
        .disabled(state == .found || game.finished)
        .accessibilityLabel(Text("a11y.memory.cell \(Int(game.row(index: Int32(index)))) \(Int(game.column(index: Int32(index))))"))
        .accessibilityValue(value(index))
    }

    /// Whose pair the card at `index` is, on a shared board once found.
    private func finder(_ index: Int) -> MemoryCardFace.Finder? {
        guard let ink = game.finderInk(index: Int32(index)), let player = game.foundBy(index: Int32(index)) else { return nil }
        return .init(name: name(player.intValue), color: ink.color, label: ink.label)
    }

    private func value(_ index: Int) -> Text {
        let face = game.cards[index].face
        let state = game.state(index: Int32(index))
        guard state.shown else { return Text("a11y.memory.down") }
        let said = faceText(face)
        guard state == .found else { return Text.spoken(said, language: face.lang) ?? Text(verbatim: said) }
        if let finder = finder(index) { return Text("a11y.memory.foundBy \(finder.name) \(said)") }
        return Text("a11y.memory.found \(said)")
    }

    private func faceText(_ face: MemoryFace) -> String { face.text ?? face.emoji ?? "" }

    @ViewBuilder
    private var runBanner: some View {
        if let runCall {
            Text("memory.run \(runCall)")
                .font(Theme.typography.title)
                .foregroundStyle(MemoryGame.companion.ink(player: game.turn).label)
                .padding(.horizontal, Theme.spacing.lg)
                .padding(.vertical, Theme.spacing.sm)
                .background(Capsule().fill(MemoryGame.companion.ink(player: game.turn).color))
                .transition(.scale(scale: 0.5).combined(with: .opacity))
                .allowsHitTesting(false)
                .accessibilityHidden(true) // why: the found pair is announced; the run is the board's flourish
        }
    }

    // MARK: - Result

    private func resultPanel(_ result: MemoryResult) -> some View {
        VStack(spacing: Theme.spacing.md) {
            Text(headline(result))
                .font(Theme.typography.title)
                .foregroundStyle(Theme.colors.textPrimary)
                .multilineTextAlignment(.center)
            if record {
                Text("memory.result.record")
                    .font(Theme.typography.headline)
                    .foregroundStyle(Theme.colors.accent)
            }
            Button(action: again) {
                ActionLabel(key: "memory.again", targetLocale: model.targetChromeLocale)
            }
            .buttonStyle(.borderedProminent)
            .controlSize(.large)
        }
        .homeCard()
        .contentShape(Rectangle())
        .onTapGesture {
            confetti += 1
            Sound.cheer()
        }
    }

    private func headline(_ result: MemoryResult) -> LocalizedStringKey {
        if result.recordKey != nil { return "memory.result.cleared \(MemoryTime.text(result.elapsedMs))" }
        let names = result.winners.map { name($0.intValue) }
        if names.count == 1 { return "memory.result.winner \(names[0])" }
        return "memory.result.tie \(names.formatted(.list(type: .and)))"
    }

    /// Calls out a run of `run` pairs over the board for a moment.
    private func callRun(_ run: Int) {
        runCallEnd?.cancel()
        withAnimation(reduceMotion ? nil : .bouncy) { runCall = run }
        runCallEnd = Task { @MainActor in
            try? await Task.sleep(for: .milliseconds(1_200))
            guard !Task.isCancelled else { return }
            withAnimation(reduceMotion ? nil : .easeOut) { runCall = nil }
        }
    }

    // MARK: - Playing

    private func reduce(_ intent: MemoryIntent) {
        let reduction = MemoryGames.shared.reduce(game: game, intent: intent)
        withAnimation(reduceMotion ? nil : .cardTurn) { game = reduction.game }
        for effect in reduction.effects {
            switch onEnum(of: effect) {
            case .speak(let speak):
                model.pronounceAloud(speak.text, lang: speak.lang)
            case .cued(let cued):
                if case .tone(let tone) = onEnum(of: cued.cue) { Sound.play(tone.kind) }
            case .armHide(let arm):
                if !reduceMotion { for i in game.up { shakes[i.intValue, default: 0] += 1 } }
                hide?.cancel()
                guard !AutoAdvance.screenReaderOn else { break }
                hide = Task { @MainActor in
                    try? await Task.sleep(for: .milliseconds(arm.delayMs))
                    guard !Task.isCancelled else { return }
                    reduce(MemoryIntent.Hide.shared)
                }
            case .matched(let matched):
                let pair = game.cards.indices.filter { game.cards[$0].cardId == matched.cardId }
                if !reduceMotion { for i in pair { pops[i, default: 0] += 1 } }
                if matched.run >= 2 { callRun(Int(matched.run)) }
                let halves = pair.map { faceText(game.cards[$0].face) }.joined(separator: ", ")
                let said = game.players.count > 1
                    ? String(format: ChromeStrings.string("a11y.memory.foundBy %@ %@", locale: locale), name(Int(matched.player)), halves)
                    : String(format: ChromeStrings.string("a11y.memory.found %@", locale: locale), halves)
                AccessibilityNotification.Announcement(said).post()
            case .passed(let passed):
                AccessibilityNotification.Announcement(
                    String(format: ChromeStrings.string("memory.turn %@", locale: locale), name(Int(passed.player)))
                ).post()
            case .finished(let finished):
                hide?.cancel()
                record = model.finishMemory(finished.result)
                result = finished.result
                Sound.cheer()
            }
        }
    }
}

/// A board's time as "1:23".
enum MemoryTime {
    static func text(_ ms: Int64) -> String {
        Duration.milliseconds(ms).formatted(.time(pattern: .minuteSecond))
    }
}
