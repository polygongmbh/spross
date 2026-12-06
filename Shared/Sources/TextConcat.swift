import SwiftUI

extension Text {
    /// Runs [parts] together as one `Text`, each keeping its own localization and styling —
    /// what `+` did before iOS 26 deprecated it.
    /// The key is built rather than written, so no format-only key lands in a String Catalog.
    static func concat(_ parts: Text...) -> Text {
        var key = LocalizedStringKey.StringInterpolation(literalCapacity: 0, interpolationCount: parts.count)
        for part in parts { key.appendInterpolation(part) }
        return Text(LocalizedStringKey(stringInterpolation: key))
    }
}
