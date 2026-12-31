import SwiftUI
import SprossKern

/// What a memory game is played with: how many players and their names, then the faces, which bring their own words (`MemoryPool.facing`),
/// the two languages and the words.
/// The board is the largest the words fill in this window (`MemoryPool.fitted`), with larger ones to pick where they fit (`MemoryPool.boards`);
/// which faces, decks and languages there are is kern's.
struct MemorySetupView: View {
    let model: AppModel
    let pool: MemoryPool
    let window: CGSize?
    @Binding var setup: MemorySetup
    let play: (MemorySetup) -> Void

    @Environment(\.locale) private var locale
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    var body: some View {
        let game = pool.fitted(setup: setup, offered: offered)
        let boards = pool.boards(setup: setup, offered: offered)
        return Form {
            Section {
                LabeledContent("memory.setup.players") {
                    Picker("memory.setup.players", selection: seats) {
                        Text("memory.players.open").tag(0)
                        ForEach(1...Int(MemorySetup.companion.MAX_PLAYERS), id: \.self) { Text(verbatim: "\($0)").tag($0) }
                    }
                    .pickerStyle(.segmented)
                    .labelsHidden()
                }
                if setup.players.count > 1 {
                    ForEach(setup.players.indices, id: \.self) { playerRow($0) }
                }
            }
            Section {
                tiles { option in
                    MemoryFacesTile(title: facesKey(option),
                                    preview: pool.preview(setup: setup, faces: option) ?? [],
                                    selected: option == setup.faces) { faces.wrappedValue = option }
                        .disabled(!fillable.contains(option) && option != setup.faces)
                }
                if let game, !boards.isEmpty {
                    LabeledContent("memory.setup.size") {
                        Picker("memory.setup.size", selection: size(of: game)) {
                            ForEach(boards, id: \.self) { Text(verbatim: "\($0.cards)").tag($0) }
                        }
                        .pickerStyle(.segmented)
                        .labelsHidden()
                    }
                }
                languages
                Picker("memory.setup.deck", selection: deck) {
                    ForEach(pool.decks(setup: setup), id: \.self) { Text(verbatim: deckLabel($0)).tag($0) }
                }
                .pickerStyle(.wheel)
                .frame(height: Self.wheelHeight)
                .clipped()
            } header: {
                HStack {
                    Text("memory.setup.faces")
                    Spacer()
                    if let game, let best = best(game) { Text("memory.setup.best \(best)") }
                }
            } footer: {
                if game == nil { Text("memory.setup.short") }
            }
        }
        .safeAreaInset(edge: .bottom) {
            Button {
                if let game { play(game) }
            } label: {
                ActionLabel(key: "memory.setup.play", targetLocale: model.targetChromeLocale)
            }
            .buttonStyle(.borderedProminent)
            .controlSize(.large)
            .disabled(game == nil)
            .padding(Theme.spacing.lg)
        }
    }

    private func size(of game: MemorySetup) -> Binding<MemorySize> {
        Binding(get: { game.size },
                set: { setup = copy(size: $0) })
    }

    private var offered: [MemorySize] {
        let window = window ?? .zero
        return MemorySize.companion.offered(width: window.width, height: window.height, gap: Theme.spacing.sm)
    }

    /// Three rows of the words wheel: the picked one and one either side.
    private static let wheelHeight: CGFloat = 110

    /// The solo best time of `game`, as "1:23".
    private func best(_ game: MemorySetup) -> String? {
        guard game.players.count == 1, let ms = model.memoryBest(MemoryGames.shared.recordKey(setup: game)) else { return nil }
        return MemoryTime.text(ms)
    }

    // MARK: - Faces

    /// The three faces side by side, each its own tile; stacked at the accessibility text sizes, where three captions no longer fit a row.
    private func tiles(@ViewBuilder _ tile: @escaping (MemoryFaces) -> some View) -> some View {
        let layout = dynamicTypeSize.isAccessibilitySize
            ? AnyLayout(VStackLayout(spacing: Theme.spacing.sm))
            : AnyLayout(HStackLayout(alignment: .top, spacing: Theme.spacing.sm))
        return layout {
            ForEach(MemoryFaces.allCases, id: \.self) { tile($0) }
        }
        .padding(.vertical, Theme.spacing.xs)
    }

    /// The faces the picked words fill a board with; an open board leaves out those matching at sight.
    private var fillable: [MemoryFaces] {
        pool.faces(setup: setup)
    }

    private func facesKey(_ faces: MemoryFaces) -> LocalizedStringKey {
        switch faces {
        case .words: "memory.faces.words"
        case .wordsWithPictures: "memory.faces.wordsWithPictures"
        case .pictures: "memory.faces.pictures"
        }
    }

    // MARK: - Players

    private func playerRow(_ index: Int) -> some View {
        let placeholder = String(format: ChromeStrings.string("memory.player.default %lld", locale: locale), index + 1)
        return TextField(placeholder, text: Binding(
            get: { setup.players[index].name ?? "" },
            set: { name in
                var players = setup.players
                players[index] = MemoryPlayer(name: name)
                setup = copy(players: players)
            }
        ))
        .textInputAutocapitalization(.words)
    }

    // MARK: - Bindings

    private var seats: Binding<Int> {
        Binding(get: { Int(setup.seats) }, set: { setup = pool.seating(setup: setup, count: Int32($0)) })
    }

