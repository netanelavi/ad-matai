import SwiftUI

/// The tablecloth-and-liquid drawing, shared by the app and the widget.
struct Cloth: View {
    let base: Color
    private let theme = Theme.shared

    var body: some View {
        Canvas { context, size in
            context.fill(Path(CGRect(origin: .zero, size: size)), with: .color(base))
            let cell = theme.checker.size
            let stripe = GraphicsContext.Shading.color(theme.ink.opacity(theme.checker.stripeAlpha))
            for x in stride(from: 0, to: size.width, by: cell * 2) {
                context.fill(Path(CGRect(x: x, y: 0, width: cell, height: size.height)), with: stripe)
            }
            for y in stride(from: 0, to: size.height, by: cell * 2) {
                context.fill(Path(CGRect(x: 0, y: y, width: size.width, height: cell)), with: stripe)
            }
        }
    }
}

struct Wave: Shape {
    let fraction: Double
    let shift: Double
    let closed: Bool
    private let theme = Theme.shared

    func path(in rect: CGRect) -> Path {
        let amplitude = fraction >= 1 ? 0 : theme.wave.amplitude
        let level = fraction >= 1 ? 0 : rect.height * (1 - fraction)
        var path = Path()
        func y(_ x: Double) -> Double { level + amplitude * sin((x / theme.wave.length + shift) * 2 * .pi) }
        path.move(to: CGPoint(x: 0, y: y(0)))
        for x in stride(from: 6.0, through: rect.width + 6, by: 6) {
            path.addLine(to: CGPoint(x: x, y: y(x)))
        }
        if closed {
            path.addLine(to: CGPoint(x: rect.width + 6, y: rect.height))
            path.addLine(to: CGPoint(x: 0, y: rect.height))
            path.closeSubpath()
        }
        return path
    }
}

/// Meat on top, dairy rising from the bottom; `shift` in 0...1 moves the wave.
struct Liquid: View {
    let fraction: Double
    var shift: Double = 0
    private let theme = Theme.shared

    var body: some View {
        ZStack {
            Cloth(base: theme.meat)
            if fraction > 0 {
                Cloth(base: theme.dairy).clipShape(Wave(fraction: fraction, shift: shift, closed: true))
                if fraction < 1 {
                    Wave(fraction: fraction, shift: shift, closed: false).stroke(theme.ink, lineWidth: 4)
                }
            }
        }
    }
}

extension Date {
    var clock: String { formatted(.dateTime.hour(.twoDigits(amPM: .omitted)).minute(.twoDigits)) }
}
