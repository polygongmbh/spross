import SwiftUI
import SprossKern

/// What a memory game is played with: how many players and their names, which words it is dealt from, the faces,
/// the one language the board's translations are in, and the board size.
/// Which sizes the words can fill is kern's (`MemoryPool.sizes`), as are the decks (`MemoryPool.areas`), the faces they fill (`MemoryPool.faces`)
/// and the translation languages (`MemoryPool.languages`).
struct MemorySetupView: View {
    let model: AppModel
    let pool: MemoryPool
    @Binding var setup: MemorySetup
    let play: () -> Void

    @Environment(\.locale) private var locale
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @State private var space: CGSize?

    var body: some View {
        let sizes = pool.sizes(deck: setup.deck, translation: setup.translation, faces: setup.faces, offered: offered)
        let playable = sizes.contains(setup.size)
        Form {
            Section("memory.setup.players") {
                Picker("memory.setup.players", selection: playerCount) {
                    ForEach(1...Int(MemorySetup.companion.MAX_PLAYERS), id: \.self) { Text(verbatim: "\($0)").tag($0) }
                }
                .pickerStyle(.segmented)
                if setup.players.count > 1 {
                    ForEach(setup.players.indices, id: \.self) { playerRow($0) }
                }
            }
            Section("memory.setup.faces") {
                Picker("memory.setup.deck", selection: deck) {
                    Text("memory.deck.met").tag(MemoryDeck.Met.shared as MemoryDeck)
                    Text("memory.deck.shaky").tag(MemoryDeck.Shaky.shared as MemoryDeck)
                    Text("memory.deck.everything").tag(MemoryDeck.Everything.shared as MemoryDeck)
                    Divider()
                    ForEach(pool.areas(setup: setup), id: \.self) { area in
                        Text(verbatim: "\(model.areaEmoji(area)) \(model.areaTitle(area))").tag(MemoryDeck.Area(area: area) as MemoryDeck)
                    }
                }
                .pickerStyle(.menu)
                facesTiles
                if setup.faces != .pictures {
                    Picker("memory.setup.translation", selection: translation) {
                        ForEach(pool.languages, id: \.self) { code in
                            Text(verbatim: LanguageNames.pickerRow(code, catalog: model.catalog)).tag(code)
                        }
                    }
                    .pickerStyle(.menu)
                }
            }
            Section {
                Picker("memory.setup.size", selection: size) {
                    ForEach(offered, id: \.self) { Text("memory.size.pairs \(Int($0.pairs))").tag($0) }
                }
                .pickerStyle(.segmented)
            } header: {
                Text("memory.setup.size")
            } footer: {
                if !playable {
                    Text("memory.setup.short")
                } else if setup.players.count == 1,
                          let best = model.memoryBest(MemoryGames.shared.recordKey(size: setup.size, faces: setup.faces)) {
                    Text("memory.setup.best \(MemoryTime.text(best))")
                }
            }
        }
        .onGeometryChange(for: CGSize.self) { $0.size } action: { space = $0 }
        // why: a foldable closing under a roomy board would leave no segment picked; it steps down to one offered.
        .onChange(of: offered, initial: true) { _, offered in setup = setup.within(offered: offered) }
        .safeAreaInset(edge: .bottom) {
            Button(action: play) {
                ActionLabel(key: "memory.setup.play", targetLocale: model.targetChromeLocale)
            }
            .buttonStyle(.borderedProminent)
            .controlSize(.large)
            .disabled(!playable)
            .padding(Theme.spacing.lg)
        }
    }

    /// The sizes this screen offers, measured as the board would have it: the same screen, less its margins and header.
    private var offered: [MemorySize] {
        guard let space else { return MemorySize.companion.offered(width: 0, height: 0, gap: 0) }
        return MemorySize.companion.offered(width: space.width - 2 * Theme.spacing.lg,
                                            height: space.height - 4 * Theme.spacing.lg,
                                            gap: Theme.spacing.sm)
    }

    // MARK: - Faces

    /// The three faces side by side, each over a pair as it would lie (`MemoryPool.preview`);
    /// stacked at the accessibility text sizes, where three captions no longer fit a row.
    private var facesTiles: some View {
        let layout = dynamicTypeSize.isAccessibilitySize
            ? AnyLayout(VStackLayout(spacing: Theme.spacing.sm))
            : AnyLayout(HStackLayout(alignment: .top, spacing: Theme.spacing.sm))
        let fillable = pool.faces(deck: setup.deck, translation: setup.translation)
        return layout {
            ForEach(MemoryFaces.allCases, id: \.self) { option in
                MemoryFacesTile(title: facesKey(option),
                                preview: pool.preview(translation: setup.translation, faces: option) ?? [],
                                selected: option == setup.faces) { faces.wrappedValue = option }
                    .disabled(!fillable.contains(option) && option != setup.faces)
            }
        }
        .padding(.vertical, Theme.spacing.xs)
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
                setup = setup.doCopy(players: players, translation: setup.translation, faces: setup.faces, size: setup.size, deck: setup.deck, benched: setup.benched)
            }
        ))
        .textInputAutocapitalization(.words)
    }

    // MARK: - Bindings

    private var playerCount: Binding<Int> {
        Binding(get: { setup.players.count }, set: { setup = setup.seating(count: Int32($0)) })
    }

    private var faces: Binding<MemoryFaces> {
        Binding(get: { setup.faces }, set: { setup = setup.doCopy(players: setup.players, translation: setup.translation, faces: $0, size: setup.size, deck: setup.deck, benched: setup.benched) })
    }

    private var translation: Binding<String> {
        Binding(get: { setup.translation },
                set: { setup = setup.doCopy(players: setup.players, translation: $0, faces: setup.faces, size: setup.size, deck: setup.deck, benched: setup.benched) })
    }

    private var deck: Binding<MemoryDeck> {
        Binding(get: { setup.deck },
                set: { setup = setup.doCopy(players: setup.players, translation: setup.translation, faces: setup.faces, size: setup.size, deck: $0, benched: setup.benched) })
    }

    private var size: Binding<MemorySize> {
        Binding(get: { setup.size }, set: { setup = setup.doCopy(players: setup.players, translation: setup.translation, faces: setup.faces, size: $0, deck: setup.deck, benched: setup.benched) })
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