    private var faces: Binding<MemoryFaces> {
        Binding(get: { setup.faces }, set: { setup = pool.facing(setup: setup, faces: $0) })
    }

    private func deckLabel(_ deck: MemoryDeck) -> String {
        switch deck {
        case let topic as MemoryDeck.Topic: "\(topic.topic.emoji) \(ChromeStrings.string(topic.topic.titleKeyName, locale: locale))"
        case let area as MemoryDeck.Area: "\(model.areaEmoji(area.area)) \(model.areaTitle(area.area))"
        case is MemoryDeck.Met: ChromeStrings.string("memory.deck.met", locale: locale)
        case is MemoryDeck.Shaky: ChromeStrings.string("memory.deck.shaky", locale: locale)
        default: ChromeStrings.string("memory.deck.everything", locale: locale)
        }
    }

    /// The board's words and their translations, each a menu on one row; a board without translations hides theirs.
    private var languages: some View {
        HStack {
            languageMenu("memory.setup.language", picked: setup.learned) { setup = setup.learning(language: $0) }
            if setup.translated {
                Spacer()
                Image(systemName: "arrow.left.arrow.right").foregroundStyle(.secondary).accessibilityHidden(true)
                Spacer()
                languageMenu("memory.setup.translation", picked: setup.translation) { setup = setup.translating(language: $0) }
            }
        }
    }

    private func languageMenu(_ title: LocalizedStringKey, picked: String, pick: @escaping (String) -> Void) -> some View {
        Menu {
            Picker(title, selection: Binding(get: { picked }, set: pick)) {
                ForEach(pool.languages, id: \.self) { code in
                    Text(verbatim: LanguageNames.pickerRow(code, catalog: model.catalog)).tag(code)
                }
            }
        } label: {
            Text(verbatim: LanguageNames.tile(picked, catalog: model.catalog)).lineLimit(1).minimumScaleFactor(0.8)
        }
        .accessibilityLabel(Text(title))
        .accessibilityValue(Text(verbatim: LanguageNames.display(picked, catalog: model.catalog)))
    }

    private func copy(players: [MemoryPlayer]? = nil, size: MemorySize? = nil) -> MemorySetup {
        setup.doCopy(players: players ?? setup.players, learned: setup.learned, translation: setup.translation, faces: setup.faces,
                     size: size ?? setup.size, deck: setup.deck, benched: setup.benched, open: setup.open)
    }

    private var deck: Binding<MemoryDeck> {
        Binding(get: { setup.deck },
                set: { setup = pool.dealing(setup: setup, deck: $0) })
    }
}

extension MemoryTopic {
    /// What the topic is called in the words picker: its drill's own name where the two hold the same.
    var titleKeyName: String {
        switch self {
        case .peoples: "memory.topic.peoples"
        case .clock: "trainer.drill.numbers.exercise.clock"
        case .countries, .numbers, .calendar, .opposites: drill.titleKeyName
        }
    }
}

/// One choice of faces: a pair of small cards as the board would show them, over its name.
/// The preview is the caption's picture, so a screen reader hears the name and whether it is picked.
private struct MemoryFacesTile: View {
    let title: LocalizedStringKey
    let preview: [MemoryFace]
    let selected: Bool
    let pick: () -> Void

    @Environment(\.isEnabled) private var enabled

    var body: some View {
        Button(action: pick) {
            VStack(spacing: Theme.spacing.sm) {
                HStack(spacing: Theme.spacing.xs) {
                    ForEach(preview.indices, id: \.self) { MiniCard(face: preview[$0]) }
                }
                .accessibilityHidden(true)
                Text(title)
                    .font(Theme.typography.caption)
                    .foregroundStyle(selected ? Theme.colors.accent : Theme.colors.textPrimary)
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .padding(Theme.spacing.sm)
            .frame(maxWidth: .infinity)
            .contentShape(RoundedRectangle(cornerRadius: Theme.radius.tile, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: Theme.radius.tile, style: .continuous)
                    .strokeBorder(selected ? Theme.colors.accent : Theme.colors.separator, lineWidth: selected ? 2 : 1)
            )
        }
        .buttonStyle(.plain)
        .opacity(enabled ? 1 : 0.4)
        .accessibilityLabel(Text(title))
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}

/// A card of the preview pair, a few points wide: its picture over its word, as a turned card lies.
private struct MiniCard: View {
    let face: MemoryFace

    var body: some View {
        VStack(spacing: 2) { // card-parity: a preview card, scaled below every token
            if let emoji = face.emoji {
                Text(verbatim: emoji).font(.system(size: face.text == nil ? 20 : 13)) // card-parity: the picture is the face
                    .lineLimit(1)
                    .minimumScaleFactor(0.3)
            }
            if let text = face.text {
                Text(verbatim: text)
                    .font(.caption2)
                    .lineLimit(1)
                    .minimumScaleFactor(0.5)
            }
        }
        .foregroundStyle(Theme.colors.textPrimary)
        .padding(2) // card-parity: a preview card, scaled below every token
        .frame(width: 40, height: 52)
        .background(RoundedRectangle(cornerRadius: 6, style: .continuous).fill(Theme.colors.surfaceTint)) // card-parity: a preview card, scaled below every token
    }
}
