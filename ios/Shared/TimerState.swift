import ActivityKit
import Foundation
import UserNotifications
import WidgetKit

enum Shared {
    private static let wanted = "group.app.admatai"

    /// The App Group this build was really signed with. Sideloading tools often rename it,
    /// so the name is read from the embedded provisioning profile instead of being assumed.
    static let group: String = {
        let groups = signedGroups().sorted()
        if groups.contains(wanted) { return wanted }
        return groups.first(where: { $0.contains("admatai") }) ?? groups.first ?? wanted
    }()

    private static func signedGroups() -> [String] {
        guard let url = Bundle.main.url(forResource: "embedded", withExtension: "mobileprovision"),
              let data = try? Data(contentsOf: url),
              let start = data.range(of: Data("<?xml".utf8)),
              let end = data.range(of: Data("</plist>".utf8)),
              let root = try? PropertyListSerialization.propertyList(
                from: data.subdata(in: start.lowerBound..<end.upperBound), format: nil) as? [String: Any],
              let entitlements = root["Entitlements"] as? [String: Any] else { return [] }
        return entitlements["com.apple.security.application-groups"] as? [String] ?? []
    }

    private static var container: URL? {
        FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: group)
    }

    /// False when the sideloading tool did not sign the App Group; app and widget then keep separate state.
    static var isShared: Bool { container != nil }

    static var defaults: UserDefaults { isShared ? UserDefaults(suiteName: group) ?? .standard : .standard }

    static var folder: URL {
        if let container { return container }
        let url = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
        try? FileManager.default.createDirectory(at: url, withIntermediateDirectories: true)
        return url
    }
}

enum Phase { case idle, running, released }

struct TimerState {
    var customId: String?
    var start: Date
    var end: Date
    var startLine: String

    static func load() -> TimerState {
        let d = Shared.defaults
        return TimerState(customId: (d.string(forKey: "custom") ?? "sephardi") == "chooser" ? nil : (d.string(forKey: "custom") ?? "sephardi"),
                          start: Date(timeIntervalSince1970: d.double(forKey: "start")),
                          end: Date(timeIntervalSince1970: d.double(forKey: "end")),
                          startLine: d.string(forKey: "startLine") ?? "")
    }

    func save() {
        let d = Shared.defaults
        d.set(customId ?? "chooser", forKey: "custom")
        d.set(start.timeIntervalSince1970, forKey: "start")
        d.set(end.timeIntervalSince1970, forKey: "end")
        d.set(startLine, forKey: "startLine")
    }

    static func minutes(_ custom: Custom) -> Int {
        let value = Shared.defaults.integer(forKey: "minutes_" + custom.id)
        return value > 0 ? value : custom.minutes
    }

    static func setMinutes(_ value: Int, _ custom: Custom) {
        Shared.defaults.set(value, forKey: "minutes_" + custom.id)
    }

    func phase(at date: Date = Date()) -> Phase {
        if start.timeIntervalSince1970 == 0 { return .idle }
        if date < end { return .running }
        return date < end.addingTimeInterval(3600) ? .released : .idle
    }

    func fraction(at date: Date = Date()) -> Double {
        let total = end.timeIntervalSince(start)
        return total <= 0 ? 0 : min(max(date.timeIntervalSince(start) / total, 0), 1)
    }
}

struct TimerAttributes: ActivityAttributes {
    struct ContentState: Codable, Hashable { var line: String }
    var start: Date
    var end: Date
    var mascot: String
}

/// Starting, stopping and everything scheduled around the countdown.
enum TimerControl {
    private static let doneId = "done"

    static func start() async {
        var state = TimerState.load()
        let content = Content.shared
        guard let custom = content.custom(state.customId) else { return }
        guard state.phase() != .running else { return }
        state.start = Date()
        state.end = state.start.addingTimeInterval(Double(TimerState.minutes(custom)) * 60)
        state.startLine = content.line("start", custom.id, previous: state.startLine)
        state.save()
        await scheduleAlert(state)
        await popUp(state.startLine)
        await showActivity(state)
        WidgetCenter.shared.reloadAllTimelines()
    }

    static func cancel() async {
        var state = TimerState.load()
        state.start = Date(timeIntervalSince1970: 0)
        state.end = state.start
        state.save()
        UNUserNotificationCenter.current().removePendingNotificationRequests(withIdentifiers: [doneId])
        await endActivities()
        WidgetCenter.shared.reloadAllTimelines()
    }

    /// The line that pops up as a banner when the wait begins, also from the widget.
    private static func popUp(_ line: String) async {
        let banner = UNMutableNotificationContent()
        banner.title = line
        try? await UNUserNotificationCenter.current()
            .add(UNNotificationRequest(identifier: "start", content: banner, trigger: nil))
    }

    static func scheduleAlert(_ state: TimerState) async {
        UNUserNotificationCenter.current().removePendingNotificationRequests(withIdentifiers: [doneId])
        guard Shared.defaults.object(forKey: "alerts") as? Bool != false else { return }
        let wait = state.end.timeIntervalSinceNow
        guard wait > 0 else { return }
        let alert = UNMutableNotificationContent()
        alert.title = Content.shared.text("doneNotification")
        alert.body = Content.shared.line("released", state.customId)
        alert.sound = .default
        let trigger = UNTimeIntervalNotificationTrigger(timeInterval: wait, repeats: false)
        try? await UNUserNotificationCenter.current()
            .add(UNNotificationRequest(identifier: doneId, content: alert, trigger: trigger))
    }

    /// Succeeds only in the app process; in the widget process the request throws and is ignored.
    static func showActivity(_ state: TimerState) async {
        await endActivities()
        guard state.phase() == .running else { return }
        let attributes = TimerAttributes(start: state.start, end: state.end,
                                         mascot: Theme.shared.mascot(state.customId))
        let content = ActivityContent(state: TimerAttributes.ContentState(line: state.startLine),
                                      staleDate: state.end)
        _ = try? Activity.request(attributes: attributes, content: content)
    }

    private static func endActivities() async {
        for activity in Activity<TimerAttributes>.activities {
            await activity.end(nil, dismissalPolicy: .immediate)
        }
    }
}
