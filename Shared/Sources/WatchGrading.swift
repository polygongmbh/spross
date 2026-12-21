import Foundation

/// An FSRS rating as the watch knows it; it travels to the phone by name.
enum WatchRating: String, Codable, Sendable {
    case again, hard, good, easy
}

/// Kern's `ChoiceGrading` figures as the snapshot ships them (`WatchSnapshot.grading`).
/// The rating the schedule books is the phone's kern's, from the facts the answer event carries
/// (`WatchAnswerEvent`); the wrist reads the same figures for its recall pause
/// and for the haptic and speed mark it answers with at once.
struct WatchGrading: Codable, Sendable, Equatable {
    var baseMs: Int
    var perCharMs: Int
    var easyFactor: Double
    var hardFactor: Double

    /// The reading window over `chars` characters.
    private func budgetMs(chars: Int) -> Int { baseMs + perCharMs * chars }

    /// How long a prompt stands alone before its options appear (`ChoiceGrading.recallPauseMs`).
    func recallPauseMs(promptChars: Int) -> Int { budgetMs(chars: promptChars) }

    /// The rating kern books for this answer (`ChoiceGrading.rating`), for the wrist's own feedback.
    func rating(correct: Bool, elapsedMs: Int, optionChars: Int) -> WatchRating {
        guard correct else { return .again }
        let window = Double(budgetMs(chars: optionChars))
        if Double(elapsedMs) <= window * easyFactor { return .easy }
        return Double(elapsedMs) <= window * hardFactor ? .good : .hard
    }
}
