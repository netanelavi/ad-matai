import SwiftUI
import UIKit
import UniformTypeIdentifiers
import WidgetKit

private let theme = Theme.shared
private let content = Content.shared

struct RootView: View {
    @Environment(\.scenePhase) private var scenePhase
    @State private var state = TimerState.load()
    @State private var settings = UserDefaults.standard.string(forKey: "demo") == "settings"
    @State private var fontVersion = 0

    var body: some View {
        TimelineView(.periodic(from: .now, by: 0.5)) { timeline in
            ZStack(alignment: .topTrailing) {
                theme.background.ignoresSafeArea()
                if state.customId == nil || settings {
                    SettingsView(state: $state, onClose: { settings = false }, onFontChange: { fontVersion += 1 })
                        .onAppear { settings = true }
                } else {
                    main(at: max(timeline.date, Date()))
                        .transition(.scale(scale: 0.9).combined(with: .opacity))
                    Button { Arcade.play("slide"); settings = true } label: { Image(systemName: "gearshape.fill").font(.title2).padding(12).background(theme.background.opacity(0.22), in: Circle()) }.padding(12)
                }
            }
            .animation(.spring(duration: 0.45, bounce: 0.35), value: state.phase(at: Date()))
        }
        .id(fontVersion)
        .foregroundStyle(theme.ink)
        .onChange(of: scenePhase) { _, phase in
            guard phase == .active else { return }
            state = TimerState.load()
            Task { await TimerControl.showActivity(state) }
        }
    }

    @ViewBuilder private func main(at now: Date) -> some View {
        Disco(state: state, now: now) {
            if state.phase() == .running { run(TimerControl.cancel) }
            else { run(TimerControl.start) }
        }
    }

    private func run(_ action: @escaping () async -> Void) {
        Task { @MainActor in
            await action()
            state = TimerState.load()
        }
    }
}

/// A line that rolls over every few seconds.
private struct Ticker: View {
    let moment: String
    let customId: String?
    let size: Double
    @State private var line = ""

    var body: some View {
        Text(line)
            .font(theme.face(size))
            .multilineTextAlignment(.center)
            .id(line)
            .transition(.push(from: .bottom))
            .task {
                line = content.line(moment, customId)
                while !Task.isCancelled {
                    try? await Task.sleep(for: .seconds(3.5))
                    withAnimation(.spring) { line = content.line(moment, customId, previous: line) }
                }
            }
    }
}

private struct Mascot: View {
    let customId: String?
    let size: Double
    var nudge = 0
    var onPoke: (() -> Void)?
    @State private var up = false
    @State private var spin = 0.0

    var body: some View {
        Text(theme.mascot(customId))
            .font(.system(size: size))
            .offset(y: up ? -10 : 0)
            .scaleEffect(up ? 1.06 : 1)
            .keyframeAnimator(initialValue: 0.0, trigger: nudge) { view, angle in
                view.rotationEffect(.degrees(angle))
            } keyframes: { _ in
                for angle in [-25.0, 25, -18, 18, -9, 0] { LinearKeyframe(angle, duration: 0.07) }
            }
            .rotationEffect(.degrees(spin))
            .onTapGesture {
                guard let onPoke else { return }
                withAnimation(.spring(duration: 0.7, bounce: 0.4)) { spin += 360 }
                onPoke()
            }
            .allowsHitTesting(onPoke != nil)
            .onAppear {
                withAnimation(.easeInOut(duration: 0.55).repeatForever(autoreverses: true)) { up = true }
            }
    }
}

/// Squishes when pressed.
private struct Squishy: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.87 : 1)
            .animation(.spring(duration: 0.3, bounce: 0.6), value: configuration.isPressed)
            .sensoryFeedback(.impact, trigger: configuration.isPressed)
    }
}

private struct PillLabel: View {
    let text: String
    var size: Double = 20

    var body: some View {
        Text(text)
            .font(theme.face(size))
            .foregroundStyle(theme.onAccent)
            .padding(.horizontal, 24)
            .padding(.vertical, 14)
            .background(theme.accent, in: Capsule())
    }
}

