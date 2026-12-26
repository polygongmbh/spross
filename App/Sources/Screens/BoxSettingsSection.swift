import SwiftUI
import SprossKern

/// What the settings hold, in three blocks: the language — known language (source),
/// learning language (target, one box each), the level the box was placed at (`PlacementSettingsRow`),
/// read-aloud source (`SettingsAudioRow`, only where the language has a sound), and the reset of this language's box;
/// then practice reminders (`SettingsRemindersRow`), learner name, sync (`SyncRow`), the backup (`BackupRow`) and the tour beneath it.
/// The profile persists in UserDefaults + the box document.
/// One column, or in a split window the language beside the rest.
struct BoxSettingsSection: View {
    let model: AppModel

    @Environment(\.windowPanes) private var panes
    @State private var confirmingReset = false
    @State private var pendingResetExport: BackupFile?
    /// A pick whose learning language has no box on this device yet, waiting on its level.
    @State private var pendingTarget: PendingTarget?

    var body: some View {
        let split = panes?.split == true
        // why: one layout switching its axis keeps both blocks in place, so an open sheet survives a fold.
        let layout = split
            ? AnyLayout(HStackLayout(alignment: .top, spacing: panes?.gutter))
            : AnyLayout(VStackLayout(spacing: Theme.spacing.lg))
        layout {
            block(in: split ? panes?.leading : nil) { language }
            block(in: split ? panes?.trailing : nil) { general }
        }
        .frame(maxWidth: .infinity, alignment: .trailing)
    }

    /// A block of cards: the pane's readable column, or the whole width.
    private func block<Content: View>(in pane: WindowPanes.Pane?, @ViewBuilder _ content: () -> Content) -> some View {
        VStack(alignment: .leading, spacing: Theme.spacing.lg) { content() }
            // why: side by side, a block is otherwise given a line too little and cuts its hint off.
            .fixedSize(horizontal: false, vertical: true)
            .padding(.horizontal, Theme.spacing.xl)
            .frame(maxWidth: pane?.columnWidth ?? .infinity)
            .frame(width: pane?.width)
    }

    // MARK: Blocks

    /// The title and the language learned.
    @ViewBuilder
    private var language: some View {
        Text("settings.title")
            .font(Theme.typography.hero)
            .foregroundStyle(Theme.colors.textPrimary)

        VStack(alignment: .leading, spacing: Theme.spacing.lg) {
            profileRow
            Divider().overlay(Theme.colors.separator)
            PlacementSettingsRow(model: model)
            // why: nothing can say this language — a row whose every option is silence
            // is not a choice, and both "on" segments would promise a sound that
            // cannot be made.
            if !SettingsAudioRow.sources(model).silent {
                Divider().overlay(Theme.colors.separator)
                SettingsAudioRow(model: model)
            }
            Divider().overlay(Theme.colors.separator)
            resetRow
        }
        .panelSurface()
        .paneSheet(item: $pendingTarget) { pending in
            PlacementStartSheet(model: model, source: pending.next.source, target: pending.target) { pick in
                switchPair(to: pending.next, placement: pick)
            }
        }
    }

