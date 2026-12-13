import AppIntents
import SwiftUI
import WidgetKit

struct Entry: TimelineEntry {
    let date: Date
    let state: TimerState
    let line: String
}

struct Provider: TimelineProvider {
    /// Entries are free to pre-render, so the first half hour steps every minute: each step
    /// cross-fades the liquid, which is the closest a widget gets to a moving wave.
    private let step: TimeInterval = 60
    private let window: TimeInterval = 1800

    func placeholder(in context: Context) -> Entry { entry(Date(), TimerState.load()) }

    func getSnapshot(in context: Context, completion: @escaping (Entry) -> Void) {
        completion(entry(Date(), TimerState.load()))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<Entry>) -> Void) {
        let state = TimerState.load()
        let now = Date()
        var dates = [now]
        var policy = TimelineReloadPolicy.never
        if state.phase() == .running {
            let until = min(state.end, now.addingTimeInterval(window))
            dates += stride(from: now.addingTimeInterval(step), to: until, by: step)
            if until >= state.end {
                dates += [state.end, state.end.addingTimeInterval(3600)]
            } else {
                dates.append(until)
                policy = .after(until)
            }
        } else if state.phase() == .released {
            dates.append(state.end.addingTimeInterval(3600))
        }
        completion(Timeline(entries: dates.map { entry($0, state) }, policy: policy))
    }

    private func entry(_ date: Date, _ state: TimerState) -> Entry {
        let content = Content.shared
        let line: String
        switch state.phase(at: date) {
        case .idle: line = ""
        case .running:
            line = content.line(content.stage(state.fraction(at: date)), state.customId)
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
        case .idle: return 1
        case .running: return max(entry.state.fraction(at: entry.date), 0.06)
        case .released: return 1
        }
    }

    /// The wave slides a little with every entry, so consecutive entries never look identical.
    private var drift: Double { (entry.date.timeIntervalSinceReferenceDate / 60 * 0.27).truncatingRemainder(dividingBy: 1) }

    var body: some View {
        Group {
            if family == .accessoryRectangular {
                lockScreen.containerBackground(.clear, for: .widget)
            } else {
                home.containerBackground(for: .widget) { theme.background }
            }
        }
        .environment(\.layoutDirection, .rightToLeft)
    }

    private var home: some View {
        GeometryReader { geo in
            let d = min(geo.size.width, geo.size.height)
            ZStack {
                Liquid(fraction: fraction, shift: drift)
                    .clipShape(Circle())
                    .overlay(Circle().fill(RadialGradient(
                        colors:[theme.background.opacity(0.02),theme.background.opacity(0.27),theme.ink.opacity(0.43),theme.ink.opacity(0.08)],
                        center:.center,startRadius:d*0.35,endRadius:d*0.5)))
                    .overlay(Circle().strokeBorder(LinearGradient(
                        colors:[theme.ink,theme.ink.opacity(0.42),theme.ink,theme.foam,theme.ink],
                        startPoint:.topLeading,endPoint:.bottomTrailing),lineWidth:d*0.023))
                    .overlay(Circle().inset(by:d*0.046).stroke(theme.ink.opacity(0.5),lineWidth:1))
                    .overlay(Circle().inset(by:d*0.07).trim(from:0.58,to:0.69)
                        .stroke(theme.ink,style:StrokeStyle(lineWidth:d*0.024,lineCap:.round)))
                    .id(entry.date)
                    .transition(.opacity)
                if phase == .running {
                    VStack(spacing:d*0.018) {
                        RivalPair(row:min(3,Int(fraction*4)),meat:true).frame(width:d*0.51,height:d*0.30)
                        countdown.font(theme.face(d*0.16)).lineLimit(1).minimumScaleFactor(0.7)
                            .frame(width:d*0.77,height:d*0.21)
                            .background(theme.background.opacity(0.38),in:Capsule())
                            .contentTransition(.numericText(countsDown:true))
                        label(content.text("until")+" "+entry.state.end.clock,d*0.08)
                        label(entry.line,d*0.068).frame(width:d*0.61).id(entry.line).transition(.push(from:.bottom))
                    }.offset(y:-d*0.035)
                } else {
                    idle.frame(width:d*0.78,height:d*0.80)
                }
            }
            .frame(width:d,height:d)
            .position(x:geo.size.width/2,y:geo.size.height/2)
            .animation(.easeInOut(duration:0.8),value:entry.date)
        }
        .foregroundStyle(theme.ink)
        .shadow(color:theme.background.opacity(0.52),radius:2,y:2)
    }

    @ViewBuilder private var idle: some View {
        if content.custom(entry.state.customId) == nil {
            VStack(spacing:2) { ForEach(content.customs) { custom in
                Button(intent: PickCustomIntent(custom.id)) { pill(custom.name, 10) }
                    .buttonStyle(.plain)
            } }
        } else {
            if Shared.isShared {
                Button(intent: StartLiveTimerIntent()) { startFace }.buttonStyle(.plain)
            } else {
                Button(intent: StartTimerIntent()) { startFace }.buttonStyle(.plain)
            }
        }
    }

    private var startFace: some View {
        VStack(spacing: 2) {
            RivalPair(row:0,meat:false).frame(width:family == .systemLarge ? 220 : 98,height:family == .systemLarge ? 135 : 62)
            label(content.text("releasedTitle"), family == .systemLarge ? 30 : 15)
            pill(content.text("start"), family == .systemLarge ? 26 : 14)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .contentShape(Rectangle())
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
            .contentMarginsDisabled()
            .supportedFamilies([.systemSmall, .systemLarge, .accessoryRectangular])
    }
}

@main
struct AdMataiWidgets: WidgetBundle {
    var body: some Widget {
        TimerWidget()
        TimerLiveActivity()
    }
}
