import SwiftUI
import UserNotifications
import WidgetKit

/// Shows the "you are free" banner even while the app is open.
final class AlertDelegate: NSObject, UNUserNotificationCenterDelegate {
    func userNotificationCenter(_ center: UNUserNotificationCenter, willPresent notification: UNNotification) async
        -> UNNotificationPresentationOptions {
        [.banner, .sound]
    }
}

@main
struct AdMataiApp: App {
    private let delegate = AlertDelegate()
    private let demo = UserDefaults.standard.string(forKey: "demo")

    init() {
        UNUserNotificationCenter.current().delegate = delegate
        if let demo { applyDemo(demo) }
    }

    var body: some Scene {
        WindowGroup {
            RootView()
                .environment(\.layoutDirection, .rightToLeft)
                .task {
                    guard demo == nil else { return }
                    _ = try? await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound])
                }
        }
    }

    /// `-demo home|running|released|chooser` puts the app on one screen, for CI screenshots.
    private func applyDemo(_ screen: String) {
        var state = TimerState.load()
        let now = Date()
        state.customId = screen == "chooser" ? nil : "sephardi"
        state.startLine = Content.shared.line("start", "sephardi")
        switch screen {
        case "running": state.start = now.addingTimeInterval(-3 * 3600)
        case "near": state.start = now.addingTimeInterval(-5.5 * 3600)
        case "released": state.start = now.addingTimeInterval(-6 * 3600 - 60)
        default: state.start = Date(timeIntervalSince1970: 0)
        }
        let idle = state.start.timeIntervalSince1970 == 0
        state.end = idle ? state.start : state.start.addingTimeInterval(6 * 3600)
        state.save()
    }
}
