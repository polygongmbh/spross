import SprossKern
import SwiftUI

// MARK: - The system's bar
//
// On iOS 27.1 a wide window can show a presentation's toolbar as an upright bar at its trailing edge.
// Each call into those APIs is one helper here behind its `#available`; older systems keep the layout without the bar.

/// Passes `content` whether its toolbar is upright.
struct VerticalBarReader<Content: View>: View {
    @ViewBuilder var content: (Bool) -> Content

    var body: some View {
        if #available(iOS 27.1, *) {
            VerticalEdgeProbe(content: content)
        } else {
            content(false)
        }
    }
}

@available(iOS 27.1, *)
private struct VerticalEdgeProbe<Content: View>: View {
    @Environment(\.toolbarVerticalEdge) private var edge
    var content: (Bool) -> Content

    var body: some View { content(edge != nil) }
}

extension View {
    /// A session's chrome as toolbar items: close, the progress (upright in a vertical bar), the read-aloud switch.
    @ViewBuilder
    func sessionSystemBar<Progress: View, Trailing: View>(
        enabled: Bool, showsProgress: Bool, readsAloud: Bool, onClose: @escaping () -> Void,
        @ViewBuilder progress: @escaping () -> Progress,
        @ViewBuilder readAloud: @escaping () -> Trailing
    ) -> some View {
        if #available(iOS 27.1, *) {
            self
                .toolbar {
                    if enabled {
                        ToolbarItem(placement: .cancellationAction) {
                            Button(action: onClose) { Image(systemName: "xmark") }
                                .accessibilityLabel("a11y.action.endSession")
                        }
                        if showsProgress {
                            ToolbarItem(placement: .primaryAction) { progress() }
                                .axisBehavior(.verticalPreferred)
                        }
                        if readsAloud {
                            ToolbarItem(placement: .primaryAction) { readAloud() }
                        }
                    }
                }
                .toolbar(enabled ? .automatic : .hidden, for: .navigationBar)
        } else {
            self.toolbar(.hidden, for: .navigationBar)
        }
    }
}

extension View {
    /// Places a sheet on the trailing side, beside the system's bar, while the hinge is half open;
    /// a flat window keeps the system's placement.
    /// One modifier either way, so a hinge change never rebuilds the sheet's content.
    @ViewBuilder
    func trailingPresentation(halfOpen: Bool) -> some View {
        if #available(iOS 27.0, *) {
            presentationPlacement(halfOpen ? .trailing : .automatic)
        } else {
            self
        }
    }
}

// MARK: - A tab page's title

extension View {
    /// A tab page's title in the bar's own row, beside the page's buttons and level with the system's status,
    /// so no empty bar stands above it. A long one shrinks to the row.
    /// Under an iPad's tab bar on top it stands over the page instead.
    func pageTitle(_ title: Text?) -> some View {
        modifier(PageTitle(title: title))
    }
}

private struct PageTitle: ViewModifier {
    let title: Text?
    @Environment(\.windowPanes) private var panes
    @Environment(\.tabBarPlacement) private var tabBar
    @State private var windowControls: CGFloat = 0

    /// Split, the title ends with the leading pane, clear of a foldable's hinge.
    private var maxWidth: CGFloat {
        guard let panes, panes.split else { return .infinity }
        return CGFloat(panes.leading.frame.end) - Theme.spacing.xl
    }

    private var underTabBar: Bool { tabBar == .topBar }

    func body(content: Content) -> some View {
        titled(content)
            // Measured on the page: inside the bar, the corner reads as free.
            .measuresWindowControls($windowControls)
            .navigationTitle(underTabBar ? Text(verbatim: "") : title ?? Text(verbatim: ""))
            .toolbar {
                if !underTabBar {
                    ToolbarItem(placement: .largeTitle) {
                        line
                            // why: the bar offers less height than the title's own line, which would shrink it.
                            .fixedSize(horizontal: false, vertical: true)
                            .frame(maxWidth: maxWidth, alignment: .leading)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .padding(.leading, windowControls)
                    }
                }
            }
            .toolbarTitleDisplayMode(underTabBar ? .inline : .inlineLarge)
            .toolbarBackground(.hidden, for: .navigationBar)
    }

    private var line: some View {
        title?
            .font(Theme.typography.hero)
            .foregroundStyle(Theme.colors.textPrimary)
            .lineLimit(1)
            .minimumScaleFactor(0.5)
            .accessibilityAddTraits(.isHeader)
    }

    /// why: under a tab bar on top the system's large title cuts off a shrunk line, and stays collapsed over a page too short to scroll.
    /// The page keeps one structure as an iPad's window narrows and the tab bar moves, so its sheets and scroll position stay.
    @ViewBuilder
    private func titled(_ content: Content) -> some View {
        if UIDevice.current.userInterfaceIdiom == .pad {
            content.safeAreaInset(edge: .top, spacing: 0) {
                if underTabBar {
                    line
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(.leading, panes.map { $0.split ? CGFloat($0.leading.column.start) : 0 } ?? 0)
                        .padding(.horizontal, Theme.spacing.xl)
                        .padding(.bottom, Theme.spacing.sm)
                        .background(Theme.colors.background.ignoresSafeArea(edges: .top))
                }
            }
        } else {
            content
        }
    }
}

// MARK: - An iPad window's controls

extension View {
    /// Starts a top row beside an iPad window's controls instead of under them; unchanged where the window has none.
    func clearsWindowControls() -> some View {
        modifier(ClearsWindowControls())
    }

