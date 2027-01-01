import SwiftUI
import SprossKern

/// One word as the box lists it: its picture, the target citation over the word
/// the learner already knows, and its standing. The row itself is the audio
/// control — no speaker icon competing with the unsuspend/queue controls and the
/// phrase text for width; tapping anywhere plain speaks it (`pronounceOnTap`,
/// shared with the produce-narration lines in `SessionView+Audio`). The one
/// exception is a crossed-out speaker beside a word neither a recording nor
/// the device's voice can say — there the tap does nothing, and the row must
/// not promise otherwise.
///
/// `queue` and `showInBox` are the row's two variations, and both belong to the
/// search: a hit was reached by name rather than off a shelf, so it is the one
/// place the word can be queued alone and the one place its shelf is worth
/// jumping to. Where a word can be queued on its own —
/// a search hit, which the learner went looking for by name — the "new" badge
/// gives its place to that offer, and a word already queued there answers
/// with a tappable tray icon of its own, taking it back out the same way it
/// went in. In the area list the shelf's own control does both instead
/// (`BoxAreaSection.queueControl`): a queued row states so with the same tray
/// icon, plain rather than tappable.
///
/// A long press opens everything that can be done to the word (`BoxRowMenu`);
/// the entries that need a screen of their own hand one back here to raise.
struct BoxCardRow: View {
    let model: AppModel
    let card: Card
    var queue: (() -> Void)?
    /// Handed on to the long-press menu, where a search hit earns its jump to the
    /// shelf it lives on (`BoxRowMenu.showInBox`).
    var showInBox: (() -> Void)?
    /// True inside a taller container (`RecentReviewRow`) that draws the shared background itself.
    var embedded = false

    /// The sheet the long-press menu asked for, if any (`BoxRowMenu`).
    @State private var sheet: BoxRowSheet?
    @State private var rowWidth: CGFloat = 0

    @Environment(\.locale) private var locale

    var body: some View {
        // why: the long-press preview unfolds the row in place onto the details
        // the collapsed row has no width for — keeping the same leading layout as
        // `RecentReviewRow`. An embedded row always supplies a solid preview surface.
        if wordCard.hasDetails || embedded {
            row.contextMenu { menu } preview: { preview }
        } else {
            row.contextMenu { menu }
        }
    }

    private var menu: some View {
        BoxRowMenu(model: model, card: card, open: { sheet = $0 }, showInBox: showInBox)
    }

    /// What the long press unfolds onto beyond the collapsed row: extra source
    /// meanings, plural and noun class, remaining non-plural family, catalog note,
    /// and how long the word keeps.
    private struct WordCard {
        var sourceLine: String
        var grammar: String?
        var alternates: String?
        var note: String?
        /// Whole days the word keeps (`CardGrowth.lastsDays`), absent for an untouched word.
        var lasts: Int?
        var hasDetails: Bool

        var hasBottomLines: Bool { grammar != nil || alternates != nil || note != nil || lasts != nil }
    }

    private var wordCard: WordCard {
        let details = model.box.map { BoxBrowser.shared.wordDetails(state: $0, card: card) }
            ?? SprossKern.wordDetails(card: card, settled: false)
        let grammar = CardDisplay.grammarLine(plural: details.plural, nounClass: details.nounClass, locale: locale)
        let alternates = CardDisplay.alsoLine(details.alternates, locale: locale)
        let note = details.note
        let lasts = model.cardGrowth(card.id)?.lastsDays?.intValue
        return WordCard(
            sourceLine: ([card.source.text] + details.sourceTeaches).joined(separator: " / "),
            grammar: grammar,
            alternates: alternates,
            note: note,
            lasts: lasts,
            hasDetails: grammar != nil || alternates != nil || note != nil || lasts != nil || !details.sourceTeaches.isEmpty
        )
    }

