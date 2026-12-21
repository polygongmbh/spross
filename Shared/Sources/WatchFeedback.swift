import Foundation
#if os(watchOS)
import WatchKit
#endif

/// What an answer's rating LOOKS and FEELS like on the wrist.
///
/// The watch derives its FSRS rating rather than asking for one
/// (`WatchGrading`), and it marks what earned the higher ratings — speed —
/// rather than naming a grade: a bolt says why it came, where a grade's name
/// would leave that a guess. The haptic says the coarser thing the wrist
/// already knows: that went well, or it did not.
enum WatchFeedback {

    /// A right answer's pace: a bolt for Easy, an hourglass for Hard; Good, the
    /// usual pace, has the green tile alone, and a miss the red.
    static func speedMark(forRating rating: WatchRating) -> String? {
        switch rating {
        case .easy: return "⚡"
        case .hard: return "⏳"
        case .good, .again: return nil
        }
    }

    #if os(watchOS)
    /// Correct or not, in the hand. A right answer comes all the time, so it is
    /// the lightest tap there is (`.click`, also the quietest) for every
    /// affirming rating — the speed mark is the finer channel. A miss is the rare
    /// event and gets `.retry`, the gentler of the two types that mean a miss —
    /// `.failure` buzzes harder than a quiz slip deserves.
    static func haptic(forRating rating: WatchRating) -> WKHapticType {
        rating == .again ? .retry : .click
    }
    #endif
}
