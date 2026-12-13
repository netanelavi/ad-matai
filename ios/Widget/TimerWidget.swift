import AppIntents
import SwiftUI
import WidgetKit

struct Entry: TimelineEntry {
    let date: Date
    let state: TimerState
    let line: String
}

struct Provider: TimelineProvider {
    /// How often the liquid level steps; the digits themselves are live.
    private let step: TimeInterval = 300

    func placeholder(in context: Context) -> Entry { entry(Date(), TimerState.load()) }

    func getSnapshot(in context: Context, completion: @escaping (Entry) -> Void) {
        completion(entry(Date(), TimerState.load()))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<Entry>) -> Void) {
        let state = TimerState.load()
        var dates = [Date()]
        if state.phase() == .running {
            dates += stride(from: Date().addingTimeInterval(step), to: state.end, by: step)
            dates += [state.end, state.end.addingTimeInterval(3600)]
        } else if state.phase() == .released {
            dates.append(state.end.addingTimeInterval(3600))
        }
        completion(Timeline(entries: dates.map { entry($0, state) }, policy: .never))
    }

    private func entry(_ date: Date, _ state: TimerState) -> Entry {
        let content = Content.shared
        let line: String
        switch state.phase(at: date) {
        case .idle: line = ""
        case .running:
            line = state.fraction(at: date) < 0.5 ? state.startLine : content.line("midway", state.customId)
        case .released: line = content.line("released", state.customId)
        }
        return Entry(date: date, state: state, line: line)
    }
}

struct TimerWidgetView: View {
    @Environment(\.widgetFamily) private var family
    let entry: Entry
    private let theme = Theme.shared
    private let content = Content.shared

    private var phase: Phase { entry.state.phase(at: entry.date) }

    private var fraction: Double {
        switch phase {
        case .idle: return 0
        case .running: return max(entry.state.fraction(at: entry.date), 0.06)
        case .released: return 1
        }
    }

    var body: some View {
        Group {
            if family == .accessoryRectangular {
                lockScreen.containerBackground(.clear, for: .widget)
            } else {
                home.containerBackground(for: .widget) { Liquid(fraction: fraction, shift: fraction * 7) }
            }
        }
        .environment(\.layoutDirection, .rightToLeft)
    }

    @ViewBuilder private var home: some View {
        VStack(spacing: 4) {
            switch phase {
            case .idle: idle
            case .running:
                label(theme.mascot(entry.state.customId) + " " + content.text("running"), 13)
                countdown.font(theme.face(family == .systemSmall ? 30 : 44))
                label(content.text("until") + " " + entry.state.end.clock, 13)
                label(entry.line, 11)
            case .released:
                label(theme.mascot(entry.state.customId), 30)
                label(content.text("releasedTitle"), 32)
                label(entry.line, 12)
            }
        }
        .foregroundStyle(theme.ink)
        .shadow(color: theme.background, radius: 3, y: 2)
    }

    @ViewBuilder private var idle: some View {
        if content.custom(entry.state.customId) == nil {
            label(content.text("who"), 13)
            ForEach(content.customs) { custom in
                Button(intent: PickCustomIntent(custom.id)) { pill(theme.mascot(custom.id) + " " + custom.name, 13) }
                    .buttonStyle(.plain)
            }
        } else {
            label(theme.mascot(entry.state.customId), 34)
            if Shared.isShared {
                Button(intent: StartLiveTimerIntent()) { pill(content.text("start"), 18) }.buttonStyle(.plain)
            } else {
                Button(intent: StartTimerIntent()) { pill(content.text("start"), 18) }.buttonStyle(.plain)
            }
        }
    }

    private var countdown: some View {
        Text(timerInterval: entry.state.start...entry.state.end, countsDown: true)
            .monospacedDigit()
            .multilineTextAlignment(.center)
            .environment(\.layoutDirection, .leftToRight)
    }

    @ViewBuilder private var lockScreen: some View {
        if phase == .running {
            VStack(alignment: .leading) {
                Text(content.text("running")).font(theme.face(12))
                countdown.font(theme.face(20))
                ProgressView(timerInterval: entry.state.start...entry.state.end, countsDown: false) {
                    EmptyView()
                } currentValueLabel: {
                    EmptyView()
                }
            }
        } else {
            Text(content.text(phase == .released ? "releasedTitle" : "start")).font(theme.face(16))
        }
    }

    private func label(_ text: String, _ size: Double) -> some View {
        Text(text).font(theme.face(size)).lineLimit(1).minimumScaleFactor(0.6)
    }

    private func pill(_ text: String, _ size: Double) -> some View {
        Text(text).font(theme.face(size)).lineLimit(1).minimumScaleFactor(0.6)
            .foregroundStyle(theme.onAccent)
            .shadow(radius: 0)
            .padding(.horizontal, 12)
            .padding(.vertical, size / 3)
            .background(theme.accent, in: Capsule())
    }
}

struct TimerWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "timer", provider: Provider()) { TimerWidgetView(entry: $0) }
            .configurationDisplayName(Content.shared.text("appName"))
            .description(Content.shared.text("start"))
            .supportedFamilies([.systemSmall, .systemMedium, .accessoryRectangular])
    }
}

@main
struct AdMataiWidgets: WidgetBundle {
    var body: some Widget {
        TimerWidget()
        TimerLiveActivity()
    }
}
