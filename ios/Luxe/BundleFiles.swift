import UniformTypeIdentifiers
import WebKit

/// Serves the built web app from inside the app at luxe://app/. The address never changes: what the page stores (the shot
/// log, the coffees) belongs to it, so another scheme or host would open an empty Luxe.
final class BundleFiles: NSObject, WKURLSchemeHandler {
    static let scheme = "luxe"
    static let start = URL(string: "luxe://app/")!

    private let root = Bundle.main.bundleURL.appending(path: "web").standardizedFileURL

    func webView(_ webView: WKWebView, start task: WKURLSchemeTask) {
        let url = task.request.url!
        guard let file = file(for: url), let data = try? Data(contentsOf: file, options: .mappedIfSafe) else {
            task.didReceive(HTTPURLResponse(url: url, statusCode: 404, httpVersion: nil, headerFields: nil)!)
            return task.didFinish()
        }
        task.didReceive(HTTPURLResponse(url: url, statusCode: 200, httpVersion: nil, headerFields: [
            "Content-Type": Self.type(of: file), "Content-Length": String(data.count),
        ])!)
        task.didReceive(data)
        task.didFinish()
    }

    func webView(_ webView: WKWebView, stop task: WKURLSchemeTask) {}

    /// The file behind an address of the page; nil for anything outside the web folder.
    func file(for url: URL) -> URL? {
        let path = url.path(percentEncoded: false)
        let file = root.appending(path: path.isEmpty || path == "/" ? "index.html" : path).standardizedFileURL
        return file.path.hasPrefix(root.path + "/") ? file : nil
    }

    private static func type(of file: URL) -> String {
        switch file.pathExtension {
        case "js": "text/javascript; charset=utf-8"
        case "css": "text/css; charset=utf-8"
        case "html": "text/html; charset=utf-8"
        case "json", "webmanifest": "application/json"
        case "woff2": "font/woff2"
        default: UTType(filenameExtension: file.pathExtension)?.preferredMIMEType ?? "application/octet-stream"
        }
    }
}
