import SwiftUI
import UniformTypeIdentifiers
import WidgetKit

private let theme = Theme.shared
private let content = Content.shared

struct RootView: View {
    @Environment(\.scenePhase) private var scenePhase
    @State private var state = TimerState.load()
    @State private var settings = false
    @State private var fontVersion = 0

    var body: some View {
        TimelineView(.periodic(from: .now, by: 0.5)) { timeline in
            ZStack(alignment: .topTrailing) {
                theme.background.ignoresSafeArea()
                screen(at: max(timeline.date, Date()))
                    .transition(.scale(scale: 0.9).combined(with: .opacity))
                if state.customId != nil {
                    Button { settings = true } label: { Text("⚙️").font(.title) }.padding(18)
                }
            }
            .animation(.spring(duration: 0.45, bounce: 0.35), value: state.phase(at: Date()))
        }
        .id(fontVersion)
        .foregroundStyle(theme.ink)
        .sheet(isPresented: $settings) {
            SettingsView(state: $state, onFontChange: { fontVersion += 1 })
                .environment(\.layoutDirection, .rightToLeft)
                .presentationDetents([.medium, .large])
        }
        .onChange(of: scenePhase) { _, phase in
            guard phase == .active else { return }
            state = TimerState.load()
            Task { await TimerControl.showActivity(state) }
        }
    }

    @ViewBuilder private func screen(at now: Date) -> some View {
        if state.customId == nil {
            ChooserView { id in
                state.customId = id
                state.save()
                WidgetCenter.shared.reloadAllTimelines()
            }
        } else {
            switch state.phase(at: now) {
            case .idle: HomeView(customId: state.customId) { run(TimerControl.start) }
            case .running: RunningView(state: state, now: now) { run(TimerControl.cancel) }
            case .released: ReleasedView(customId: state.customId) { run(TimerControl.cancel) }
            }
        }
    }

    private func run(_ action: @escaping () async -> Void) {
        Task { @MainActor in
            await action()
            state = TimerState.load()
        }
    }
}

/// Drives the wave: a 0...1 value that loops.
private struct Flowing: View {
    let fraction: Double

    var body: some View {
        TimelineView(.animation) { timeline in
            let seconds = theme.wave.seconds
            let shift = timeline.date.timeIntervalSinceReferenceDate.truncatingRemainder(dividingBy: seconds) / seconds
            Liquid(fraction: fraction, shift: shift)
        }
    }
}

private struct Mascot: View {
    let customId: String?
    let size: Double
    @State private var up = false

