import AVFoundation
import CoreImage.CIFilterBuiltins
import SprossKern
import SwiftUI
import VisionKit

/// Signing this device in with a code a signed-in one shows: scanned from its QR where the camera can,
/// or typed. A scan that reads as a sign-in link signs in at once (`SyncInput.link`).
struct SyncDeviceSignInSheet: View {
    let model: AppModel

    @Environment(\.dismiss) private var dismiss
    @State private var typed = ""
    @State private var scanning = false
    @State private var cameraUnavailable = false
    @State private var working = false
    @State private var error: SyncError?

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: Theme.spacing.lg) {
                    Text("settings.sync.withDeviceHint")
                        .font(Theme.typography.body)
                        .foregroundStyle(Theme.colors.textSecondary)
                    if scanning {
                        SyncCodeScanner(found: scanned)
                            .aspectRatio(1, contentMode: .fit)
                            .clipShape(RoundedRectangle(cornerRadius: Theme.radius.tile, style: .continuous))
                    } else {
                        Button { Task { await startScanning() } } label: {
                            LinkLabel("settings.sync.scan", icon: "qrcode.viewfinder", font: Theme.typography.subheadline)
                        }
                        .buttonStyle(.plain)
                        .disabled(working)
                    }
                    if cameraUnavailable {
                        Text("settings.sync.error.camera")
                            .font(Theme.typography.caption)
                            .foregroundStyle(Theme.colors.wrong)
                    }
                    SyncField(placeholder: "settings.sync.linkCode", text: $typed)
                        .submitLabel(.go)
                        .onSubmit(signIn)
                    SyncErrorLine(error: error)
                    if working { ProgressView() }
                }
                .barAwarePadding(Theme.spacing.xl)
            }
            .background(Theme.colors.background.ignoresSafeArea())
            .navigationTitle("settings.sync.withDevice")
            .navigationBarTitleDisplayMode(.inline)
            .presentationActions(close: BarAction("common.cancel", .close) { dismiss() },
                                 confirm: BarAction("settings.sync.signIn", .done,
                                                    enabled: !working && SyncInput.shared.link(text: typed) != nil) {
                                     signIn()
                                 })
        }
        .tint(Theme.colors.accent)
    }

    /// Asks for the camera the first time; a camera that is denied, restricted or missing leaves the typed field.
    private func startScanning() async {
        if AVCaptureDevice.authorizationStatus(for: .video) == .notDetermined {
            _ = await AVCaptureDevice.requestAccess(for: .video)
        }
        if DataScannerViewController.isSupported, DataScannerViewController.isAvailable {
            cameraUnavailable = false
            scanning = true
        } else {
            cameraUnavailable = true
        }
    }

    private func scanned(_ text: String) {
        guard !working, let link = SyncInput.shared.link(text: text) else { return }
        scanning = false
        redeem(link)
    }

    private func signIn() {
        guard !working, let link = SyncInput.shared.link(text: typed) else { return }
        redeem(link)
    }

    private func redeem(_ link: LinkInput) {
        working = true
        error = nil
        Task {
            let failure = await model.redeemSyncLink(link)
            working = false
            if let failure { error = failure } else { dismiss() }
        }
    }
}

/// The code another device signs in with, as a QR and as the grouped code to type, good once and for minutes.
struct SyncAddDeviceSheet: View {
    let linked: SyncLinkedCode

    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: Theme.spacing.xl) {
                    if let qr = SyncQR.image(linked.link) {
                        Image(uiImage: qr)
                            .interpolation(.none)
                            .resizable()
                            .scaledToFit()
                            .padding(Theme.spacing.md)
                            // why: a QR reads dark on light, whatever the appearance.
                            .background(Color.white, in: RoundedRectangle(cornerRadius: Theme.radius.control, style: .continuous))
                            .frame(maxWidth: 260) // card-parity: the QR's own size, scannable from arm's length
                            .accessibilityLabel(Text("a11y.sync.qr"))
                    }
                    Text(verbatim: linked.code)
                        .font(.system(.largeTitle, design: .monospaced, weight: .semibold))
                        .foregroundStyle(Theme.colors.textPrimary)
                        .textSelection(.enabled)
                    Text("settings.sync.addDeviceHint")
                        .font(Theme.typography.body)
                        .foregroundStyle(Theme.colors.textSecondary)
                        .multilineTextAlignment(.center)
                }
                .frame(maxWidth: .infinity)
                .barAwarePadding(Theme.spacing.xl)
            }
            .background(Theme.colors.background.ignoresSafeArea())
            .navigationTitle("settings.sync.addDevice")
            .navigationBarTitleDisplayMode(.inline)
            .presentationActions(confirm: BarAction("common.done", .done) { dismiss() })
        }
        .tint(Theme.colors.accent)
    }
}

/// A QR of `text`, one pixel per module — drawn without interpolation, it stays crisp at any size.
enum SyncQR {
    static func image(_ text: String) -> UIImage? {
        let filter = CIFilter.qrCodeGenerator()
        filter.message = Data(text.utf8)
        filter.correctionLevel = "M"
        guard let output = filter.outputImage,
              let drawn = CIContext().createCGImage(output, from: output.extent) else { return nil }
        return UIImage(cgImage: drawn)
    }
}

/// VisionKit's live scanner for QR codes, handing each code's text to `found` as it comes into view.
struct SyncCodeScanner: UIViewControllerRepresentable {
    let found: (String) -> Void

    func makeUIViewController(context: Context) -> DataScannerViewController {
        let scanner = DataScannerViewController(recognizedDataTypes: [.barcode(symbologies: [.qr])],
                                                qualityLevel: .balanced, isHighlightingEnabled: true)
        scanner.delegate = context.coordinator
        return scanner
    }

    func updateUIViewController(_ scanner: DataScannerViewController, context: Context) {
        context.coordinator.found = found
        if !scanner.isScanning { try? scanner.startScanning() }
    }

    static func dismantleUIViewController(_ scanner: DataScannerViewController, coordinator: Coordinator) {
        scanner.stopScanning()
    }

    func makeCoordinator() -> Coordinator { Coordinator(found: found) }

    @MainActor
    final class Coordinator: NSObject, DataScannerViewControllerDelegate {
        var found: (String) -> Void

        init(found: @escaping (String) -> Void) {
            self.found = found
        }

        func dataScanner(_ dataScanner: DataScannerViewController, didAdd addedItems: [RecognizedItem],
                         allItems: [RecognizedItem]) {
            for item in addedItems {
                if case .barcode(let code) = item, let text = code.payloadStringValue { found(text) }
            }
        }
    }
}
