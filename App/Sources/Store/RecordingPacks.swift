import BackgroundAssets
import Foundation
import System

/// Where the recordings live: in the bundle where the build carries `catalog/audio/` (Debug),
/// otherwise in one Apple-hosted asset pack per language, `audio-<lang>` (`scripts/audio/packs.py`).
/// A pack keeps the catalog-relative paths ("audio/de/words/hund.mp3"), so kern's paths resolve unchanged.
enum RecordingPacks {
    /// Whether this build bundles the recordings itself.
    // why: Release leaves the folder out of the product, so the answer holds for the life of the process.
    static let bundled: Bool = Bundle.main.url(forResource: "catalog", withExtension: nil)
        .map { FileManager.default.fileExists(atPath: $0.appending(path: "audio").path) } ?? false

    /// A file out of a downloaded pack; nil where its pack has not landed.
    static func contents(_ path: String) -> Data? {
        try? AssetPackManager.shared.contents(at: FilePath(path))
    }

    /// The on-device URL of a file in a downloaded pack; nil where its pack has not landed.
    static func url(_ path: String) -> URL? {
        try? AssetPackManager.shared.url(for: FilePath(path))
    }

    /// Downloads the packs of `langs` in order, skipping one already on the device;
    /// true when at least one is available afterwards.
    /// A failed download stays missing until the next call, and every surface speaks with the live voice meanwhile.
    static func fetch(_ langs: [String]) async -> Bool {
        guard !bundled else { return false }
        var available = false
        for lang in langs {
            do {
                let pack = try await AssetPackManager.shared.assetPack(withID: "audio-\(lang)")
                if #available(iOS 26.4, *) {
                    try await AssetPackManager.shared.ensureLocalAvailability(of: pack, requireLatestVersion: false)
                } else {
                    try await AssetPackManager.shared.ensureLocalAvailability(of: pack)
                }
                available = true
            } catch {
                continue
            }
        }
        return available
    }
}