private struct Disco: View {
    let state: TimerState
    let now: Date
    let action: () -> Void
    @State private var pair = 0
    @State private var impact = Impact()
    @State private var confirm = false
    @State private var joke = ""
    @Environment(\.accessibilityReduceMotion) private var reduced
    private var running: Bool { state.phase(at: now) == .running }
    private var done: Bool { state.phase(at: now) == .released }
    private var progress: Double { running ? state.fraction(at: now) : 1 }
    private var status: String {
        if done { return content.text("releasedSub") }
        if running { return content.text("running")+"  ·  "+content.text("until") + " " + state.end.clock }
        guard let custom = content.custom(state.customId) else { return "" }
        return content.durationLabel(TimerState.minutes(custom))
    }
    private var clock: String {
        if !running { return content.text("releasedTitle") }
        let left = max(0, Int(ceil(state.end.timeIntervalSince(now))))
        return String(format: "%d:%02d:%02d",left/3600,left/60%60,left%60)
    }
    private var moment: String { running ? content.stage(progress) : (done ? "released" : "idle") }

    var body: some View {
        GeometryReader { geo in
            let d: CGFloat = min(geo.size.width*0.94,geo.size.height*0.53,420)
            ZStack {
                ocean.ignoresSafeArea()
                if done && !reduced { Confetti().ignoresSafeArea().allowsHitTesting(false) }
                VStack(spacing: 0) {
                    Spacer()
                    Text(content.text("appName")).font(theme.face(34))
                    Text(status).font(theme.face(17))
                    Spacer()
                    dial(d)
                    Spacer()
                    Group {
                        if !joke.isEmpty { Text(joke).font(theme.face(18)) }
                        else if running && now.timeIntervalSince(state.start)<4 { Text(state.startLine).font(theme.face(18)) }
                        else { Ticker(moment: moment, customId: state.customId, size: 18).id(moment) }
                    }
                    .multilineTextAlignment(.center).lineLimit(3).minimumScaleFactor(0.76)
                    .padding(.horizontal,24).frame(height: 70)
                    Spacer()
                    Button {
                        if running && !confirm { Arcade.play("pop"); confirm = true }
                        else { Arcade.play(running ? "back" : "start"); confirm = false; action() }
                    } label: {
                        Text(content.text(confirm ? "cancelConfirm" : (running ? "cancel" : "start")))
                            .font(theme.face(running ? 18 : 24))
                            .foregroundStyle(running ? theme.ink : theme.onAccent)
                            .padding(.vertical,14).frame(width:min(geo.size.width*0.81,320))
                            .background(running ? theme.surface.opacity(0.72) : theme.accent,in: Capsule())
                            .overlay(Capsule().stroke(theme.ink.opacity(0.54),lineWidth:1))
                    }.buttonStyle(Squishy())
                        .id(running)
                        .transition(.asymmetric(insertion:.move(edge:.leading),removal:.move(edge:.trailing)))
                    Spacer()
                }
                .shadow(color:theme.background.opacity(0.46),radius:4,y:3)
            }
            .simultaneousGesture(DragGesture(minimumDistance: 4).onChanged { value in
                impact = Impact(x: value.location.x / geo.size.width, date: Date())
            })
        }
        .task(id: confirm) {
            if confirm { try? await Task.sleep(for: .seconds(4)); if !Task.isCancelled { confirm = false } }
        }
        .task(id: pair) {
            try? await Task.sleep(for:.seconds(16))
            if !Task.isCancelled { withAnimation(.spring) { pair = (pair+1)%4 } }
        }
        .task(id: joke) {
            if !joke.isEmpty { try? await Task.sleep(for: .seconds(4)); if !Task.isCancelled { joke = "" } }
        }
        .onChange(of: done) { _,value in
            if value && abs(now.timeIntervalSince(state.end)) < 2 { Arcade.play("win") }
        }
        .onChange(of: moment) { _,_ in joke = ""; confirm = false }
    }

