import Foundation
import SprossKern

/// The memory game's ties to the box: whether Home offers it, the pool it deals from,
/// and what a cleared board leaves behind (`MemoryGame`, `MemoryResult`).
///
/// The solo best times and the last dealt table live in UserDefaults, keyed by kern
/// (`MemoryResult.recordKey`, `MemorySetup.TABLE_KEY`): a game touches no card, so both belong to this device, not box state.
extension AppModel {
    /// Whether the memory card stands on Home: the box can deal the smallest board on its own (`MemoryPool.offered`).
    var memoryOffered: Bool {
        guard let box else { return false }
        return MemoryPool.companion.offered(box: box)
    }

    /// The pool a setup screen deals from, reaching into the catalog for players' other languages.
    func memoryPool() -> MemoryPool? {
        guard let box else { return nil }
        return MemoryPool.companion.of(catalog: catalog, box: box)
    }

    /// The solo best time kept under `key`, in milliseconds; nil before the first cleared board.
    func memoryBest(_ key: String) -> Int64? {
        (UserDefaults.standard.object(forKey: key) as? NSNumber)?.int64Value
    }

    /// The last dealt table (`MemorySetup.remembered`); nil before the first game.
    var memoryTable: String? {
        UserDefaults.standard.string(forKey: MemorySetup.companion.TABLE_KEY)
    }

    /// Keeps the table of a board just dealt, for the next setup to open on.
    func rememberMemoryTable(_ setup: MemorySetup) {
        UserDefaults.standard.set(setup.remembered, forKey: MemorySetup.companion.TABLE_KEY)
    }

    /// Books a cleared board: its pairs to today's streak, and its time where it beats the best.
    /// Returns whether the time is a new best.
    @discardableResult
    func finishMemory(_ result: MemoryResult) -> Bool {
        bookDrillAnswers(Int(result.dayAnswers))
        guard let key = result.recordKey, result.beats(bestMs: memoryBest(key).map { KotlinLong(value: $0) })
        else { return false }
        UserDefaults.standard.set(result.elapsedMs, forKey: key)
        return true
    }
}
