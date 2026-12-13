import ActivityKit
import SwiftUI
import WidgetKit

struct TimerLiveActivity: Widget {
    private let theme = Theme.shared

    var body: some WidgetConfiguration {
        ActivityConfiguration(for: TimerAttributes.self) { context in
            VStack(spacing: 6) {
                HStack {
                    Text(context.attributes.mascot).font(.largeTitle)
                    Text(context.state.line).font(theme.face(14)).lineLimit(2)
                    Spacer()
                    countdown(context.attributes).font(theme.face(28)).frame(width: 120)
                }
                progress(context.attributes)
            }
            .padding()
            .foregroundStyle(theme.ink)
            .environment(\.layoutDirection, .rightToLeft)
            .activityBackgroundTint(theme.meat)
        } dynamicIsland: { context in
            DynamicIsland {
                DynamicIslandExpandedRegion(.leading) {
                    Text(context.attributes.mascot).font(.largeTitle)
                }
                DynamicIslandExpandedRegion(.trailing) {
                    countdown(context.attributes).font(theme.face(22)).frame(width: 90)
                }
                DynamicIslandExpandedRegion(.bottom) {
                    VStack {
                        Text(context.state.line).font(theme.face(14))
                        progress(context.attributes)
                    }
                }
            } compactLeading: {
                Text(context.attributes.mascot)
            } compactTrailing: {
                countdown(context.attributes).frame(width: 56)
            } minimal: {
                Text(context.attributes.mascot)
            }
        }
    }

    private func countdown(_ timer: TimerAttributes) -> some View {
        Text(timerInterval: timer.start...timer.end, countsDown: true)
            .monospacedDigit()
            .multilineTextAlignment(.center)
    }

    private func progress(_ timer: TimerAttributes) -> some View {
        ProgressView(timerInterval: timer.start...timer.end, countsDown: false) {
            EmptyView()
        } currentValueLabel: {
            EmptyView()
        }
        .tint(theme.dairy)
    }
}
