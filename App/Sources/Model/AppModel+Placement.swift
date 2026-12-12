import Foundation
import SprossKern

// Placement: a new box starting grown, and the settings row that adjusts it (`docs/placement.md`).

/// What the learner chose for a box that does not exist yet: placed through `throughArea`
/// (none where nil), then `startArea` queued (none where nil).
/// Nil as a whole means nobody asked — a launch, a restart, an import, a sync.
struct PlacementPick: Equatable {
    var throughArea: String?
    var startArea: String?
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
        ladder = PlacementLadder(cards: cards)
        naming = AreaNaming(catalog: catalog, source: source, ownTitle: "", ownSubtitle: nil)
    }

    /// The areas a placement through `throughArea` leaves, under the catalog's group titles.
    func startSections(after throughArea: String?) -> [PlacementStartSection] {
        let left = Set(ladder.areasAfter(throughArea: throughArea))
        return catalog.groups.compactMap { group in
            let areas = group.areas.filter { left.contains($0) }
            guard !areas.isEmpty else { return nil }
            // why: `BoxBrowser.sections`' title fallback, which needs the statistics of a box that does not exist yet.
            let title = group.titles[source] ?? group.titles[Catalog.companion.FALLBACK_SOURCE]
                ?? group.id.prefix(1).uppercased() + group.id.dropFirst()
            return PlacementStartSection(title: title, areas: areas)
        }
    }

    /// Off the main actor, like the join `activate` makes.
    static func build(catalog: Catalog, source: String, target: String) async -> PlacementPair {
        await Task.detached { PlacementPair(catalog: catalog, source: source, target: target) }.value
    }
}

extension AppModel {

    /// `state`, freshly opened, with the learner's pick applied: placed, then the area to start with queued.
    static func placed(_ state: BoxState, _ pick: PlacementPick) -> BoxState {
        let placed = BoxEngine.shared.place(state: state, throughArea: pick.throughArea,
                                            nowEpochMillis: Date().epochMillis)
        guard let area = pick.startArea else { return placed }
        return BoxEngine.shared.queue(state: placed,
                                      cardIds: BoxBrowser.shared.queueableCardIds(state: placed, area: area))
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
