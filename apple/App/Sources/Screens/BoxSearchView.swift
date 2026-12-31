import SwiftUI
import SprossKern

/// The box, reached by typing instead of by folding: one query over every word
/// it holds — both languages, headwords and the forms they accept — and over
/// the area headings. Until something is typed it lists the words reviewed last.
///
/// The two result kinds offer different things, so they act differently. An area
/// is a shelf: choosing it hands the box back the area to unfold and steps
/// aside. A word is itself: it can be heard, and if it is still unqueued it can
/// be queued right here, without taking the whole area along — and its long press
/// carries the area back too, for the learner who came to READ the word rather
/// than to queue it.
struct BoxSearchView: View {
    let model: AppModel
    /// Hand an area back to the box, which unfolds it and scrolls it into reach.
    let reveal: (String) -> Void

    @Environment(\.dismiss) private var dismiss
    @State private var query = ""
    @State private var results: BoxSearchResults?
    @State private var recent: [RecentReview]?
    @State private var showsAllRecent = false
    @State private var writingOwnWord = false
    /// Set once a word has been written; the box is then sent to the area holding it.
    @State private var wrote = false

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                SearchField(placeholder: "box.search.placeholder", text: $query)
                    .barAwarePadding(.horizontal, Theme.spacing.xl)
                    .padding(.bottom, Theme.spacing.lg)
                ScrollView {
                    LazyVStack(alignment: .leading, spacing: Theme.spacing.sm) {
                        content
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .barAwarePadding(.horizontal, Theme.spacing.xl)
                    .padding(.bottom, Theme.spacing.xl)
                }
            }
            .padding(.top, Theme.spacing.lg)
            .background(Theme.colors.background.ignoresSafeArea())
            .navigationTitle("box.search.button")
            .navigationBarTitleDisplayMode(.inline)
            .presentationActions(confirm: BarAction("common.done", .done) { dismiss() })
        }
        .tint(Theme.colors.accent)
        // why: recent reviews depend only on the box snapshot, never on the typed query —
        // caching them avoids recomputing `RecentReviews.of` on every keystroke.
        .task(id: model.box.map(ObjectIdentifier.init)) {
            recent = model.recentReviews ?? []
        }
        // why: searching off the main actor, a beat behind typing — scanning every card
        // synchronously per keystroke blocks the text field, and queuing a hit redraws
        // its row without needing a re-scan.
        .task(id: query) {
            let typed = query.trimmingCharacters(in: .whitespaces)
            if typed.isEmpty {
                results = nil
                return
            }
            try? await Task.sleep(for: .milliseconds(Int(BoxSearch.shared.SETTLE_MILLIS)))
            guard !Task.isCancelled, let snapshot = model.searchSnapshot else { return }
            let found = await Task.detached(priority: .userInitiated) {
                BoxSearch.shared.search(state: snapshot.box, areas: snapshot.areas, query: typed)
            }.value
            guard !Task.isCancelled else { return }
            results = found
        }
        // why: the reveal waits for the form to be gone — two sheets closing at
        // once leaves the box scrolling behind one of them.
        .paneSheet(isPresented: $writingOwnWord, onDismiss: sendToTheNewWord) {
            OwnWordFormView(model: model, seed: .query(query)) { _ in wrote = true }
        }
    }

    /// The written word lists in the Box's own-content section, so that is where the
    /// box is sent — named by the own area, which is the one name both screens share.
    private func sendToTheNewWord() {
        guard wrote else { return }
        reveal(model.ownArea)
        dismiss()
    }

    @ViewBuilder
    private var content: some View {
        if let results, !results.isEmpty {
            if !results.areas.isEmpty {
                if results.headed { heading("box.search.areas") }
                ForEach(results.areas, id: \.area) { match in
                    areaRow(match.area)
                }
            }
            if !results.cards.isEmpty {
                if results.headed { heading("box.search.words") }
                ForEach(results.cards) { card in
                    BoxCardRow(
                        model: model, card: card,
                        queue: { model.queueCard(card.id) },
                        // why: a word found by typing is shown alone, so the shelf it
                        // belongs to — and everything it would have been read beside —
                        // is one long press away.
                        showInBox: { reveal(card.area); dismiss() }
                    )
                }
            }
        } else if results != nil {
            // A box with no answer is where the learner's own words come from:
            // they have just proved the catalog has none for what they need.
            VStack(alignment: .leading, spacing: Theme.spacing.lg) {
                Text("box.search.nothing \(query)")
                    .font(Theme.typography.body)
                    .foregroundStyle(Theme.colors.textSecondary)
                Button("box.search.writeOwn \(query)") { writingOwnWord = true }
                    .secondaryAction()
            }
            .padding(.top, Theme.spacing.lg)
        } else if let recent, !recent.isEmpty {
            let glance = Int(RecentReviews.shared.GLANCE)
            heading("box.recent.heading")
            ForEach(showsAllRecent ? recent : Array(recent.prefix(glance)), id: \.card.id) { review in
                RecentReviewRow(model: model, review: review) {
                    reveal(review.card.area)
                    dismiss()
                }
            }
            if !showsAllRecent, recent.count > glance {
                Button("box.recent.more") { showsAllRecent = true }
                    .secondaryAction()
            }
        } else if recent != nil {
            Text("box.search.hint")
                .font(Theme.typography.subheadline)
                .foregroundStyle(Theme.colors.textSecondary)
                .padding(.top, Theme.spacing.lg)
        }
    }

    private func heading(_ key: LocalizedStringKey) -> some View {
        Text(key)
            .font(Theme.typography.caption)
            .foregroundStyle(Theme.colors.textSecondary)
            .textCase(.uppercase)
            .padding(.top, Theme.spacing.sm)
    }

    /// An area hit carries its own progress, so the learner can tell a shelf
    /// they have worked from one they have not before choosing it.
    private func areaRow(_ area: String) -> some View {
        let stats = model.areaStats(area)

        return Button {
            reveal(area)
            dismiss()
        } label: {
            HStack(alignment: .top, spacing: Theme.spacing.sm) {
                AreaChip(emoji: model.areaEmoji(area), name: model.areaTitle(area),
                         stats: stats)
                Image(systemName: "chevron.right")
                    .font(.caption2)
                    .foregroundStyle(Theme.colors.textSecondary)
                    .padding(.top, Theme.spacing.sm)
            }
            .padding(Theme.spacing.lg)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(
                RoundedRectangle(cornerRadius: Theme.radius.tile, style: .continuous)
                    .fill(Theme.colors.surface)
            )
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}
