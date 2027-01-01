import AVFoundation
import UIKit

/// The microphone, brought down to 16 kHz mono 16-bit for the page's detectors (web/src/pump.ts, grind.ts).
///
/// Measurement mode is the reason this is not left to the web view: it is the one mode in which iOS keeps its own filters
/// off the sound, and the pump hums at 50 Hz. Other apps' sound goes on playing meanwhile.
///
/// Everything here happens on `queue`: iOS can take many seconds over switching the audio on (it froze the whole app for 45
/// in the first run, 2027-01-01), and the page must go on meanwhile. Only the three callbacks come on the main thread.
final class Mic {
    static let queue = DispatchQueue(label: "luxe.audio")

    /// Samples, and how long ago (ms) the last of them was heard.
    var onSamples: (Data, Double) -> Void = { _, _ in }
    /// A call, Siri or another app took the microphone; it is free again.
    var onLost: () -> Void = {}
    var onBack: () -> Void = {}

    private var engine: AVAudioEngine?
    private var wanted = false
    private var inFront = true
    /// Ends a rehearsal's recording with the listening it belongs to.
    private var ending: () -> Void = {}

    init() {
        Self.queue.async { try? AVAudioSession.sharedInstance().setCategory(.ambient) }
        let center = NotificationCenter.default
        let here = OperationQueue()
        here.underlyingQueue = Self.queue
        func on(_ name: Notification.Name, _ act: @escaping (Notification) -> Void) {
            center.addObserver(forName: name, object: nil, queue: here, using: act)
        }
        on(AVAudioSession.interruptionNotification) { [unowned self] note in
            let raw = note.userInfo?[AVAudioSessionInterruptionTypeKey] as? UInt ?? 0
            if AVAudioSession.InterruptionType(rawValue: raw) == .began { lost() } else { back() }
        }
        // Headphones in or out: the engine has stopped by itself and needs the new route's format.
        on(.AVAudioEngineConfigurationChange) { [unowned self] _ in
            if let engine, !engine.isRunning { lost(); back() }
        }
        on(AVAudioSession.mediaServicesWereResetNotification) { [unowned self] _ in lost(); back() }
        on(UIApplication.didEnterBackgroundNotification) { [unowned self] _ in inFront = false; lost() }
        on(UIApplication.didBecomeActiveNotification) { [unowned self] _ in inFront = true; back() }
    }

    var allowed: Bool {
        #if DEBUG
        if Rehearsal.recording != nil { return true }
        #endif
        return AVAudioApplication.shared.recordPermission == .granted
    }

    /// "ok", "blocked" (the owner said no) or "unsupported". Asks for permission the first time.
    func start() async -> String {
        await run { self.wanted = true }
        if !allowed, await !AVAudioApplication.requestRecordPermission() { return "blocked" }
        return await run {
            // The page may have let go of it while iOS was asking.
            guard self.wanted else { return "off" }
            if self.engine != nil { return "ok" }
            do { try self.open() } catch { self.close(); return "unsupported" }
            return "ok"
        }
    }

    func stop() {
        Self.queue.async { self.wanted = false; self.close() }
    }

    private func run<T>(_ work: @escaping () -> T) async -> T {
        await withCheckedContinuation { done in Self.queue.async { done.resume(returning: work()) } }
    }

    private func lost() {
        guard engine != nil else { return }
        close()
        DispatchQueue.main.async { self.onLost() }
    }

    private func back() {
        if wanted, engine == nil, inFront { DispatchQueue.main.async { self.onBack() } }
    }

    private func open() throws {
        let session = AVAudioSession.sharedInstance()
        #if DEBUG
        Rehearsal.dawdle()
        #endif
        try session.setCategory(.playAndRecord, mode: .measurement, options: [.mixWithOthers, .defaultToSpeaker, .allowBluetoothA2DP])
        try session.setActive(true)
        // The phone's own, not a headset's: that one is made for voices, and is in a pocket.
        if let own = session.availableInputs?.first(where: { $0.portType == .builtInMic }) { try? session.setPreferredInput(own) }

        let engine = AVAudioEngine()
        self.engine = engine
        #if DEBUG
        if let file = Rehearsal.recording { return ending = Rehearsal.play(file, to: try tap(Rehearsal.format(file))) }
        #endif
        let format = engine.inputNode.outputFormat(forBus: 0)
        guard format.sampleRate > 0, format.channelCount > 0 else { throw CocoaError(.featureUnsupported) }
        let heard = try tap(format)
        engine.inputNode.installTap(onBus: 0, bufferSize: AVAudioFrameCount(format.sampleRate / 10), format: format) { buffer, time in
            heard(buffer, time.hostTime)
        }
        engine.prepare()
        try engine.start()
    }

    /// What runs on the audio thread: one buffer in the microphone's own format goes in, 16 kHz samples come out on the main one.
    private func tap(_ format: AVAudioFormat) throws -> (AVAudioPCMBuffer, UInt64) -> Void {
        let out = AVAudioFormat(commonFormat: .pcmFormatInt16, sampleRate: 16_000, channels: 1, interleaved: true)!
        guard let converter = AVAudioConverter(from: format, to: out) else { throw CocoaError(.featureUnsupported) }
        return { [weak self] buffer, startedAt in
            let room = AVAudioFrameCount(Double(buffer.frameLength) * 16_000 / format.sampleRate) + 32
            guard let small = AVAudioPCMBuffer(pcmFormat: out, frameCapacity: room) else { return }
            var given = false
            var error: NSError?
            converter.convert(to: small, error: &error) { _, status in
                status.pointee = given ? .noDataNow : .haveData
                defer { given = true }
                return given ? nil : buffer
            }
            guard error == nil, small.frameLength > 0, let samples = small.int16ChannelData else { return }
            let data = Data(bytes: samples[0], count: Int(small.frameLength) * 2)
            let end = AVAudioTime.seconds(forHostTime: startedAt) + Double(buffer.frameLength) / format.sampleRate
            DispatchQueue.main.async {
                let ago = (AVAudioTime.seconds(forHostTime: mach_absolute_time()) - end) * 1000
                self?.onSamples(data, max(0, ago))
            }
        }
    }

    private func close() {
        guard let engine else { return }
        self.engine = nil
        ending()
        ending = {}
        engine.inputNode.removeTap(onBus: 0)
        engine.stop()
        let session = AVAudioSession.sharedInstance()
        try? session.setActive(false, options: .notifyOthersOnDeactivation)
        try? session.setCategory(.ambient)
    }
}
