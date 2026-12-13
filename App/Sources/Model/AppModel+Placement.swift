import Foundation
import SprossKern

// Placement: a new box starting grown, and the settings row that adjusts it (`docs/placement.md`).

/// What the learner chose for a box that does not exist yet: the check's `answers` booked as the reviews they were
/// (none where no check ran), placed through `throughArea` (none where nil),
/// then `startAreas` queued in the list's order (none where empty).
/// Nil as a whole means nobody asked — a launch, a restart, an import, a sync.
struct PlacementPick: Equatable {
    var throughArea: String?
    var startAreas: [String] = []
    var answers: [PlacementAnswer] = []
}

/// One catalog group's areas a placement leaves to start with.
struct PlacementStartSection {
    let title: String
    let areas: [String]
}

/// One pair's join, the ladder over it and its area names, built once per pair: joining the catalog walks every card.
// why: unchecked — every stored value is immutable once built, so it may cross into the task that builds it.
final class PlacementPair: @unchecked Sendable {
    let source: String
    let target: String
    let cards: [Card]
    let ladder: PlacementLadder
    let catalog: Catalog
    /// Area titles in the known language; the learner's own words are never placed, so they need no title here.
    let naming: AreaNaming

    init(catalog: Catalog, source: String, target: String) {
        self.source = source
        self.target = target
        self.catalog = catalog
        cards = catalog.join(source: source, target: target)
        ladder = PlacementLadder(cards: cards, groups: catalog.groups)
        naming = AreaNaming(catalog: catalog, source: source, ownTitle: "", ownSubtitle: nil)
    }

    /// The topic groups `level` adds, each with its icon, joined the way the known language lists them; nil for none.
    func addedGroups(_ level: PlacementLevel) -> String? {
        let titles = ladder.addedGroups(level: level).map { $0.label(source: source) }
        guard !titles.isEmpty else { return nil }
        let formatter = ListFormatter()
        formatter.locale = Locale(identifier: source)
        return formatter.string(from: titles)
    }

    /// `areas` under the catalog's group titles, in its order.
    func startSections(areas: [String]) -> [PlacementStartSection] {
        let left = Set(areas)
        return catalog.groups.compactMap { group in
            let areas = group.areas.filter { left.contains($0) }
            guard !areas.isEmpty else { return nil }
            return PlacementStartSection(title: group.title(source: source), areas: areas)
        }
    }

    /// Off the main actor, like the join `activate` makes.
    static func build(catalog: Catalog, source: String, target: String) async -> PlacementPair {
        await Task.detached { PlacementPair(catalog: catalog, source: source, target: target) }.value
    }
}

extension AppModel {

    /// `state`, freshly opened, with the learner's pick applied: placed, then the areas to start with queued (`BoxEngine.start`).
    static func placed(_ state: BoxState, _ pick: PlacementPick) -> BoxState {
        BoxEngine.shared.start(state: state, throughArea: pick.throughArea, startAreas: pick.startAreas,
                               answers: pick.answers, nowEpochMillis: Date().epochMillis)
    }

    /// Whether this device already holds a box for `target` — a target that has one switches as it always did,
    /// one without asks for a level first.
    func holdsBox(target: String) async -> Bool {
        await store.holds(target: target)
    }

    /// The settings row's adjustment: raising seeds, lowering takes back unanswered placed words,
    /// and the picked areas are queued (`BoxEngine.start`).
    func adjustPlacement(_ pick: PlacementPick) {
        mutate { $0 = AppModel.placed($0, pick) }
    }
}
