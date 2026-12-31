import Foundation
import SprossKern

// Searching the box. WHAT matches is Kern's rule (`BoxSearch`); this layer only
// supplies the area headings, which are a catalog lookup in the source language.

extension AppModel {

    /// Snapshot of box and localized area headings for scanning off the main actor.
    var searchSnapshot: (box: BoxState, areas: [SearchableArea])? {
        guard let box else { return nil }
        return (box, searchableAreas)
    }

    /// The words answered last, newest first — nil before a box exists.
    var recentReviews: [RecentReview]? {
        box.map { RecentReviews.shared.of(state: $0) }
    }

    /// The areas the browser lists, each under the heading the learner reads.
    private var searchableAreas: [SearchableArea] {
        areaNames.map { SearchableArea(area: $0, title: areaTitle($0)) }
    }

    /// Queue ONE word — what a search hit offers, where an area card queues a shelf.
    func queueCard(_ cardID: String) {
        guard box?.cards[cardID] != nil, scheduling(for: cardID) == nil,
              !isQueued(cardID)
        else { return }
        mutate { $0 = BoxEngine.shared.queue(state: $0, cardIds: [cardID], nowEpochMillis: Date().epochMillis) }
    }

    /// Waiting in the priority queue: queued, not yet met.
    func isQueued(_ cardID: String) -> Bool {
        box?.queued.contains(cardID) ?? false
    }
}