    private var ocean: some View {
        TimelineView(.animation(minimumInterval: 1.0/60,paused: reduced)) { timeline in
            let t = timeline.date.timeIntervalSinceReferenceDate / theme.wave.seconds
            let shift = t.truncatingRemainder(dividingBy: 1)
            Liquid(fraction: running ? min(0.965,max(0.035,progress)) : progress,
                   shift: shift,impact: impact,age: timeline.date.timeIntervalSince(impact.date))
                .overlay(LinearGradient(colors:[theme.background.opacity(0.23),theme.background.opacity(0),theme.background.opacity(0.72)],startPoint:.top,endPoint:.bottom))
                .overlay {
                    Canvas { ctx,size in
                        for i in 0..<9 {
                            let x = size.width * (i%2 == 0 ? 0.055 : 0.945)
                            let y = size.height * (1-(shift + Double(i)*0.137).truncatingRemainder(dividingBy: 1))
                            let r = Double(5+i%3*4)
                            ctx.stroke(Path(ellipseIn: CGRect(x:x-r,y:y-r,width:r*2,height:r*2)),with:.color(theme.ink.opacity(0.55)))
                            ctx.fill(Path(ellipseIn: CGRect(x:x-r/2,y:y-r/2,width:r/3,height:r/3)),with:.color(theme.ink))
                        }
                    }
                }
        }
    }

    private func dial(_ d: CGFloat) -> some View {
        TimelineView(.animation(minimumInterval: 1.0/60,paused: reduced)) { timeline in
            let t = timeline.date.timeIntervalSinceReferenceDate * 2.24
            ZStack {
                Canvas { ctx,size in
                    let r: Double = size.width/2
                    for i in 0..<80 {
                        let a = Double(i)*Double.pi/40 - Double.pi/2
                        let len = 0.035+0.052*abs(sin(t*2+Double(i)*0.47))
                        func point(_ v: Double) -> CGPoint {
                            CGPoint(x:r+r*v*cos(a),y:r+r*v*sin(a))
                        }
                        var path = Path()
                        path.move(to:point(0.875))
                        path.addLine(to:point(0.875+len))
                        let tint = Double(i)<progress*80 ? theme.foam : theme.ink.opacity(0.6)
                        ctx.stroke(path,with:.color(tint),style:StrokeStyle(lineWidth:r*0.015,lineCap:.round))
                    }
                }
                Circle().fill(LinearGradient(colors:[theme.ink.opacity(0.36),theme.ink.opacity(0.04),theme.background.opacity(0.42)],startPoint:.top,endPoint:.bottom))
                    .overlay(Circle().stroke(LinearGradient(colors:[theme.ink,theme.ink.opacity(0.26),theme.foam,theme.ink],startPoint:.topLeading,endPoint:.bottomTrailing),lineWidth:d*0.018))
                    .overlay(Circle().inset(by:d*0.02).stroke(theme.ink.opacity(0.65),lineWidth:1))
                    .frame(width:d*0.83)
                Circle().trim(from:0.59,to:0.68).stroke(theme.ink,style:StrokeStyle(lineWidth:4,lineCap:.round))
                    .frame(width:d*0.76).rotationEffect(.degrees(6*sin(t)))
                RivalPair(row:pair,meat:running,beat:t)
                    .frame(width:d*0.71,height:d*0.50)
                    .offset(y:-d*0.124)
                    .id(pair*2+(running ? 1 : 0)).transition(.scale.combined(with:.opacity))
                    .contentShape(Rectangle())
                    .onTapGesture {
                        Arcade.play("pop")
                        withAnimation(.spring(duration:0.5,bounce:0.36)) {
                            pair = (pair+1)%4
                            joke = content.line("duel"+String(pair),running ? "meat" : "dairy",previous:joke)
                        }
                    }
                Text(clock).font(theme.face(d*(running ? 0.134 : 0.105))).monospacedDigit()
                    .lineLimit(1).minimumScaleFactor(0.7).frame(width:d*0.68).offset(y:d*0.19)
            }.frame(width:d,height:d)
        }
    }
}

