import SwiftUI
import SprossKern

/// The memory game, opened from its Home card: the setup first, then the board, then the board again.
/// Which words lie on it, what a flip does and who wins are kern's (`MemoryPool`, `MemoryGames`);
/// this draws the setup form, the grid and the flips, and books what a cleared board leaves (`AppModel.finishMemory`).
struct MemoryGameView: View {
    let model: AppModel
    /// The topic a handoff opens the setup on; nil opens on every word.
    let topic: MemoryTopic?
    /// The drills Home offers, and the way to one from a board's result.
    let drills: [Drill]
    let practice: (Drill) -> Void

    @Environment(\.dismiss) private var dismiss
    @State private var pool: MemoryPool?
    @State private var setup: MemorySetup?
    @State private var game: MemoryGame?
    /// Bumped per deal, so a new board starts with a fresh view.
    @State private var deals = 0
    /// The whole window's size, which the board sizes on offer are judged by (`MemorySize.offered`).
    @State private var window: CGSize?

    var body: some View {
        Group {
            if let pool, let game {
                MemoryBoardView(model: model, game: game, next: NextStep.companion.afterBoard(pool: pool, setup: game.setup, offered: drills),
                                practice: practice, close: { dismiss() }, again: {
                    let fresh = model.memoryPool() ?? pool
                    self.pool = fresh
                    self.game = fresh.deal(setup: game.setup, seed: Date().epochMillis)
                    deals += 1
                }, change: {
                    if let fresh = model.memoryPool() { self.pool = fresh }
                    setup = game.setup
                    self.game = nil
                })
                .id(deals)
            } else {
                NavigationStack {
                    if let pool, let setup {
                        MemorySetupView(model: model, pool: pool, window: window, setup: Binding(get: { setup }, set: { self.setup = $0 })) { picked in
                            model.rememberMemoryTable(picked)
                            game = pool.deal(setup: picked, seed: Date().epochMillis)
                        }
                        .navigationTitle(Text("memory.title"))
                        .navigationBarTitleDisplayMode(.inline)
                        .toolbar {
                            ToolbarItem(placement: .cancellationAction) {
                                Button(role: .close) { dismiss() }
                            }
                        }
                    }
                }
            }
        }
        // why: the setup's keyboard shrinks the size and grows the insets, so only their sum is the window.
        .onGeometryChange(for: CGSize.self) { proxy in
            let insets = proxy.safeAreaInsets
            return CGSize(width: proxy.size.width + insets.leading + insets.trailing,
                          height: proxy.size.height + insets.top + insets.bottom)
        } action: { window = $0 }
        .measuresWindowPanes()
        // why: a language outside the pair has no recordings on the device; picking it fetches them while the setup is still open.
        .task(id: setup.map { [$0.learned, $0.translation] }) {
            if let setup { await model.fetchRecordings(also: [setup.learned, setup.translation]) }
        }
        .onAppear {
            guard pool == nil, let fresh = model.memoryPool() else { return }
            pool = fresh
            let opening = MemorySetup.companion.opening(pool: fresh, remembered: model.memoryTable)
            setup = topic.map { fresh.dealing(setup: opening, deck: MemoryDeck.Topic(topic: $0)) } ?? opening
            #if DEBUG
            // UI-test hook: `-uitest-memory-faces pictures` deals the opened topic face up at once, for a screenshot of its cards.
            if let raw = UserDefaults.standard.string(forKey: "uitest-memory-faces"), let start = setup,
               let faces = MemoryFaces.allCases.first(where: { $0.name.lowercased() == raw.lowercased() }) {
                let open = fresh.seating(setup: fresh.facing(setup: start, faces: faces), count: 0)
                game = fresh.deal(setup: open, seed: 1)
            }
            #endif
        }
    }
}

/// One board in play, and its result once cleared, in the session's frame: its bar fills with the pairs found.
struct MemoryBoardView: View {
    let model: AppModel
    /// The drill this board's topic leads on to (`NextStep`).
    let next: NextStep.Practice?
    let practice: (Drill) -> Void
    let close: () -> Void
    let again: () -> Void
    /// Back to the setup, keeping this board's choices.
    let change: () -> Void