    /// The row unfolded in place at its own width, mirroring `RecentReviewRow`:
    /// unwrapped citation and meanings over grammar, remaining family, note, and retention.
    private var preview: some View {
        let word = wordCard
        let pronounce = model.pronounceAction(
            for: card.target.text, lang: card.target.lang,
            article: CardDisplay.spokenArticle(of: card.target, shown: card.target.text)
        )
        return VStack(alignment: .leading, spacing: 0) {
            rowContent(pronounce: pronounce, expanded: true)
                .padding(.horizontal, Theme.spacing.md)
                .padding(.top, Theme.spacing.xs + 2)
                .padding(.bottom, word.hasBottomLines ? Theme.spacing.xs : Theme.spacing.xs + 2)
            if word.hasBottomLines {
                VStack(alignment: .leading, spacing: Theme.spacing.xs) {
                    if let grammar = word.grammar {
                        Text(grammar)
                            .font(Theme.typography.caption)
                            .foregroundStyle(Theme.colors.textSecondary)
                    }
                    if let alternates = word.alternates {
                        Text(alternates)
                            .font(Theme.typography.caption)
                            .foregroundStyle(Theme.colors.textSecondary)
                    }
                    if let note = word.note {
                        Text(note)
                            .font(Theme.typography.caption)
                            .italic()
                            .foregroundStyle(Theme.colors.textSecondary)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    if let lasts = word.lasts {
                        Text("box.card.lasts \(lasts)")
                            .font(Theme.typography.caption)
                            .foregroundStyle(Theme.colors.textSecondary)
                    }
                }
                .padding(.horizontal, Theme.spacing.md)
                .padding(.bottom, Theme.spacing.sm)
            }
        }
        .frame(width: rowWidth > 0 ? rowWidth : nil, alignment: .leading)
        .background(Theme.colors.surfaceTint)
    }

    @ViewBuilder
    private func sheetBody(_ which: BoxRowSheet) -> some View {
        switch which {
        case .report:
            // No typed answer to carry: nothing was being answered here, so a report
            // already on file keeps the answer it was filed with.
            ReportIssueSheet(model: model, card: card, learnerInput: "")
        case .ownFrom:
            OwnWordFormView(model: model, seed: .card(card))
        case .editOwnWord:
            if let word = model.ownWord(card.id) {
                OwnWordFormView(model: model, seed: .editing(word))
            }
        }
    }

    @ViewBuilder
    private var row: some View {
        let pronounce = model.pronounceAction(
            for: card.target.text, lang: card.target.lang,
            article: CardDisplay.spokenArticle(of: card.target, shown: card.target.text)
        )

        rowContent(pronounce: pronounce, expanded: false)
            .padding(.horizontal, Theme.spacing.md)
            .padding(.top, Theme.spacing.xs + 2)
            .padding(.bottom, embedded ? 0 : Theme.spacing.xs + 2)
            .background {
                // why: standalone search hits match the tile radius of sibling rows;
                // rows inside a panel draw concentrically against that panel's corners.
                if !embedded {
                    if queue != nil {
                        RoundedRectangle(cornerRadius: Theme.radius.tile, style: .continuous)
                            .fill(Theme.colors.surfaceTint)
                    } else {
                        ConcentricRectangle(corners: .concentric(minimum: .fixed(Theme.radius.control)), isUniform: true)
                            .fill(Theme.colors.surfaceTint)
                    }
                }
            }
            .onGeometryChange(for: CGFloat.self) { $0.size.width } action: { rowWidth = $0 }
            .contentShape(.contextMenuPreview, RoundedRectangle(cornerRadius: queue != nil ? Theme.radius.tile : Theme.radius.control, style: .continuous))
            .saysOnTap(pronounce)
            .paneSheet(item: $sheet) { sheetBody($0) }
    }

    private func rowContent(pronounce: (() -> Void)?, expanded: Bool) -> some View {
        let labelStack = VStack(alignment: .leading, spacing: 2) {
            // Exposure surfaces render the TARGET side first (`Card.pairLine`).
            HStack(spacing: Theme.spacing.xs) {
                citation
                    .lineLimit(expanded ? nil : 1)
                // why: `pronounce` is nil for exactly the words neither a
                // recording nor the device's own voice can say — the one
                // state where the row's tap-to-speak does nothing, so it is
                // the one that needs to say so.
                if pronounce == nil {
                    Image(systemName: "speaker.slash")
                        .font(.caption2)
                        .foregroundStyle(Theme.colors.textSecondary)
                        .accessibilityHidden(true)
                }
            }
            Text(expanded ? wordCard.sourceLine : card.source.text)
                .font(Theme.typography.caption)
                .foregroundStyle(Theme.colors.textSecondary)
                .lineLimit(expanded ? nil : 1)
        }

        return HStack(spacing: Theme.spacing.md) {
            Text(card.displayEmoji)
                .font(.title3)
                .accessibilityHidden(true)
            if expanded {
                labelStack
            } else {
                // why: the word's two lines are the one element that speaks, its paused and
                // reported marks folded in as its value; the row's unsuspend and queue
                // controls stay elements of their own beside it.
                labelStack
                    .accessibilityElement(children: .combine)
                    .accessibilityValue(markings)
                    .pronounceOnTap(pronounce)
            }
            Spacer(minLength: Theme.spacing.sm)
            // why: standing apart from `standing` on purpose — a report says
            // nothing about where the word stands, and a reported word keeps
            // whatever badge it had.
            if model.reportedIssue(for: card.id) != nil {
                Text(verbatim: "🚩")
                    .accessibilityHidden(true)
            }
            standing
        }
    }

    /// The row's 💤 and 🚩 in words, spoken as the word's own value.
    private var markings: Text {
        var parts: [Text] = []
        if case .suspended = onEnum(of: model.cardRowState(card.id, queueOffered: queue != nil)) {
            parts.append(Text("a11y.box.card.suspended"))
        }
        if model.reportedIssue(for: card.id) != nil { parts.append(Text("a11y.report.reported")) }
        return parts.joined(separator: ", ") ?? Text(verbatim: "")
    }

    /// The citation form, with its article in the gender's own color — the same
    /// mark the card face wears (`QuestionCardView.headlineText`) and the same one
    /// the Android rows already draw, so a word does not lose its gender just
    /// because it is being listed instead of asked. Where the box hands over no
    /// article — a genderless target, or a rotated synonym the card's article
    /// would mislabel — the line is simply the word, uncolored.
    private var citation: Text {
        let word = Text(card.target.text)
            .font(Theme.typography.body)
            .foregroundStyle(Theme.colors.textPrimary)
        guard let article = CardDisplay.articleLabel(of: card.target, shown: card.target.text)
        else { return word }
        return .concat(
            Text(verbatim: articledForm(article: article.text, form: ""))
                .font(Theme.typography.body)
                .foregroundStyle(Theme.genderColor(article.gender)),
            word
        )
    }

    /// The row's right edge, drawn. WHICH of the five things a row has to state
    /// is the box's ruling (`BoxBrowser.cardRowState`) — including that an
    /// unexposed card states nothing at all, since in a shelf of unstarted words
    /// a "Neu" badge would be most of the rows and its capsule was what pushed
    /// the phrase text into truncation. The icons, the pill and the capsule are
    /// this row's own.
    @ViewBuilder
    private var standing: some View {
        switch onEnum(of: model.cardRowState(card.id, queueOffered: queue != nil)) {
        case .suspended:
            Text(verbatim: "💤")
                .accessibilityHidden(true)
            Button("box.card.unsuspend") {
                model.setSuspended(cardID: card.id, suspended: false)
            }
            .pill(Theme.colors.accent)
        case .queueOffered:
            if let queue {
                QueueButton(direction: .in, label: "box.card.queue", action: queue)
            }
        case .queued(let queued):
            if queued.removalOffered {
                // Direct tap, no confirmation: nothing has been studied yet, so taking a
                // queued word back out costs it nothing (mirrors "box.card.unsuspend"'s own direct tap).
                QueueButton(direction: .out, label: "box.card.unqueue") {
                    model.unqueue(cardID: card.id)
                }
            } else {
                // A pill, not an icon: a bare tray glyph reads as a control here too,
                // and this one has none — the shelf's own takes the whole queue out.
                Text("box.card.queued").pill(Theme.colors.accent)
            }
        case .plain:
            EmptyView()
        case .standing(let standing):
            StageBadge(stage: standing.stage, growth: Color(standing.swatch))
        }
    }
}

/// Which way a word is moving between the shelf and the round it is queued for.
enum QueueDirection {
    case `in`
    case out
}

/// The tap that moves a word in or out — one word from its own row, a whole shelf
/// from its header.
///
/// Ochre going IN, where coming back out is clay: the pair reads as two directions
/// rather than one control. Neither wears a growth-ladder color — a queued word is
/// not on the ladder yet, and the clay is the queued pill's own.
struct QueueButton: View {
    let direction: QueueDirection
    let label: LocalizedStringKey
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Image(systemName: direction == .in ? "tray.and.arrow.down.fill"
                                               : "tray.and.arrow.up.fill")
        }
        .buttonStyle(.bordered)
        .buttonBorderShape(.circle)
        .tint(direction == .in ? Theme.colors.amber : Theme.colors.accent)
        .accessibilityLabel(Text(label))
    }
}
