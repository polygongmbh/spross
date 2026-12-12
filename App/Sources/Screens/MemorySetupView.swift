import SwiftUI
import SprossKern

/// What a memory game is played with: how many players, each one's name and languages,
/// the faces and the board size. Which sizes the words can fill is kern's (`MemoryPool.sizes`),
/// as is a new player's default pair (`MemorySetup.seating`).
struct MemorySetupView: View {
    let model: AppModel
    let pool: MemoryPool
    @Binding var setup: MemorySetup
    let play: () -> Void

    @Environment(\.locale) private var locale

    var body: some View {
        let sizes = pool.sizes(players: setup.players, faces: setup.faces)
        let playable = sizes.contains(setup.size)
        Form {
            Section("memory.setup.players") {
                Picker("memory.setup.players", selection: playerCount) {
                    ForEach(1...Int(MemorySetup.companion.MAX_PLAYERS), id: \.self) { Text(verbatim: "\($0)").tag($0) }
                }
                .pickerStyle(.segmented)
                if setup.players.count > 1 {
                    ForEach(setup.players.indices, id: \.self) { playerRows($0) }
                }
            }
            Section("memory.setup.faces") {
                Picker("memory.setup.faces", selection: faces) {
                    ForEach(MemoryFaces.allCases, id: \.self) { Text(facesKey($0)).tag($0) }
                }
                .pickerStyle(.inline)
                .labelsHidden()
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

    @ViewBuilder
    private func playerRows(_ index: Int) -> some View {
        let player = setup.players[index]
        let placeholder = String(format: ChromeStrings.string("memory.player.default %lld", locale: locale), index + 1)
        TextField(placeholder, text: Binding(
            get: { player.name ?? "" },
            set: { update(index, name: $0, source: player.source, target: player.target) }
        ))
        .textInputAutocapitalization(.words)
        languagePicker("memory.player.known", selection: Binding(
            get: { player.source },
            set: { update(index, name: player.name, source: $0, target: player.target) }
        ))
        languagePicker("memory.player.learning", selection: Binding(
            get: { player.target },
            set: { update(index, name: player.name, source: player.source, target: $0) }
        ))
    }

    private func languagePicker(_ title: LocalizedStringKey, selection: Binding<String>) -> some View {
        Picker(title, selection: selection) {
            ForEach(languages, id: \.self) { code in
                Text(verbatim: LanguageNames.pickerRow(code, catalog: model.catalog)).tag(code)
            }
        }
        .pickerStyle(.menu)
    }

    private var languages: [String] {
        (model.catalog?.languages.keys).map { Array($0).sorted() } ?? []
    }

    private func update(_ index: Int, name: String?, source: String, target: String) {
        var players = setup.players
        players[index] = MemoryPlayer(name: name, source: source, target: target)
        setup = setup.doCopy(players: players, faces: setup.faces, size: setup.size)
    }

    // MARK: - Bindings

    private var playerCount: Binding<Int> {
        Binding(get: { setup.players.count }, set: { setup = setup.seating(count: Int32($0)) })
    }

    private var faces: Binding<MemoryFaces> {
        Binding(get: { setup.faces }, set: { setup = setup.doCopy(players: setup.players, faces: $0, size: setup.size) })
    }

    private var size: Binding<MemorySize> {
        Binding(get: { setup.size }, set: { setup = setup.doCopy(players: setup.players, faces: setup.faces, size: $0) })
    }
}
