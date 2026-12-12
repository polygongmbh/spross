import Foundation
import SprossKern

/// Kern's `SyncTransport` over URLSession: moves the bytes, decides nothing (`docs/sync.md`).
///
/// Blocking, as kern's `SyncClient` is: call the client off the main thread.
/// The session keeps no cache, so a `304` reaches kern as a `304` rather than a cached `200`.
/// Sendable by hand: its one stored property is a URLSession, which is itself.
final class URLSessionSyncTransport: SyncTransport, @unchecked Sendable {
    private let session: URLSession = {
        let configuration = URLSessionConfiguration.ephemeral
        configuration.urlCache = nil
        configuration.requestCachePolicy = .reloadIgnoringLocalCacheData
        configuration.timeoutIntervalForRequest = 15
        return URLSession(configuration: configuration)
    }()

    func send(request: SyncRequest) -> SyncResponse? {
        guard let url = URL(string: request.url) else { return nil }
        var asked = URLRequest(url: url)
        asked.httpMethod = request.method
        for (name, value) in request.headers { asked.setValue(value, forHTTPHeaderField: name) }
        asked.httpBody = SyncFoundation.shared.body(request: request)

        let done = DispatchSemaphore(value: 0)
        let answer = Answer()
        session.dataTask(with: asked) { data, response, _ in
            if let http = response as? HTTPURLResponse {
                answer.value = SyncFoundation.shared.response(status: Int32(http.statusCode),
                                                              etag: http.value(forHTTPHeaderField: "ETag"),
                                                              body: data)
            }
            done.signal()
        }.resume()
        done.wait()
        return answer.value
    }

    /// Written once by the completion handler, read after the semaphore says it was.
    private final class Answer: @unchecked Sendable {
        var value: SyncResponse?
    }
}