private struct Confetti: View {
    var body: some View {
        TimelineView(.animation) { timeline in
            Canvas { context, size in
                let t = timeline.date.timeIntervalSinceReferenceDate / 3.5
                let colors = [theme.accent, theme.ink, theme.meat, theme.inkSoft]
                for i in 0..<36 {
                    let x = size.width * (Double(i) * 0.6180339).truncatingRemainder(dividingBy: 1)
                    let y = size.height * (t + Double(i) * 0.137).truncatingRemainder(dividingBy: 1)
                    let r = Double(4 + i % 5)
                    context.fill(Path(ellipseIn: CGRect(x: x, y: y, width: r * 2, height: r * 2)),
                                 with: .color(colors[i % colors.count]))
                }
            }
        }
        .allowsHitTesting(false)
    }
}

private struct SettingsView: View {
    @Binding var state: TimerState
    let onClose: () -> Void
    let onFontChange: () -> Void
    @State private var picking = false
    @State private var note = ""
    @State private var version = 0
    @State private var entered = false
    @State private var hits: [String:Date] = [:]
    @State private var sound = Arcade.enabled
    @State private var phrases = Dictionary(uniqueKeysWithValues: content.customs.map { ($0.id,content.line("choice",$0.id)) })
    private static let cast = ["hotdog","fish","steak","dj"].map { name in
        UIImage(contentsOfFile: Bundle.main.bundleURL.appendingPathComponent("themes/tablecloth/"+name+".png").path) ?? UIImage()
    }

    var body: some View {
        let firstRun = state.customId == nil
        ScrollView {
            VStack(spacing: 10) {
                Text(content.text(firstRun ? "who" : "settings")).font(theme.face(30))
                if let custom = content.custom(state.customId) {
                    Text(content.text("wait")+"  ·  "+content.durationLabel(TimerState.minutes(custom)))
                        .font(theme.face(17)).foregroundStyle(theme.accent)
                } else {
                    Text(content.text("choose")).font(theme.face(17)).foregroundStyle(theme.accent)
                }
                if state.phase() == .running { Text(content.text("next")).font(theme.face(14)) }
                ForEach(Array(content.customs.enumerated()), id: \.element.id) { index, custom in
                    card(custom, index)
                        .modifier(Fly(entered:entered,order:index))
                }
                if !firstRun, let custom = content.custom(state.customId) {
                    choices(content.durations.map { content.durationLabel($0) },
                            content.durations.firstIndex(of: TimerState.minutes(custom))) { i in
                        note = ""
                        Arcade.play("pop",pitch:0.9+Float(i)*0.13)
                        let minutes = content.durations[i]
                        if minutes == 360 && TimerState.minutes(custom) != 360 {
                            note = content.line("switchedToSix", custom.id)
                        }
                        TimerState.setMinutes(minutes, custom)
                        version += 1
                    }
                    .modifier(Fly(entered:entered,order:4))
                    if custom.id == "other" {
                        Stepper(content.durationLabel(TimerState.minutes(custom)),value: Binding(
                            get: { TimerState.minutes(custom) },
                            set: { TimerState.setMinutes($0,custom); version += 1 }
                        ),in: 1...1440).font(theme.face(16))
                    }
                    Toggle(content.text("sounds"),isOn:$sound)
                        .font(theme.face(17))
                        .onChange(of:sound) { _,enabled in Arcade.enabled = enabled; Arcade.play("pop") }
                        .modifier(Fly(entered:entered,order:5))
                    Toggle(content.text("alerts"), isOn: Binding(
                        get: { Shared.defaults.object(forKey: "alerts") as? Bool ?? true },
                        set: { enabled in
                            Arcade.play("pop")
                            note = content.text(enabled ? "alertsOn" : "alertsOff")
                            Shared.defaults.set(enabled,forKey:"alerts")
                            version += 1
                            Task { await TimerControl.scheduleAlert(state) }
                        }
                    )).font(theme.face(17))
                    .modifier(Fly(entered:entered,order:6))
                    Text(content.text("pinNote")).font(theme.face(15)).foregroundStyle(theme.accent)
                    Text(content.text("pinHelp")).font(theme.face(15)).multilineTextAlignment(.center)
                    if !note.isEmpty { Text(note).font(theme.face(17)).foregroundStyle(theme.accent) }
                    Button {
                        guard entered else { return }
                        Arcade.play("back")
                        entered = false
                        DispatchQueue.main.asyncAfter(deadline:.now()+0.38) { onClose() }
                    } label: { PillLabel(text: content.text("close")) }
                    .buttonStyle(Squishy()).modifier(Fly(entered:entered,order:7))
                }
            }
            .id(version)
            .padding(20)
            .frame(maxWidth: .infinity)
        }
        .foregroundStyle(theme.ink)
        .background {
            Cloth(base:theme.background)
                .overlay(LinearGradient(colors:[theme.dairy.opacity(0.32),theme.background.opacity(0.84)],startPoint:.top,endPoint:.bottom))
                .ignoresSafeArea()
        }
        .onAppear { entered = true }
        .fileImporter(isPresented: $picking, allowedContentTypes: [.font]) { result in
            guard case .success(let url) = result else { return }
            note = importFont(url) ? "" : content.text("fontError")
            fontChanged()
        }
    }

