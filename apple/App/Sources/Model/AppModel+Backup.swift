import Foundation
import SprossKern

/// Carrying the boxes across a reinstall or to another phone: one file with every
/// language in it (`BoxBackup`, `docs/snapshots.md`).
extension AppModel {
    /// The backup file's text — `only`, or every language, without what belongs to this
    /// device alone.
    func backupJSON(only: String? = nil) async throws -> String {
        try await store.exportJSON(only: only)
    }

    /// The languages an export would carry: a box the learner only ever opened is not one
    /// of them, so the export neither offers it nor lands it empty on the other phone.
    func backupLanguages() async -> [String] {
        await store.carriedLanguages()
    }

    /// The store a file carries, every card in it proven readable — or a throw, with
    /// nothing touched.
    func readBackup(_ json: String) async throws -> StoredBoxes {
        try await Task.detached { try BoxBackup.shared.decode(json: json) }.value
    }

    /// Merges the imported languages into the store, then re-opens the pair on screen from it,
    /// so the box drawn is the merged one and not the one held before.
    ///
    /// The pair it opens is the one the FILE names (`StoredBox.source`): the progress was
    /// made under that known language, and re-reading it under this device's would leave
    /// every own word written in the old one unpaired and untrained. A file from before the
    /// store recorded it names none, and the device's own setting stands.
    ///
    /// On a first run there is no pair on screen yet: the file's last-studied language
    /// becomes it, with `firstRunSource` standing in for a file that names no known
    /// language, and the onboarding it was picked from closes behind the restored box.
    func restore(_ imported: StoredBoxes, firstRunSource: String? = nil) async throws {
        try await store.restore(imported)
        guard let target = targetLanguage ?? imported.lastStudied() else { return }
        let restored = imported.boxes[target]?.source ?? firstRunSource ?? sourceLanguage
        await activate(source: restored, target: target)
    }
}
