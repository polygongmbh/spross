import SwiftUI
import SprossKern

/// The words answered last, each with its latest answers: what the search screen
/// shows until something is typed. Which words and how many are kern's (`RecentReviews`).
struct RecentReviewsList: View {
    let model: AppModel
    let recent: [RecentReview]
    /// Hand an area back to the box, as a search hit does.
    let showInBox: (String) -> Void

    @State private var showsAll = false

    var body: some View {
        let glance = Int(RecentReviews.shared.GLANCE)
        ForEach(showsAll ? recent : Array(recent.prefix(glance)), id: \.card.id) { review in
            RecentReviewRow(model: model, review: review) { showInBox(review.card.area) }
        }
        if !showsAll, recent.count > glance {
            Button("box.recent.more") { showsAll = true }
                .secondaryAction()
        }
    }
}

/// The box's own row for the word, over a line of its log.
private struct RecentReviewRow: View {
    let model: AppModel
    let review: RecentReview
    let showInBox: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            BoxCardRow(model: model, card: review.card, showInBox: showInBox)
            HStack(alignment: .firstTextBaseline, spacing: Theme.spacing.sm) {
                HStack(spacing: Theme.spacing.xs) {
                    ForEach(Array(review.outcomes.enumerated()), id: \.offset) { _, outcome in
                        Text(verbatim: outcome.mark)
                            .fontWeight(.bold)
                            .foregroundStyle(Color(outcome.ink))
                            .accessibilityLabel(outcome.label)
                    }
                }
                facts.foregroundStyle(Theme.colors.textSecondary)
            }
            .font(Theme.typography.caption)
            .accessibilityElement(children: .combine)
            .padding(.horizontal, Theme.spacing.md)
            .padding(.bottom, Theme.spacing.sm)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(
            RoundedRectangle(cornerRadius: Theme.radius.control, style: .continuous)
                .fill(Theme.colors.surfaceTint)
        )
    }

    private var facts: Text {
        var parts = [
            Text(verbatim: relative(review.reviewedAtEpochMillis)),
            Text("home.tally.reviews \(Int(review.reviewCount))"),
        ]
        if review.isDue(nowEpochMillis: Date().epochMillis) {
            parts.append(Text("box.card.due"))
        } else if let due = review.dueAtEpochMillis?.int64Value {
            parts.append(Text("box.recent.next \(relative(due))"))
        }
        return parts.joined(separator: " · ") ?? Text(verbatim: "")
    }

    private func relative(_ epochMillis: Int64) -> String {
        Date(epochMillis: epochMillis)
            .formatted(.relative(presentation: .numeric).locale(model.knownLocale))
    }
}

private extension AnswerOutcome {
    /// Told apart by shape as well as by hue.
    var mark: String {
        switch self {
        case .right: "✓"
        case .almost: "≈"
        case .wrong: "✗"
        }
    }

    var label: LocalizedStringKey {
        switch self {
        case .right: "a11y.verdict.correct"
        case .almost: "a11y.verdict.almost"
        case .wrong: "a11y.verdict.wrong"
        }
    }
}
