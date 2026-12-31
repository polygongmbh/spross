import SwiftUI
import SprossKern

/// The box's own row for a recently answered word, over a compact line of its log.
/// Rendered directly in `BoxSearchView`'s `LazyVStack` so expanding the list stays lazy.
struct RecentReviewRow: View {
    let model: AppModel
    let review: RecentReview
    let showInBox: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            BoxCardRow(model: model, card: review.card, showInBox: showInBox, embedded: true)
            HStack(alignment: .firstTextBaseline, spacing: Theme.spacing.sm) {
                HStack(spacing: Theme.spacing.xs) {
                    ForEach(Array(review.outcomes.enumerated()), id: \.offset) { _, outcome in
                        Text(verbatim: outcome.mark)
                            .fontWeight(.bold)
                            .foregroundStyle(Color(outcome.ink))
                            .accessibilityLabel(outcome.label)
                    }
                }
                facts
                    .foregroundStyle(Theme.colors.textSecondary)
                    .lineLimit(1)
                    .truncationMode(.tail)
            }
            .font(Theme.typography.caption)
            .accessibilityElement(children: .combine)
            .padding(.horizontal, Theme.spacing.md)
            .padding(.bottom, Theme.spacing.xs + 2)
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
            .formatted(.relative(presentation: .numeric, unitsStyle: .abbreviated)
                .locale(model.knownLocale))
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