    /// The width an iPad's window controls take in the view's top leading corner; zero on a phone.
    fileprivate func measuresWindowControls(_ width: Binding<CGFloat>) -> some View {
        onGeometryChange(for: CGFloat.self) { $0.containerCornerInsets.topLeading.width } action: { width.wrappedValue = $0 }
    }
}

private struct ClearsWindowControls: ViewModifier {
    @State private var windowControls: CGFloat = 0

    func body(content: Content) -> some View {
        content
            .padding(.leading, windowControls)
            .measuresWindowControls($windowControls)
    }
}

// MARK: - Margins beside the bar

extension View {
    /// Pads a presentation's content by `length` on `edges`;
    /// on the side where the system's vertical bar stands, the margin is the system's own, which differs beside the bar.
    func barAwarePadding(_ edges: Edge.Set, _ length: CGFloat) -> some View {
        modifier(BarAwarePadding(edges: edges, length: length))
    }

    func barAwarePadding(_ length: CGFloat) -> some View {
        barAwarePadding(.all, length)
    }
}

private struct BarAwarePadding: ViewModifier {
    let edges: Edge.Set
    let length: CGFloat

    func body(content: Content) -> some View {
        if #available(iOS 27.1, *) {
            content.modifier(SystemMarginBesideBar(edges: edges, length: length))
        } else {
            content.padding(edges, length)
        }
    }
}

@available(iOS 27.1, *)
private struct SystemMarginBesideBar: ViewModifier {
    @Environment(\.toolbarVerticalEdge) private var barEdge
    let edges: Edge.Set
    let length: CGFloat

    func body(content: Content) -> some View {
        let barSide = edges.intersection(barEdge == .leading ? .leading : barEdge == .trailing ? .trailing : [])
        content
            .padding(edges.subtracting(barSide), length)
            .contentMargins(for: .container, edges: barSide)
    }
}

// MARK: - A presentation's actions

/// Symbols allowed in the system's bar: only those clear without a title.
/// An action that needs a title stays a button in the content.
enum BarSymbol: String {
    case close = "xmark"
    case done = "checkmark"
    case start = "play.fill"
    case next = "arrow.right"
    case send = "paperplane"
    case back = "chevron.backward"
    case again = "arrow.counterclockwise"
}

/// A toolbar action: its title, and the symbol it shows in the system's bar, which holds symbols only.
struct BarAction {
    let title: LocalizedStringKey
    let symbol: BarSymbol
    var enabled = true
    let action: () -> Void

    init(_ title: LocalizedStringKey, _ symbol: BarSymbol, enabled: Bool = true, action: @escaping () -> Void) {
        self.title = title
        self.symbol = symbol
        self.enabled = enabled
        self.action = action
    }
}

extension View {
    /// A presentation's close, back, confirm and go actions as toolbar items in the system's order.
    /// In the system's vertical bar they show as symbols, close on top (HIG, Designing for iPhone Duo);
    /// elsewhere they keep their corners and titles, and `closeAsIcon` draws close as ✕.
    func presentationActions(close: BarAction? = nil, closeAsIcon: Bool = false, back: BarAction? = nil,
                             confirm: BarAction? = nil, go: BarAction? = nil) -> some View {
        VerticalBarReader { inBar in
            self.modifier(PresentationActions(items: ActionItems(close: close, closeAsIcon: closeAsIcon, back: back,
                                                                 confirm: confirm, go: go, inBar: inBar)))
        }
    }
}

extension View {
    /// A button in the content that the system's vertical bar repeats as a symbol where it stands;
    /// elsewhere the button alone. Needs a `NavigationStack` above it, which `systemBarHost` gives a page without one.
    func alsoInSystemBar(back: BarAction? = nil, confirm: BarAction? = nil, go: BarAction? = nil) -> some View {
        VerticalBarReader { inBar in
            if inBar {
                self.presentationActions(back: back, confirm: confirm, go: go)
            } else {
                self
            }
        }
    }

    /// Hosts the system's vertical bar over a presentation without a `NavigationStack` of its own.
    func systemBarHost() -> some View {
        VerticalBarReader { inBar in
            if inBar {
                NavigationStack { self }
            } else {
                self
            }
        }
    }
}

private struct PresentationActions: ViewModifier {
    let items: ActionItems

    func body(content: Content) -> some View {
        if #available(iOS 27.1, *) {
            // why: a titled item counts as horizontal-only and stays in the sheet's own bar.
            content.toolbar { items.axisBehavior(.verticalPreferred) }
        } else {
            content.toolbar { items }
        }
    }
}

private struct ActionItems: ToolbarContent {
    let close: BarAction?
    let closeAsIcon: Bool
    let back: BarAction?
    let confirm: BarAction?
    let go: BarAction?
    let inBar: Bool

    var body: some ToolbarContent {
        if let close {
            ToolbarItem(placement: .cancellationAction) { button(close, symbol: inBar || closeAsIcon) }
        }
        if let back {
            ToolbarItem(placement: .navigation) { button(back, symbol: inBar) }
        }
        if let confirm {
            ToolbarItem(placement: .confirmationAction) { button(confirm, symbol: inBar) }
        }
        if let go {
            ToolbarItem(placement: .primaryAction) { button(go, symbol: inBar) }
        }
    }

    private func button(_ item: BarAction, symbol: Bool) -> some View {
        Button(action: item.action) {
            if symbol {
                Label(item.title, systemImage: item.symbol.rawValue).labelStyle(.iconOnly)
            } else {
                Text(item.title)
            }
        }
        .disabled(!item.enabled)
    }
}