    @Environment(\.locale) private var locale
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.typeScale) private var typeScale
    @State private var game: MemoryGame
    @State private var hide: Task<Void, Never>?
    @State private var result: MemoryResult?
    @State private var record = false
    @State private var headerHeight: CGFloat = 0
    /// Per card index, how often it popped and shook (`MemoryCardFace.pop`, `.shake`).
    @State private var pops: [Int: Int] = [:]
    @State private var shakes: [Int: Int] = [:]
    /// The run of pairs called out over the board while it lasts (`MemoryEffect.Matched.run`).
    @State private var runCall: Int?
    @State private var runCallEnd: Task<Void, Never>?
    /// Bumped per confetti wave over a cleared board.
    @State private var confetti = 0

    init(model: AppModel, game: MemoryGame, next: NextStep.Practice?, practice: @escaping (Drill) -> Void, close: @escaping () -> Void, again: @escaping () -> Void, change: @escaping () -> Void) {
        self.model = model
        self.next = next
        self.practice = practice
        self.close = close
        self.again = again
        self.change = change
        _game = State(initialValue: game)
    }

    var body: some View {
        SessionScaffold(position: game.found.count + 1, total: game.cards.count / 2, outcomes: game.progress, showsMuteButton: true, onClose: close) {
            // why: the reader's size is the space offered, which a grid wider than it cannot stretch; a ScrollView's own size can.
            GeometryReader { space in
                let grid = grid(in: space.size)
                ScrollView {
                    VStack(spacing: Theme.spacing.lg) {
                        if game.players.count > 1 {
                            header
                                .onGeometryChange(for: CGFloat.self) { $0.size.height } action: { headerHeight = $0 }
                        }
                        LazyVGrid(columns: Array(repeating: GridItem(.fixed(CGFloat(grid.card)), spacing: Theme.spacing.sm),
                                                 count: Int(grid.columns)),
                                  spacing: Theme.spacing.sm) {
                            ForEach(game.cards.indices, id: \.self) { slot in
                                cell(Int(truncating: grid.slots[slot]), at: slot, in: grid)
                            }
                        }
                        .overlay { runBanner }
                    }
                    .frame(maxWidth: .infinity)
                    .opacity(result == nil ? 1 : 0.35)
                    .allowsHitTesting(result == nil)
                }
                .scrollBounceBehavior(.basedOnSize)
            }
            .overlay {
                if let result {
                    resultPanel(result)
                        .frame(maxWidth: 420)
                        .padding(Theme.spacing.lg)
                        .transition(.scale(scale: 0.8).combined(with: .opacity))
                }
            }
            .animation(reduceMotion ? nil : .bouncy, value: result != nil)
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

    /// The grid that fits the whole board in `space`, laid wide or upright (`MemoryGrid`), so no board scrolls while it is played.
    private func grid(in space: CGSize) -> MemoryGrid {
        let header = game.players.count > 1 ? headerHeight + Theme.spacing.lg : 0
        return MemoryGrid.companion.of(cards: Int32(game.cards.count), width: space.width, height: space.height - header, gap: Theme.spacing.sm)
    }

    // MARK: - Header

    /// The players' scores and whose turn it is, on a shared board.
    private var header: some View {
        VStack(spacing: Theme.spacing.sm) {
            HStack(spacing: Theme.spacing.sm) {
                ForEach(game.players.indices, id: \.self) { playerChip($0) }
            }
            if !game.finished {
                Text(game.goesAgain ? "memory.turn.again \(name(Int(game.turn)))" : "memory.turn \(name(Int(game.turn)))")
                    .font(Theme.typography.headline)
                    .foregroundStyle(MemoryGame.companion.ink(player: game.turn).color)
                    .id("\(game.turn) \(game.goesAgain)")
                    .transition(.push(from: .trailing))
            }
        }
    }

    private func playerChip(_ index: Int) -> some View {
        let current = index == Int(game.turn) && !game.finished
        let ink = MemoryGame.companion.ink(player: Int32(index))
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
        .foregroundStyle(current ? ink.label : ink.color)
        .padding(.vertical, Theme.spacing.xs)
        .frame(maxWidth: .infinity)
        .background(
            RoundedRectangle(cornerRadius: Theme.radius.tile, style: .continuous)
                .fill(ink.color.opacity(current ? 1 : 0))
        )
        .accessibilityElement(children: .combine)
    }

    /// A player's typed name, or "Player 2".
    private func name(_ index: Int) -> String {
        if let typed = game.players[index].name, !typed.isEmpty { return typed }
        return String(format: ChromeStrings.string("memory.player.default %lld", locale: locale), index + 1)
    }

    // MARK: - Cells

    private func cell(_ index: Int, at slot: Int, in grid: MemoryGrid) -> some View {
        let card = game.cards[index]
        let state = game.state(index: Int32(index))
        let scale = typeScale.map { CGFloat(grid.faceScale(type: $0)) } ?? 1
        return Button { reduce(MemoryIntent.Flip(index: Int32(index), atMillis: Date().epochMillis)) } label: {
            MemoryCardFace(face: card.face, look: game.look(index: Int32(index)), faceUp: game.faceUp(index: Int32(index)), finder: finder(index), scale: scale, back: game.turnInk?.color ?? Theme.colors.accent, pop: pops[index] ?? 0, shake: shakes[index] ?? 0)
                .frame(width: CGFloat(grid.card), height: CGFloat(grid.cardHeight))
        }
        .buttonStyle(ChipButtonStyle())
        .disabled(state == .found || game.finished)
        .accessibilityLabel(Text("a11y.memory.cell \(Int(grid.row(slot: Int32(slot)))) \(Int(grid.column(slot: Int32(slot))))"))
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
        guard game.faceUp(index: Int32(index)) else { return Text("a11y.memory.down") }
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
            .alsoInSystemBar(go: BarAction("memory.again", .again, action: again))
            if let next {
                NextStepButton(title: Text.concat(Text(verbatim: "\(next.drill.emoji) "), Text(next.drill.titleKey), Text(verbatim: " · "),
                                                  Text("trainer.sprosse \(next.sprosse.counted(locale))")),
                               opens: Int(next.opens)) { practice(next.drill) }
            }
            Button("memory.result.change", action: change)
                .controlSize(.large)
                .alsoInSystemBar(back: BarAction("memory.result.change", .back, action: change))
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
                // why: one announcement, as a second would cut the first off.
                let again = game.goesAgain
                    ? String(format: ChromeStrings.string("memory.turn.again %@", locale: locale), name(Int(matched.player))) : nil
                AccessibilityNotification.Announcement([said, again].compactMap(\.self).joined(separator: ". ")).post()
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
