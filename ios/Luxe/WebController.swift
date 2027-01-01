import AVFoundation
import UIKit
import WebKit

/// The whole app on screen: one web view, and the answers to what the page asks for (web/src/shell.ts).
final class WebController: UIViewController {
    private let files = BundleFiles()
    private let mic = Mic()
    private var web: WKWebView!
    /// Touched on Mic.queue only.
    private var players: [URL: AVAudioPlayer] = [:]

    override func loadView() {
        let config = WKWebViewConfiguration()
        config.setURLSchemeHandler(files, forURLScheme: BundleFiles.scheme)
        config.userContentController.addScriptMessageHandler(self, contentWorld: .page, name: "luxe")
        #if DEBUG
        Rehearsal.prepare(config.userContentController)
        #endif
        web = WKWebView(frame: .zero, configuration: config)
        web.navigationDelegate = self
        web.uiDelegate = self
        // The page lays itself out to the edges (env(safe-area-inset-*)) and scrolls inside itself.
        web.scrollView.contentInsetAdjustmentBehavior = .never
        web.scrollView.bounces = false
        // No white flash before the first paint.
        web.isOpaque = false
        web.backgroundColor = UIColor(named: "Ground")
        #if DEBUG
        web.isInspectable = true
        #endif
        view = web
    }

    override func viewDidLoad() {
        super.viewDidLoad()
        mic.onSamples = { [weak self] data, ago in self?.run("luxeShell.mic('\(data.base64EncodedString())', \(ago))") }
        mic.onLost = { [weak self] in self?.run("luxeShell.micLost()") }
        mic.onBack = { [weak self] in self?.run("luxeShell.micBack()") }
        web.load(URLRequest(url: BundleFiles.start))
    }

    #if DEBUG
    override func viewDidAppear(_ animated: Bool) {
        super.viewDidAppear(animated)
        Rehearsal.turn(view.window?.windowScene)
    }
    #endif

    private func run(_ js: String) { web.evaluateJavaScript(js) { _, _ in } }

    /// The system's share sheet: save to Files, mail, AirDrop.
    private func share(_ items: [Any]) {
        let sheet = UIActivityViewController(activityItems: items, applicationActivities: nil)
        sheet.popoverPresentationController?.sourceView = view
        sheet.popoverPresentationController?.sourceRect = CGRect(x: view.bounds.midX, y: view.bounds.maxY - 80, width: 1, height: 1)
        present(sheet, animated: true)
    }

    private func play(_ path: String) {
        guard let url = URL(string: path, relativeTo: BundleFiles.start), let file = files.file(for: url.absoluteURL) else { return }
        // Beside the microphone, for the same reason: playing switches the audio on.
        Mic.queue.async { [self] in
            let player = players[file] ?? (try? AVAudioPlayer(contentsOf: file))
            players[file] = player
            player?.currentTime = 0
            player?.play()
        }
    }
}

extension WebController: WKScriptMessageHandlerWithReply {
    func userContentController(_ controller: WKUserContentController, didReceive message: WKScriptMessage,
                               replyHandler reply: @escaping (Any?, String?) -> Void) {
        // Only Luxe's own page may ask.
        guard message.frameInfo.isMainFrame, message.frameInfo.securityOrigin.protocol == BundleFiles.scheme,
              let ask = message.body as? [String: Any], let what = ask["do"] as? String else { return reply(nil, "not allowed") }
        let on = ask["on"] as? Bool ?? false
        switch what {
        case "micAllowed": return reply(mic.allowed, nil)
        case "mic":
            guard on else { mic.stop(); break }
            Task { @MainActor in reply(await mic.start(), nil) }
            return
        case "awake": UIApplication.shared.isIdleTimerDisabled = on
        case "haptic": UIImpactFeedbackGenerator(style: .medium).impactOccurred()
        case "sound": play(ask["url"] as? String ?? "")
        case "theme": view.window?.overrideUserInterfaceStyle = ["light": .light, "dark": .dark][ask["mode"] as? String] ?? .unspecified
        case "copy": UIPasteboard.general.string = ask["text"] as? String
        case "share": share([ask["text"] as? String ?? ""])
        case "save":
            guard let name = ask["name"] as? String, let text = ask["text"] as? String else { break }
            let file = FileManager.default.temporaryDirectory.appending(path: (name as NSString).lastPathComponent)
            do { try Data(text.utf8).write(to: file) } catch { return reply(nil, error.localizedDescription) }
            share([file])
        case "print":
            UIPrintInteractionController.shared.printFormatter = web.viewPrintFormatter()
            UIPrintInteractionController.shared.present(animated: true)
        case "clip":
            guard let video = ask["video"] as? String, let from = ask["from"] as? Double, let to = ask["to"] as? Double else { break }
            present(ClipController(video: video, from: from, to: to, close: ask["close"] as? String, note: ask["note"] as? String), animated: true)
        default: return reply(nil, "unknown: \(what)")
        }
        reply(true, nil)
    }
}

extension WebController: WKNavigationDelegate, WKUIDelegate {
    /// Luxe stays in the web view; every other address opens where it belongs, in Safari or its own app.
    func webView(_ webView: WKWebView, decidePolicyFor action: WKNavigationAction, decisionHandler: @escaping (WKNavigationActionPolicy) -> Void) {
        guard let url = action.request.url, url.scheme != BundleFiles.scheme, url.scheme != "about" else { return decisionHandler(.allow) }
        decisionHandler(.cancel)
        leave(to: url)
    }

    /// window.open and target=_blank.
    func webView(_ webView: WKWebView, createWebViewWith configuration: WKWebViewConfiguration, for action: WKNavigationAction,
                 windowFeatures: WKWindowFeatures) -> WKWebView? {
        if let url = action.request.url { leave(to: url) }
        return nil
    }

    private func leave(to url: URL) {
        if ["https", "http", "mailto"].contains(url.scheme) { UIApplication.shared.open(url) }
    }

    /// The page comes out of the app itself, so a start that failed is worth another try: better than an empty screen.
    func webView(_ webView: WKWebView, didFailProvisionalNavigation navigation: WKNavigation!, withError error: Error) {
        DispatchQueue.main.asyncAfter(deadline: .now() + 1) { webView.load(URLRequest(url: BundleFiles.start)) }
    }

    /// iOS ends the page's process when memory runs short: start it again, everything is in its storage.
    func webViewWebContentProcessDidTerminate(_ webView: WKWebView) {
        mic.stop()
        webView.load(URLRequest(url: BundleFiles.start))
    }
}