    /// Reminders, name, sync, backup and the tour, with the footer under them.
    @ViewBuilder
    private var general: some View {
        VStack(alignment: .leading, spacing: Theme.spacing.lg) {
            SettingsRemindersRow(model: model)
            Divider().overlay(Theme.colors.separator)
            LearnerNameRow(model: model)
            Divider().overlay(Theme.colors.separator)
            if SyncProtocol.shared.DEFAULT_BASE_URL != nil {
                SyncRow(model: model)
                Divider().overlay(Theme.colors.separator)
            }
            BackupRow(model: model)
            Divider().overlay(Theme.colors.separator)
            Button {
                model.showTour()
            } label: {
                LinkLabel("settings.tour", icon: "sparkles")
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
        }
        .panelSurface()

        SettingsAboutFooter(model: model)
    }

    // MARK: Rows

    /// The pair, side by side. Neither side hides the other's pick — choosing the
    /// language the OTHER side holds swaps them, wherever that swapped pair is
    /// one the catalog can teach (`LanguageChoices`). Switching the known language
    /// re-joins in place (schedules are keyed by card id, so all progress
    /// survives), and each target keeps its own box.
    private var profileRow: some View {
        VStack(alignment: .leading, spacing: Theme.spacing.sm) {
            HStack(alignment: .top, spacing: Theme.spacing.lg) {
                languageMenu(title: "settings.known.title",
                             selection: sourceBinding, choices: sourceChoices)
                languageMenu(title: "settings.learning.title",
                             selection: targetBinding, choices: targetChoices)
            }
            .disabled(model.switchingLanguage)
            // why: the re-join and box walk behind a pick take a beat — said here
            // rather than left silent, so a second tap while it settles reads as
            // "still working" and not as the row having ignored the first one.
            if model.switchingLanguage {
                HStack(spacing: Theme.spacing.xs) {
                    ProgressView().controlSize(.small)
                    Text("settings.profile.switching")
                        .font(Theme.typography.caption)
                        .foregroundStyle(Theme.colors.textSecondary)
                }
            }
        }
    }

    /// A dropdown per side. The collapsed label names the pick as its speakers do
    /// ("🇺🇦 Українська"), while the menu itself has room for "🇺🇦 Українська · Ukrainian".
    private func languageMenu(title: LocalizedStringKey, selection: Binding<String>,
                              choices: [String]) -> some View {
        VStack(alignment: .leading, spacing: Theme.spacing.sm) {
            Text(title)
                .font(Theme.typography.headline)
                .foregroundStyle(Theme.colors.textPrimary)
            Menu {
                Picker(title, selection: selection) {
                    ForEach(choices, id: \.self) { candidate in
                        Text(verbatim: LanguageNames.pickerRow(candidate, catalog: model.catalog))
                            .tag(candidate)
                    }
                }
            } label: {
                HStack(spacing: Theme.spacing.xs) {
                    Text(verbatim: LanguageNames.tile(selection.wrappedValue,
                                                      catalog: model.catalog))
                        .lineLimit(1)
                        .minimumScaleFactor(0.8)
                    Spacer(minLength: 0)
                    Image(systemName: "chevron.up.chevron.down")
                        .font(.caption2)
                }
                .foregroundStyle(Theme.colors.textPrimary)
                .padding(.vertical, Theme.spacing.sm)
                .padding(.horizontal, Theme.spacing.md)
                .background(
                    RoundedRectangle(cornerRadius: Theme.radius.tile, style: .continuous)
                        .fill(Theme.colors.surfaceTint)
                )
            }
            .menuStyle(.borderlessButton)
            .accessibilityLabel(Text(title))
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    /// Fresh start with the CURRENT catalog content.
    /// Where there is settled progress worth keeping, a save-file sheet for just this language opens first.
    /// A safety net ahead of the confirmation below, never a gate on it —
    /// a failed or canceled save still reaches the destructive dialog.
    private var resetRow: some View {
        VStack(alignment: .leading, spacing: Theme.spacing.sm) {
            Button(role: .destructive) {
                startReset()
            } label: {
                LinkLabel("settings.reset.button \(targetName)", icon: "arrow.counterclockwise",
                          color: Theme.colors.wrong, font: Theme.typography.subheadline)
            }
            .buttonStyle(.plain)
            .backupExporter($pendingResetExport) { _ in
                confirmingReset = true
            }
            .confirmationDialog(
                "settings.reset.confirm \(targetName)",
                isPresented: $confirmingReset,
                titleVisibility: .visible
            ) {
                Button("common.reset", role: .destructive) {
                    Task { await model.resetBox() }
                }
                Button("common.cancel", role: .cancel) {}
            }
            Text("settings.reset.hint")
                .font(Theme.typography.caption)
                .foregroundStyle(Theme.colors.textSecondary)
        }
    }

    private func startReset() {
        guard BoxBackup.shared.offeredBeforeReset(stats: model.stats), let target = model.targetLanguage else {
            confirmingReset = true
            return
        }
        Task {
            do {
                pendingResetExport = try await BackupFile.taken(from: model, only: target)
            } catch {
                confirmingReset = true
            }
        }
    }

    // MARK: Choices & bindings

    private var targetName: String {
        model.targetLanguage.map { LanguageNames.native($0, catalog: model.catalog) } ?? "?"
    }

    /// The pair as the pickers see it.
    private var selection: LanguageChoices.Selection {
        LanguageChoices.Selection(source: model.sourceLanguage, target: model.targetLanguage)
    }

    /// ALL covered sources — including the current target: picking it swaps.
    private var sourceChoices: [String] {
        model.catalog?.coveredSources() ?? []
    }

    /// The target picker's rows — `LanguageChoices.targetChoices`, which offers
    /// the swap row only where the swapped pair actually teaches something.
    /// Resolved when the profile changes: asking counts the cards of every pair
    /// the catalog could teach, which means joining all of them.
    private var targetChoices: [String] { model.pairContent.targetChoices }

    private var sourceBinding: Binding<String> {
        Binding(
            get: { model.sourceLanguage },
            set: { candidate in
                guard let catalog = model.catalog else { return }
                apply(LanguageChoices.shared.pickSource(catalog: catalog,
                                                        selection: selection,
                                                        code: candidate))
            }
        )
    }

    private var targetBinding: Binding<String> {
        Binding(
            get: { model.targetLanguage ?? "" },
            set: { candidate in
                apply(LanguageChoices.shared.pickTarget(selection: selection, code: candidate))
            }
        )
    }

    /// The pair kern picked, carried into the app's own persistence: an exchanged
    /// pair is one move (both boxes survive), a new known language re-joins in
    /// place, a new learned language opens that target's own box.
    /// A learning language this device holds no box for asks for a level first (`PlacementStartSheet`).
    private func apply(_ next: LanguageChoices.Selection) {
        guard let target = next.target, target != selection.target else {
            switchPair(to: next, placement: nil)
            return
        }
        Task {
            if await model.holdsBox(target: target) {
                switchPair(to: next, placement: nil)
            } else {
                pendingTarget = PendingTarget(next: next, target: target)
            }
        }
    }

    private func switchPair(to next: LanguageChoices.Selection, placement: PlacementPick?) {
        let current = selection
        if next.source == current.target, next.target == current.source {
            model.swapLanguages(placement: placement)
            return
        }
        if next.source != current.source { model.switchSource(next.source) }
        // why: the target list is source-dependent, so a source tap can carry a
        // fallback target with it — that target has to follow into the box, or
        // the pair stays on one the new source cannot teach.
        if let target = next.target, target != current.target { model.switchTarget(target, placement: placement) }
    }
}

/// A pair picked in settings, held while its new learning language asks for a level.
private struct PendingTarget: Identifiable {
    let next: LanguageChoices.Selection
    let target: String
    var id: String { "\(next.source)-\(target)" }
}
