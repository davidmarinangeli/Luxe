import UIKit
import WebKit

/// A step's seconds of Ninja's official video, over the app. YouTube's player wants to know who embeds it, by web address
/// (its rule for apps: https:// and the bundle id), which a page inside an app does not have: so it gets a page of its own.
/// The twin of ClipOverlay in web/src/guide.tsx: muted, looping, gone with a tap outside it or when the app is left.
final class ClipController: UIViewController, WKNavigationDelegate, WKUIDelegate {
    private let html: String
    private let close: String?
    private let note: String?
    private let site = URL(string: "https://\(Bundle.main.bundleIdentifier!.lowercased())/")!

    init(video: String, from: Double, to: Double, close: String?, note: String?) {
        self.close = close
        self.note = note
        let id = video.filter { $0.isASCII && ($0.isLetter || $0.isNumber || $0 == "-" || $0 == "_") }
        let origin = site.absoluteString.dropLast()
        html = """
        <!doctype html><meta name="viewport" content="width=device-width"><meta name="referrer" content="strict-origin-when-cross-origin">
        <style>html,body{margin:0;height:100%;background:#000}iframe{border:0;width:100%;height:100%;display:block}</style>
        <iframe allow="autoplay; encrypted-media" src="https://www.youtube-nocookie.com/embed/\(id)?start=\(Int(from))&end=\(Int(to.rounded(.up)))&autoplay=1&mute=1&playsinline=1&controls=0&rel=0&enablejsapi=1&origin=\(origin)"></iframe>
        <script>
        const frame = document.querySelector('iframe'), yt = 'https://www.youtube-nocookie.com';
        const say = (m) => frame.contentWindow.postMessage(JSON.stringify(m), yt);
        const send = (func, args = []) => say({ event: 'command', func, args });
        setInterval(() => say({ event: 'listening' }), 500);
        addEventListener('message', (e) => {
          if (e.origin !== yt || typeof e.data !== 'string') return;
          let info; try { info = JSON.parse(e.data).info } catch { return }
          if (info?.muted === false) send('mute');
          // Without sound YouTube turns its subtitles on, cut off in a picture this small.
          if (info?.playerState === 1) send('unloadModule', ['captions']);
          if (info?.playerState === 0 || info?.currentTime >= \(to) - 0.15) { send('seekTo', [\(from), true]); send('playVideo'); }
        });
        </script>
        """
        super.init(nibName: nil, bundle: nil)
        modalPresentationStyle = .overFullScreen
        modalTransitionStyle = .crossDissolve
    }

    required init?(coder: NSCoder) { fatalError() }

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = UIColor.black.withAlphaComponent(0.86)
        let config = WKWebViewConfiguration()
        config.allowsInlineMediaPlayback = true
        config.mediaTypesRequiringUserActionForPlayback = []
        config.websiteDataStore = .nonPersistent()
        let web = WKWebView(frame: .zero, configuration: config)
        web.navigationDelegate = self
        web.uiDelegate = self
        web.isOpaque = false
        web.backgroundColor = .black
        web.scrollView.isScrollEnabled = false
        web.layer.cornerRadius = 16
        web.clipsToBounds = true

        let away = UIButton(type: .custom, primaryAction: UIAction { [weak self] _ in self?.dismiss(animated: true) })
        away.accessibilityLabel = close
        var look = UIButton.Configuration.gray()
        look.image = UIImage(systemName: "xmark")
        look.cornerStyle = .capsule
        look.baseForegroundColor = .white
        let cross = UIButton(configuration: look, primaryAction: UIAction { [weak self] _ in self?.dismiss(animated: true) })
        cross.accessibilityLabel = close
        let words = UILabel()
        words.text = note
        words.font = .preferredFont(forTextStyle: .footnote)
        words.textColor = .lightGray
        words.textAlignment = .center
        words.numberOfLines = 0

        for v in [away, web, cross, words] as [UIView] { v.translatesAutoresizingMaskIntoConstraints = false; view.addSubview(v) }
        let safe = view.safeAreaLayoutGuide
        let wide = web.widthAnchor.constraint(equalTo: safe.widthAnchor, constant: -32)
        wide.priority = .defaultHigh
        NSLayoutConstraint.activate([
            away.topAnchor.constraint(equalTo: view.topAnchor), away.bottomAnchor.constraint(equalTo: view.bottomAnchor),
            away.leadingAnchor.constraint(equalTo: view.leadingAnchor), away.trailingAnchor.constraint(equalTo: view.trailingAnchor),
            wide, web.widthAnchor.constraint(lessThanOrEqualTo: safe.widthAnchor, constant: -32),
            web.heightAnchor.constraint(equalTo: web.widthAnchor, multiplier: 9.0 / 16),
            web.heightAnchor.constraint(lessThanOrEqualTo: safe.heightAnchor, constant: -72),
            web.centerXAnchor.constraint(equalTo: safe.centerXAnchor), web.centerYAnchor.constraint(equalTo: safe.centerYAnchor),
            cross.topAnchor.constraint(equalTo: safe.topAnchor, constant: 12), cross.trailingAnchor.constraint(equalTo: safe.trailingAnchor, constant: -16),
            cross.widthAnchor.constraint(equalToConstant: 44), cross.heightAnchor.constraint(equalToConstant: 44),
            words.topAnchor.constraint(equalTo: web.bottomAnchor, constant: 10), words.centerXAnchor.constraint(equalTo: safe.centerXAnchor),
            words.widthAnchor.constraint(lessThanOrEqualTo: safe.widthAnchor, constant: -32),
        ])
        web.loadHTMLString(html, baseURL: site)
        NotificationCenter.default.addObserver(forName: UIApplication.didEnterBackgroundNotification, object: nil, queue: .main) { [weak self] _ in
            self?.dismiss(animated: false)
        }
    }

    /// A tap on YouTube's own links goes to YouTube.
    func webView(_ webView: WKWebView, decidePolicyFor action: WKNavigationAction, decisionHandler: @escaping (WKNavigationActionPolicy) -> Void) {
        let leaves = action.navigationType == .linkActivated && action.targetFrame?.isMainFrame != false
        decisionHandler(leaves ? .cancel : .allow)
        if leaves, let url = action.request.url, url.scheme == "https" { UIApplication.shared.open(url) }
    }

    func webView(_ webView: WKWebView, createWebViewWith configuration: WKWebViewConfiguration, for action: WKNavigationAction,
                 windowFeatures: WKWindowFeatures) -> WKWebView? {
        if let url = action.request.url, url.scheme == "https" { UIApplication.shared.open(url) }
        return nil
    }
}
