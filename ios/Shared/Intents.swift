import AppIntents
import WidgetKit

/// Runs inside the widget process: works even without a shared App Group.
struct StartTimerIntent: AppIntent {
    static var title: LocalizedStringResource = "Start the wait"

    func perform() async throws -> some IntentResult {
        await TimerControl.start()
        return .result()
    }
}

/// Runs inside the app process, which is allowed to start the Live Activity.
struct StartLiveTimerIntent: LiveActivityIntent {
    static var title: LocalizedStringResource = "Start the wait with Live Activity"

    func perform() async throws -> some IntentResult {
        await TimerControl.start()
        return .result()
    }
}

struct PickCustomIntent: AppIntent {
    static var title: LocalizedStringResource = "Pick a custom"

    @Parameter(title: "Custom")
    var customId: String

    init() {}

    init(_ customId: String) { self.customId = customId }

    func perform() async throws -> some IntentResult {
        var state = TimerState.load()
        state.customId = customId
        state.save()
        WidgetCenter.shared.reloadAllTimelines()
        return .result()
    }
}
