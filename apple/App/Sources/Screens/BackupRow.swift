import SprossKern
import SwiftUI
import UniformTypeIdentifiers

/// Carrying the boxes across a reinstall or to another phone: the progress in every
/// language the learner has one — or in the one on screen — out to a file, and back in
/// (`AppModel+Backup`).
///
/// A picked file is read whole before anything is asked, so the confirmation only ever
/// stands over a restore that can land. A file that is no backup is read as a word list
/// (`WordListFile`) and offered as own words instead (`WordListImportSheet`).
struct BackupRow: View {
    let model: AppModel

    @State private var exportFile: BackupFile?
    /// The languages an export would carry — what the export button offers to narrow to.
    @State private var carried: [String] = []
    @State private var importing = false
    @State private var pending: StoredBoxes?
    @State private var failure: LocalizedStringKey?
    /// A word-list file past `WordListFile.LARGE_LINES`, held until the learner says to read it.
    @State private var largeFile: String?
    @State private var wordList: WordListImport?

    var body: some View {
        VStack(alignment: .leading, spacing: Theme.spacing.sm) {
            SettingTitle("settings.backup.title", icon: "archivebox")
            HStack(spacing: Theme.spacing.lg) {
                exportButton
                importButton
            }
            Text("settings.backup.hint")
                .font(Theme.typography.caption)
                .foregroundStyle(Theme.colors.textSecondary)
        }
        .task { carried = await model.backupLanguages() }
        .confirmationDialog("settings.backup.confirm \(pendingNames)",
                            isPresented: Binding(presenting: $pending), titleVisibility: .visible,
                            presenting: pending) { imported in
            Button("settings.backup.combine") {
                Task {
                    do { try await model.restore(imported) } catch { failure = "settings.backup.importFailed" }
                }
            }
            Button("common.cancel", role: .cancel) {}
        }
        .alert(failure ?? "", isPresented: Binding(presenting: $failure)) {
            Button("common.done", role: .cancel) {}
        }
        .largeWordListAlert($largeFile, read: readWordList)
        .paneSheet(item: $wordList) { WordListImportSheet(model: model, harvested: $0.words) }
    }

    // why: each picker hangs off its own button — two file panels on one view
    // leave one of them unable to present.
    private var exportButton: some View {
        exportControl
            .backupExporter($exportFile) { result in
                if case .failure = result { failure = "settings.backup.exportFailed" }
            }
    }

    /// A plain button while the file can only say one thing, a choice once the learner has
    /// a second language in the box: the whole box travels to a new phone, one language is
    /// what they hand to someone learning it.
    @ViewBuilder
    private var exportControl: some View {
        if let current = model.targetLanguage, carried.count > 1, carried.contains(current) {
            Menu {
                Button("settings.backup.exportOnly \(LanguageNames.native(current, catalog: model.catalog))") {
                    write(only: current)
                }
                Button("settings.backup.exportAll") { write(only: nil) }
            } label: {
                exportLabel
            }
            .menuStyle(.borderlessButton)
        } else {
            Button { write(only: nil) } label: { exportLabel }
                .buttonStyle(.plain)
        }
    }

    private var exportLabel: some View {
        LinkLabel("settings.backup.export", icon: "square.and.arrow.up", font: Theme.typography.subheadline)
    }

    /// The file the exporter then puts somewhere.
    private func write(only: String?) {
        Task {
            do {
                exportFile = try await BackupFile.taken(from: model, only: only)
            } catch {
                failure = "settings.backup.exportFailed"
            }
        }
    }

    private var importButton: some View {
        Button {
            importing = true
        } label: {
            LinkLabel("settings.backup.import", icon: "square.and.arrow.down", font: Theme.typography.subheadline)
        }
        .buttonStyle(.plain)
        .fileImporter(isPresented: $importing, allowedContentTypes: [.json] + WordListFiles.types) { result in
            Task { await read(result) }
        }
    }

    private var pendingNames: String {
        (pending?.boxes.keys.sorted() ?? [])
            .map { LanguageNames.native($0, catalog: model.catalog) }
            .joined(separator: ", ")
    }

    private func read(_ result: Result<URL, any Error>) async {
        guard case .success = result else { return }
        guard let text = WordListFiles.text(of: result) else { return failure = "settings.backup.importFailed" }
        if let backup = try? await model.readBackup(text) { return pending = backup }
        if Int(WordListFile.shared.lineCount(text: text)) > Int(WordListFile.shared.LARGE_LINES) { largeFile = text }
        else { readWordList(text) }
    }

    private func readWordList(_ text: String) {
        let found = model.harvest(fromFile: text)
        if found.isEmpty { failure = "settings.backup.importFailed" } else { wordList = WordListImport(words: found) }
    }
}

/// A word-list file's pairs, standing while the review sheet is up.
struct WordListImport: Identifiable {
    let id = UUID()
    let words: [HarvestWord]
}

/// The backup text as the exporter writes it, under the name it offers for it.
struct BackupFile: FileDocument {
    static let readableContentTypes: [UTType] = [.json]
    let text: String
    let name: String

    init(text: String, name: String) {
        self.text = text
        self.name = name
    }

    init(configuration: ReadConfiguration) throws {
        text = String(decoding: configuration.file.regularFileContents ?? Data(), as: UTF8.self)
        name = "Spross"
    }

    func fileWrapper(configuration: WriteConfiguration) throws -> FileWrapper {
        FileWrapper(regularFileWithContents: Data(text.utf8))
    }

    /// Every language's progress, or `only` that one's, under kern's name for it (`BoxBackup.fileName`).
    @MainActor
    static func taken(from model: AppModel, only: String?) async throws -> BackupFile {
        BackupFile(text: try await model.backupJSON(only: only),
                   name: BoxBackup.shared.fileName(only: only, nowEpochMillis: Date().epochMillis,
                                                   tzId: currentTzId()))
    }
}

extension View {
    /// The save sheet for a backup file, standing while `file` holds one.
    func backupExporter(_ file: Binding<BackupFile?>,
                        onCancellation: @escaping () -> Void = {},
                        onCompletion: @escaping (Result<URL, any Error>) -> Void) -> some View {
        fileExporter(isPresented: Binding(presenting: file), document: file.wrappedValue,
                     contentTypes: [.json], defaultFilename: file.wrappedValue?.name ?? "Spross",
                     onCompletion: onCompletion, onCancellation: onCancellation)
    }
}
