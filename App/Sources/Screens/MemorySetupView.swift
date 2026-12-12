import SwiftUI
import SprossKern

/// What a memory game is played with: how many players and their names, the faces,
/// the one language the board's translations are in, and the board size.
/// Which sizes the words can fill is kern's (`MemoryPool.sizes`), as are the translation languages (`MemoryPool.languages`).
struct MemorySetupView: View {
    let model: AppModel
    let pool: MemoryPool
    @Binding var setup: MemorySetup
    let play: () -> Void

    @Environment(\.locale) private var locale

    var body: some View {
        let sizes = pool.sizes(translation: setup.translation, faces: setup.faces)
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
                Picker("memory.setup.faces", selection: faces) {
                    ForEach(MemoryFaces.allCases, id: \.self) { Text(facesKey($0)).tag($0) }
                }
                .pickerStyle(.inline)
                .labelsHidden()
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
                    ForEach(MemorySize.allCases, id: \.self) { Text("memory.size.pairs \(Int($0.pairs))").tag($0) }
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
        .safeAreaInset(edge: .bottom) {
            Button(action: play) {
                ActionLabel(key: "memory.setup.play", targetLocale: model.targetChromeLocale)
            }
            .buttonStyle(PrimaryButtonStyle())
            .disabled(!playable)
            .padding(Theme.spacing.lg)
        }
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
                setup = setup.doCopy(players: players, translation: setup.translation, faces: setup.faces, size: setup.size)
            }
        ))
        .textInputAutocapitalization(.words)
    }

    // MARK: - Bindings

    private var playerCount: Binding<Int> {
        Binding(get: { setup.players.count }, set: { setup = setup.seating(count: Int32($0)) })
    }

    private var faces: Binding<MemoryFaces> {
        Binding(get: { setup.faces }, set: { setup = setup.doCopy(players: setup.players, translation: setup.translation, faces: $0, size: setup.size) })
    }

    private var translation: Binding<String> {
        Binding(get: { setup.translation },
                set: { setup = setup.doCopy(players: setup.players, translation: $0, faces: setup.faces, size: setup.size) })
    }

    private var size: Binding<MemorySize> {
        Binding(get: { setup.size }, set: { setup = setup.doCopy(players: setup.players, translation: setup.translation, faces: setup.faces, size: $0) })
    }
}
