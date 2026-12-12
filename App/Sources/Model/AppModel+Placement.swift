import Foundation
import SprossKern

// Placement: a new box starting grown, and the settings row that adjusts it (`docs/placement.md`).

/// What the learner chose for a box that does not exist yet: placed through `throughArea`
/// (none where nil). Nil as a whole means nobody asked — a launch, a restart, an import, a sync.
struct PlacementPick: Equatable {
    var throughArea: String?
}

/// One pair's join and the ladder over it, built once per pair: joining the catalog walks every card.
// why: unchecked — every stored value is immutable once built, so it may cross into the task that builds it.
final class PlacementPair: @unchecked Sendable {
    let source: String
    let target: String
    let cards: [Card]
    let ladder: PlacementLadder

    init(catalog: Catalog, source: String, target: String) {
        self.source = source
        self.target = target
        cards = catalog.join(source: source, target: target)
        ladder = PlacementLadder(cards: cards)
    }

    /// Off the main actor, like the join `activate` makes.
    static func build(catalog: Catalog, source: String, target: String) async -> PlacementPair {
        await Task.detached { PlacementPair(catalog: catalog, source: source, target: target) }.value
    }
}

extension AppModel {

    /// `state`, freshly opened, with the learner's pick applied.
    static func placed(_ state: BoxState, _ pick: PlacementPick) -> BoxState {
        BoxEngine.shared.place(state: state, throughArea: pick.throughArea, nowEpochMillis: Date().epochMillis)
    }

    /// Whether this device already holds a box for `target` — a target that has one switches as it always did,
    /// one without asks for a level first.
    func holdsBox(target: String) async -> Bool {
        await store.holds(target: target)
    }

    /// The settings row's adjustment: raising seeds, lowering takes back unanswered placed words (`BoxEngine.place`).
    func adjustPlacement(throughArea: String?) {
        mutate { $0 = BoxEngine.shared.place(state: $0, throughArea: throughArea, nowEpochMillis: Date().epochMillis) }
    }
}
