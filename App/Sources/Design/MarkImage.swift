import SprossKern
import SwiftUI

extension Mark {
    /// The symbol this mark draws; its color is kern's (`Mark.swatch`).
    var symbol: String {
        switch self {
        case .wrong: return "xmark.circle.fill"
        case .settled: return "checkmark.seal.fill"
        default: return "checkmark.circle.fill"
        }
    }
}

/// A status mark in its one color.
struct MarkImage: View {
    let mark: Mark

    init(_ mark: Mark) { self.mark = mark }

    var body: some View {
        Image(systemName: mark.symbol).foregroundStyle(Color(mark.swatch))
    }
}