    var body: some View {
        Text(theme.mascot(customId))
            .font(.system(size: size))
            .offset(y: up ? -10 : 0)
            .scaleEffect(up ? 1.06 : 1)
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

private struct ChooserView: View {
    let onPick: (String) -> Void

    var body: some View {
        VStack(spacing: 24) {
            Text(content.text("who")).font(theme.face(30))
            ForEach(Array(content.customs.enumerated()), id: \.element.id) { index, custom in
                Button { onPick(custom.id) } label: {
                    HStack {
                        Mascot(customId: custom.id, size: 56)
                        Spacer()
                        VStack {
                            Text(custom.name).font(theme.face(32))
                            Text(content.durationLabel(TimerState.minutes(custom)))
                                .font(theme.face(16)).foregroundStyle(theme.inkSoft)
                        }
                        Spacer()
                    }
                    .padding(20)
                    .background([theme.meat, theme.dairy, theme.surface][index % 3],
                                in: RoundedRectangle(cornerRadius: theme.corner))
                    .overlay(RoundedRectangle(cornerRadius: theme.corner).stroke(theme.ink, lineWidth: 3))
                }
                .buttonStyle(Squishy())
            }
        }
        .padding(24)
        .frame(maxHeight: .infinity)
    }
}

private struct HomeView: View {
    let customId: String?
    let onStart: () -> Void
    @State private var breathe = false

    var body: some View {
        ZStack {
            Liquid(fraction: 0).ignoresSafeArea()
            VStack {
                Spacer()
                Text(content.text("appName")).font(theme.face(34))
                Spacer()
                Mascot(customId: customId, size: 90)
                Spacer()
                Button(action: onStart) {
                    Text(content.text("start"))
                        .font(theme.face(34))
                        .foregroundStyle(theme.onAccent)
                        .frame(width: 240, height: 240)
                        .background(theme.accent, in: Circle())
                        .overlay(Circle().stroke(theme.ink, lineWidth: 8))
                        .shadow(color: theme.background, radius: 0, y: 10)
                }
                .buttonStyle(Squishy())
                .scaleEffect(breathe ? 1.03 : 1)
                Spacer()
            }
        }
        .onAppear {
            withAnimation(.easeInOut(duration: 1.2).repeatForever(autoreverses: true)) { breathe = true }
        }
    }
}

private struct RunningView: View {
    let state: TimerState
    let now: Date
    let onCancel: () -> Void
    @State private var said: String?
    @State private var halfway = ""
    @State private var confirm = false

    var body: some View {
        let left = max(Int(state.end.timeIntervalSince(now)), 0)
        let line = said ?? (state.fraction(at: now) < 0.5 ? state.startLine : halfway)
        VStack(spacing: 18) {
            Text(content.text("running")).font(theme.face(30))
            ZStack {
                Flowing(fraction: max(state.fraction(at: now), 0.06))
                VStack {
                    Text(String(format: "%d:%02d:%02d", left / 3600, left / 60 % 60, left % 60))
                        .font(theme.face(54)).monospacedDigit()
                        .environment(\.layoutDirection, .leftToRight)
                    Text(content.text("until") + " " + state.end.clock).font(theme.face(18))
                }
                .shadow(color: theme.background, radius: 4, y: 2)
            }
            .aspectRatio(1, contentMode: .fit)
            .clipShape(Circle())
            .overlay(Circle().stroke(theme.ink, lineWidth: 8))
            HStack(spacing: 12) {
                Mascot(customId: state.customId, size: 50)
                Text(line)
                    .font(theme.face(18))
                    .multilineTextAlignment(.center)
                    .padding(14)
                    .background(theme.surface, in: RoundedRectangle(cornerRadius: 22))
                    .id(line)
                    .transition(.scale.combined(with: .opacity))
            }
            .animation(.spring(duration: 0.4, bounce: 0.5), value: line)
            Button { said = content.line("ask", state.customId, previous: said) } label: {
                PillLabel(text: content.text("ask"), size: 24)
            }
            .buttonStyle(Squishy())
            Button { if confirm { onCancel() } else { confirm = true } } label: {
                Text(content.text(confirm ? "cancelConfirm" : "cancel"))
                    .font(theme.face(15)).foregroundStyle(theme.inkSoft)
            }
        }
        .padding(24)
        .frame(maxHeight: .infinity)
        .onAppear { halfway = content.line("midway", state.customId) }
    }
}

private struct ReleasedView: View {
    let customId: String?
    let onAgain: () -> Void
    @State private var line = ""

    var body: some View {
        ZStack {
            Liquid(fraction: 1).ignoresSafeArea()
            Confetti().ignoresSafeArea()
            VStack(spacing: 24) {
                Text(content.text("releasedTitle")).font(theme.face(80))
                Mascot(customId: customId, size: 110)
                Text(line).font(theme.face(24)).multilineTextAlignment(.center)
                Text(content.text("releasedSub")).font(theme.face(18))
                Button(action: onAgain) { PillLabel(text: content.text("again")) }.buttonStyle(Squishy())
            }
            .padding(24)
        }
        .onAppear { line = content.line("released", customId) }
    }
}

private struct Confetti: View {
    var body: some View {
        TimelineView(.animation) { timeline in
            Canvas { context, size in
                let t = timeline.date.timeIntervalSinceReferenceDate / 3.5
                let colors = [theme.accent, theme.ink, theme.meat, theme.inkSoft]
                for i in 0..<70 {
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
    let onFontChange: () -> Void
    @Environment(\.dismiss) private var dismiss
    @State private var picking = false
    @State private var note = ""
    @State private var version = 0

    var body: some View {
        VStack(spacing: 16) {
            Text(content.text("settings")).font(theme.face(26))
            Text(content.text("custom")).font(theme.face(16)).foregroundStyle(theme.inkSoft)
            choices(content.customs.map { $0.name }, content.customs.firstIndex { $0.id == state.customId }) { i in
                state.customId = content.customs[i].id
                state.save()
                WidgetCenter.shared.reloadAllTimelines()
            }
            if let custom = content.custom(state.customId) {
                Text(content.text("wait")).font(theme.face(16)).foregroundStyle(theme.inkSoft)
                choices(content.durations.map { content.durationLabel($0) },
                        content.durations.firstIndex(of: TimerState.minutes(custom))) { i in
                    let minutes = content.durations[i]
                    if minutes == 360 && TimerState.minutes(custom) != 360 {
                        note = content.line("switchedToSix", custom.id)
                    }
                    TimerState.setMinutes(minutes, custom)
                    version += 1
                }
            }
            Button { picking = true } label: { PillLabel(text: content.text("font"), size: 17) }
                .buttonStyle(Squishy())
            Button(content.text("fontReset")) {
                try? FileManager.default.removeItem(at: Theme.userFontURL)
                fontChanged()
            }
            .font(theme.face(15)).foregroundStyle(theme.inkSoft)
            if !note.isEmpty { Text(note).font(theme.face(17)).foregroundStyle(theme.accent) }
            Button(content.text("close")) { dismiss() }.font(theme.face(17))
        }
        .id(version)
        .padding(24)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(theme.surface)
        .foregroundStyle(theme.ink)
        .fileImporter(isPresented: $picking, allowedContentTypes: [.font]) { result in
            guard case .success(let url) = result else { return }
            note = importFont(url) ? "" : content.text("fontError")
            fontChanged()
        }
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