    private func card(_ custom: Custom, _ index: Int) -> some View {
        let chosen = custom.id == state.customId
        let fill = [theme.meat,theme.dairy,theme.surface,theme.foam][index%4]
        let message = phrases[custom.id] ?? ""
        return Button {
            Arcade.play("pick",pitch:0.88+Float(index)*0.095)
            hits[custom.id] = Date()
            UISelectionFeedbackGenerator().selectionChanged()
            withAnimation(.spring(duration:0.44,bounce:0.37)) {
                phrases[custom.id] = content.line("choice",custom.id,previous:message)
                state.customId = custom.id
                note = ""
            }
            state.save()
            WidgetCenter.shared.reloadAllTimelines()
        } label: {
            HStack(spacing:10) {
                PartyFace(image:Self.cast[index%4],chosen:chosen,index:index,hit:hits[custom.id] ?? .distantPast)
                VStack(alignment:.leading,spacing:4) {
                    HStack {
                        Text(custom.name).font(theme.face(21))
                        Spacer()
                        Text(content.durationLabel(TimerState.minutes(custom))).font(theme.face(14)).foregroundStyle(theme.accent)
                    }
                    Text(message).font(theme.face(13)).foregroundStyle(theme.inkSoft)
                        .lineLimit(2).minimumScaleFactor(0.85).id(message).transition(.push(from:.bottom))
                }
            }
            .padding(.horizontal,14).padding(.vertical,7)
            .background(LinearGradient(colors:[fill.opacity(0.72),theme.background.opacity(0.90)],startPoint:.topLeading,endPoint:.bottomTrailing),in:RoundedRectangle(cornerRadius:28))
            .overlay(RoundedRectangle(cornerRadius:28).stroke(chosen ? theme.accent : theme.ink.opacity(0.44),lineWidth:chosen ? 3 : 1))
        }.buttonStyle(Squishy())
    }

    private func choices(_ names: [String], _ selected: Int?, _ pick: @escaping (Int) -> Void) -> some View {
        HStack(spacing: 8) {
            ForEach(Array(names.enumerated()), id: \.offset) { i, name in
                Button { pick(i) } label: {
                    Text(name)
                        .font(theme.face(16))
                        .foregroundStyle(i == selected ? theme.onAccent : theme.ink)
                        .padding(.horizontal, 14)
                        .padding(.vertical, 10)
                        .background(i == selected ? theme.accent : theme.background, in: Capsule())
                }
                .buttonStyle(Squishy())
            }
        }
    }

    private func fontChanged() {
        version += 1
        onFontChange()
        WidgetCenter.shared.reloadAllTimelines()
    }

    private func importFont(_ url: URL) -> Bool {
        let scoped = url.startAccessingSecurityScopedResource()
        defer { if scoped { url.stopAccessingSecurityScopedResource() } }
        guard Theme.postScriptName(url) != nil, let data = try? Data(contentsOf: url) else { return false }
        return (try? data.write(to: Theme.userFontURL, options: .atomic)) != nil
    }
}
