import AdMataiUI
import SwiftUI
import WidgetKit

/// The screens themselves are shared with Android (ui/); this file is only their iPhone side.
struct RootView: View {
    @Environment(\.scenePhase) private var scenePhase

    var body: some View {
        SharedScreens()
            .ignoresSafeArea()
            .onChange(of: scenePhase) { _, phase in
                guard phase == .active else { return }
                Task { await TimerControl.showActivity(TimerState.load()) }
            }
    }
}

private struct SharedScreens: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        IosKt.MainViewController(host: IosHost())
    }

    func updateUIViewController(_ controller: UIViewController, context: Context) {}
}

private final class IosHost: NSObject, AdMataiUI.Host {
    var gameAudio: Bool {
        get { Arcade.enabled }
        set { Arcade.enabled = newValue }
    }
    func playCue(name: String, pitch: Float) { Arcade.play(name,pitch:pitch) }

    func now() -> Int64 { millis(Date()) }

    func state() -> AppState {
        let state = TimerState.load()
        return AppState(customId: state.customId, start: millis(state.start), end: millis(state.end),
                        startLine: state.startLine, alerts: alerts)
    }

    func minutes(customId: String, fallback: Int32) -> Int32 {
        guard let custom = Content.shared.custom(customId) else { return fallback }
        return Int32(TimerState.minutes(custom))
    }

    func choose(customId: String) {
        var state = TimerState.load()
        state.customId = customId
        state.save()
        WidgetCenter.shared.reloadAllTimelines()
    }

    func setMinutes(customId: String, minutes: Int32) {
        guard let custom = Content.shared.custom(customId) else { return }
        TimerState.setMinutes(Int(minutes), custom)
        WidgetCenter.shared.reloadAllTimelines()
    }

    func setAlerts(enabled: Bool) {
        Shared.defaults.set(enabled, forKey: "alerts")
        Task { await TimerControl.scheduleAlert(TimerState.load()) }
    }

    func start() { Task { await TimerControl.start() } }

    func cancel() { Task { await TimerControl.cancel() } }

    /// iOS has no API for adding a widget; the screen shows the instructions instead.
    func canPinWidget() -> Bool { false }

    func pinWidget() -> Bool { false }

    func clock(time: Int64) -> String { Date(timeIntervalSince1970: Double(time) / 1000).clock }

    func opensSettings() -> Bool { UserDefaults.standard.string(forKey: "demo") == "settings" }

    func reducedMotion() -> Bool { UIAccessibility.isReduceMotionEnabled }

    private var alerts: Bool { Shared.defaults.object(forKey: "alerts") as? Bool ?? true }

    private func millis(_ date: Date) -> Int64 { Int64(date.timeIntervalSince1970 * 1000) }
}
