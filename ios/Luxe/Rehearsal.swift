#if DEBUG
import AVFoundation
import UIKit
import WebKit

/// For trying the app where there is no coffee machine and no finger (the simulator, from ios/check.sh). Debug builds
/// only, all through the environment: LUXE_WAV is a recording to hear instead of the microphone, LUXE_ROUTE the screen to
/// open ({"name":"care"}), LUXE_STORE settings to start with ({"machine.model":"es601"}), LUXE_JS something to run once the
/// page is up, LUXE_TURNED=1 lays the phone on its side,
/// LUXE_SLOW the seconds iOS should seem to take over switching the microphone on. What the page logs is printed.
enum Rehearsal {
    private static let env = ProcessInfo.processInfo.environment
    static var recording: URL? { env["LUXE_WAV"].map { URL(filePath: $0) } }

    static func prepare(_ content: WKUserContentController) {
        content.add(Log(), name: "log")
        let store = env["LUXE_STORE"] ?? "{}"
        let route = env["LUXE_ROUTE"].map { "location.hash = encodeURIComponent(\(quoted($0)));" } ?? ""
        let js = env["LUXE_JS"].map { "addEventListener('load', () => setTimeout(async () => { \($0) }, 1500));" } ?? ""
        content.addUserScript(WKUserScript(source: """
        (() => {
          const say = (...a) => webkit.messageHandlers.log.postMessage(a.map((x) => typeof x === 'string' ? x : JSON.stringify(x)).join(' '));
          for (const k of ['log', 'warn', 'error']) { const was = console[k]; console[k] = (...a) => { say(k, ...a); was(...a); }; }
          addEventListener('error', (e) => say('uncaught', String(e.message), e.filename + ':' + e.lineno));
          addEventListener('unhandledrejection', (e) => say('rejected', String(e.reason)));
          for (const [k, v] of Object.entries(\(store))) localStorage.setItem(k, v);
          \(route)
          \(js)
        })();
        """, injectionTime: .atDocumentStart, forMainFrameOnly: true))
    }

    static func dawdle() { if let s = env["LUXE_SLOW"].flatMap(Double.init) { Thread.sleep(forTimeInterval: s) } }

    static func turn(_ scene: UIWindowScene?) {
        if env["LUXE_TURNED"] != nil { scene?.requestGeometryUpdate(.iOS(interfaceOrientations: .landscapeRight)) }
    }

    private static func quoted(_ text: String) -> String {
        String(decoding: try! JSONEncoder().encode(text), as: UTF8.self)
    }

    private final class Log: NSObject, WKScriptMessageHandler {
        func userContentController(_ c: WKUserContentController, didReceive message: WKScriptMessage) { print("LUXE", message.body); fflush(stdout) }
    }

    static func format(_ file: URL) -> AVAudioFormat {
        (try? AVAudioFile(forReading: file))?.processingFormat ?? AVAudioFormat(standardFormatWithSampleRate: 48_000, channels: 1)!
    }

    /// The recording at the speed it was made, in the microphone's 100 ms pieces. Returns what ends it.
    static func play(_ file: URL, to heard: @escaping (AVAudioPCMBuffer, UInt64) -> Void) -> () -> Void {
        guard let audio = try? AVAudioFile(forReading: file) else { return {} }
        let size = AVAudioFrameCount(audio.processingFormat.sampleRate / 10)
        let began = mach_absolute_time()
        var piece = 0.0
        let timer = Timer(timeInterval: 0.02, repeats: true) { timer in
            let at = AVAudioTime.seconds(forHostTime: began) + piece / 10
            guard AVAudioTime.seconds(forHostTime: mach_absolute_time()) >= at + 0.1 else { return }
            let buffer = AVAudioPCMBuffer(pcmFormat: audio.processingFormat, frameCapacity: size)!
            guard (try? audio.read(into: buffer, frameCount: size)) != nil, buffer.frameLength > 0 else { return timer.invalidate() }
            piece += 1
            heard(buffer, AVAudioTime.hostTime(forSeconds: at))
        }
        DispatchQueue.main.async { RunLoop.main.add(timer, forMode: .common) }
        return { DispatchQueue.main.async { timer.invalidate() } }
    }
}
#endif
