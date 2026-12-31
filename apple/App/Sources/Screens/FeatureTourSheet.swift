import SwiftUI
import SprossKern

/// Compact bottom sheet introducing Spross on first arrival at Home, highlighting
/// newly shipped features after an update, and reopenable from Settings.
struct FeatureTourSheet: View {
    let model: AppModel
    let page: FeatureTourPage
    let onSelect: (FeatureHighlight) -> Void

    @Environment(\.dismiss) private var dismiss
    @State private var height: CGFloat = 360

    private var highlights: [FeatureHighlight] {
        page.highlights.filter { model.isTourHighlightVisible($0) }
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Theme.spacing.lg) {
                heading
                VStack(alignment: .leading, spacing: Theme.spacing.sm) {
                    ForEach(highlights, id: \.self) { highlight in
                        row(highlight)
                    }
                }
                VStack(spacing: Theme.spacing.sm) {
                    Button {
                        dismiss()
                    } label: {
                        Text("common.done")
                            .frame(maxWidth: .infinity)
                    }
                    .buttonStyle(.borderedProminent)
                    .controlSize(.large)
                    Text("tour.footer")
                        .font(Theme.typography.caption)
                        .foregroundStyle(Theme.colors.textSecondary)
                        .multilineTextAlignment(.center)
                        .frame(maxWidth: .infinity)
                }
                .padding(.top, Theme.spacing.xs)
            }
            .padding(.horizontal, Theme.spacing.xl)
            .padding(.top, Theme.spacing.xl)
            .padding(.bottom, Theme.spacing.lg)
            // why: fits the sheet detent to the rendered highlights and Dynamic Type size.
            .onGeometryChange(for: CGFloat.self) { $0.size.height } action: {
                if $0 > 0 { height = $0 }
            }
        }
        .scrollBounceBehavior(.basedOnSize)
        .background(Theme.colors.background.ignoresSafeArea())
        .tint(Theme.colors.accent)
        .presentationDetents([.height(height), .large])
        .presentationDragIndicator(.visible)
    }

    private var heading: some View {
        (page.isUpdate
            ? Text("tour.whatsNew \(AppModel.appVersion)")
            : Text("tour.welcome"))
            .font(Theme.typography.title)
            .foregroundStyle(Theme.colors.textPrimary)
            .accessibilityAddTraits(.isHeader)
    }

    @ViewBuilder
    private func row(_ highlight: FeatureHighlight) -> some View {
        let actionable = hasAction(highlight)
        let content = HStack(alignment: .firstTextBaseline, spacing: Theme.spacing.md) {
            Text(verbatim: highlight.emoji)
                .accessibilityHidden(true)
            Text(copy(highlight))
                .font(Theme.typography.body)
                .foregroundStyle(Theme.colors.textPrimary)
                .fixedSize(horizontal: false, vertical: true)
                .frame(maxWidth: .infinity, alignment: .leading)
            if actionable {
                Image(systemName: "chevron.forward")
                    .font(.footnote)
                    .foregroundStyle(Theme.colors.textSecondary)
                    .accessibilityHidden(true)
            }
        }
        .frame(minHeight: 44)
        .contentShape(Rectangle())

        if actionable {
            Button {
                onSelect(highlight)
                dismiss()
            } label: {
                content
            }
            .buttonStyle(.plain)
        } else {
            content
        }
    }

    private func hasAction(_ highlight: FeatureHighlight) -> Bool {
        switch highlight {
        case .memory, .listening, .box: return true
        case .meadow: return false
        }
    }

    private func copy(_ highlight: FeatureHighlight) -> LocalizedStringKey {
        switch highlight {
        case .meadow: return "tour.highlight.meadow"
        case .memory: return "tour.highlight.memory"
        case .listening: return "tour.highlight.listening"
        case .box: return "tour.highlight.box"
        }
    }
}
