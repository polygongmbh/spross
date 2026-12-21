import Foundation

/// An FSRS rating of a multiple-choice pick; it travels from the watch to the phone by name.
enum ChoiceRating: String, Codable, Sendable {
    case again, hard, good, easy
}

/// Kern's `ChoiceGrading` figures and pace marks as the watch snapshot ships them (`WatchSnapshot.grading`),
/// for the wrist, which runs without kern.
/// The rating the schedule books is the phone's kern's, from the facts the answer event carries (`WatchAnswerEvent`);
/// the wrist reads the same figures for its recall pause and the pace mark it answers with at once.
struct ChoiceClock: Codable, Sendable, Equatable {
    var baseMs: Int
    var perCharMs: Int
    var easyFactor: Double
    var hardFactor: Double
    var quickMark: String
    var slowMark: String

    /// The reading window over `chars` characters.
    private func budgetMs(chars: Int) -> Int { baseMs + perCharMs * chars }

    /// How long a prompt stands alone before its options appear (`ChoiceGrading.recallPauseMs`).
    func recallPauseMs(promptChars: Int) -> Int { budgetMs(chars: promptChars) }

    /// The rating kern books for this answer (`ChoiceGrading.rating`).
    func rating(correct: Bool, elapsedMs: Int, optionChars: Int) -> ChoiceRating {
        guard correct else { return .again }
        let window = Double(budgetMs(chars: optionChars))
        if Double(elapsedMs) <= window * easyFactor { return .easy }
        return Double(elapsedMs) <= window * hardFactor ? .good : .hard
    }

    /// The mark a right pick wears for its pace (`ChoiceGrading.pace`).
    func mark(for rating: ChoiceRating) -> String? {
        switch rating {
        case .easy: return quickMark
        case .hard: return slowMark
        case .good, .again: return nil
        }
    }
}
