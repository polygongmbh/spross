import BackgroundAssets
import ExtensionFoundation
import StoreKit

/// The downloader the system runs for the app's Apple-hosted recording packs (`RecordingPacks`).
/// Every pack is on-demand, so the system's default choice of what to download stands.
@main
struct RecordingDownloader: StoreDownloaderExtension {}
