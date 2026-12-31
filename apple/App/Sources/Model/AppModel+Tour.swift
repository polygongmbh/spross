import Foundation
import SprossKern

// The one-page tour of what Spross offers: shown once on first arrival at Home,
// again after an update carrying new highlights, and reopenable from Settings.
// Which highlights are due for a given version pair is Kern's (`FeatureTour`).

extension AppModel {
    private static let tourSeenKey = "tour.seenVersion"

    /// The app's marketing version (`CFBundleShortVersionString`), or `"0"` if absent.
    static var appVersion: String {
        Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "0"
    }

    /// Whether `highlight` applies to the current profile and device.
    func isTourHighlightVisible(_ highlight: FeatureHighlight) -> Bool {
        switch highlight {
        case .listening: return listeningOffered
        case .memory: return box != nil
        case .meadow, .box: return true
        }
    }

    /// Presents the tour sheet when Home is ready and a first-run or update page is due.
    func showTourIfDue() {
        guard phase == .ready, !sessionPresented, box != nil, tourPage == nil else { return }
        let args = ProcessInfo.processInfo.arguments
        if args.contains(where: { $0.hasPrefix("-uitest-") }), !args.contains("-uitest-tour") {
            return
        }
        let seen = UserDefaults.standard.string(forKey: Self.tourSeenKey)
        let page = FeatureTour.shared.page(seen: seen, current: Self.appVersion)
        // why: stamp every checked version once so an update with no new highlights never re-checks.
        UserDefaults.standard.set(Self.appVersion, forKey: Self.tourSeenKey)
        if let page, page.highlights.contains(where: { isTourHighlightVisible($0) }) {
            tourPage = page
        }
    }

    /// Opens the full tour, regardless of what version was already seen.
    func showTour() {
        tourPage = FeatureTour.shared.all
    }

    /// Closes the tour sheet.
    func dismissTour() {
        tourPage = nil
    }
}
