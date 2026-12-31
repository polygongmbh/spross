import Foundation

/// An FSRS rating of a multiple-choice pick; it travels from the watch to the phone by name.
enum ChoiceRating: String, Codable, Sendable {
    case again, hard, good, easy
}

/// Kern's `AnswerPace` figures and pace marks as the watch snapshot ships them (`WatchSnapshot.grading`),
/// for the wrist, which runs without kern.
/// The rating the schedule books is the phone's kern's, from the facts the answer event carries (`WatchAnswerEvent`);
/// the wrist reads the same figures for its recall pause and the pace mark it answers with at once.
struct ChoiceClock: Codable, Sendable, Equatable {
    var baseMs: Int
    var perCharMs: Int
    var slowFactor: Double
    var recallFactor: Double
    var quickMark: String
    var slowMark: String

    /// The Easy window over `chars` characters (`AnswerPace.easyMs`).
    private func easyMs(chars: Int) -> Int { baseMs + perCharMs * chars }

    /// How long a prompt stands alone before its options appear (`AnswerPace.recallPauseMs`).
    func recallPauseMs(promptChars: Int) -> Int { Int(Double(easyMs(chars: promptChars)) * recallFactor) }

    /// The rating kern books for this answer (`AnswerPace.rating`).
    func rating(correct: Bool, elapsedMs: Int, optionChars: Int) -> ChoiceRating {
        guard correct else { return .again }
        let easy = easyMs(chars: optionChars)
        if elapsedMs <= easy { return .easy }
        return Double(elapsedMs) <= Double(easy) * slowFactor ? .good : .hard
    }

    /// The mark a right pick wears for its pace (`AnswerPace.pace`).
    func mark(for rating: ChoiceRating) -> String? {
        switch rating {
        case .easy: return quickMark
        case .hard: return slowMark
        case .good, .again: return nil
        }
    }
}
