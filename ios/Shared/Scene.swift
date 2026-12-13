import SwiftUI
import UIKit

struct FoodArt: View {
    let milk: Bool
    private static let pictures = ["schnitzel", "milk"].map { name in
        UIImage(contentsOfFile: Bundle.main.bundleURL.appendingPathComponent("themes/tablecloth/" + name + ".png").path) ?? UIImage()
    }
    var body: some View {
        Image(uiImage: Self.pictures[milk ? 1 : 0]).resizable().scaledToFit()
    }
}

struct Impact {
    var x: Double = 0.5
    var date: Date = .distantPast
}


/// The tablecloth-and-liquid drawing, shared by the app and the widget.
struct Cloth: View {
    let base: Color
    private let theme = Theme.shared

    var body: some View {
        Canvas { context, size in
            context.fill(Path(CGRect(origin: .zero, size: size)), with: .color(base))
            context.translateBy(x: size.width/2, y: size.height/2)
            context.rotate(by: .degrees(11))
            context.translateBy(x: -size.width/2, y: -size.height/2)
            let cell = theme.checker.size
            let stripe = GraphicsContext.Shading.color(theme.ink.opacity(theme.checker.stripeAlpha))
            for x in stride(from: -8*cell, to: size.width+8*cell, by: cell * 2) {
                context.fill(Path(CGRect(x: x, y: -size.height, width: cell, height: 3*size.height)), with: stripe)
            }
            for y in stride(from: -8*cell, to: size.height+8*cell, by: cell * 2) {
                context.fill(Path(CGRect(x: -size.width, y: y, width: 3*size.width, height: cell)), with: stripe)
            }
        }
    }
}

struct Wave: Shape {
    let fraction: Double
    let shift: Double
    let closed: Bool
    var impact = Impact()
    var age: Double = 10
    private let theme = Theme.shared

    func path(in rect: CGRect) -> Path {
        let amplitude = min(theme.wave.amplitude, rect.height*fraction*0.53, rect.height*(1-fraction)*0.53)
        let level = fraction >= 1 ? 0 : rect.height * (1 - fraction)
        var path = Path()
        func y(_ x: Double) -> Double {
            let a = (x / theme.wave.length + shift) * 2 * Double.pi
            var height = level + amplitude * (sin(a) + 0.22 * sin(2*a - 6*Double.pi*shift))
            guard fraction < 1 else { return height }
            func pulse(_ center: Double, _ elapsed: Double, _ strength: Double) -> Double {
                if elapsed > 2 || elapsed < 0 { return 0 }
                let d = abs(center - x) - elapsed * 155
                return strength * exp(-elapsed*2 - d*d/2100) * cos(d/13)
            }
            height += pulse(impact.x * rect.width, age, 34)
            for i in 0..<7 {
                let phase = (shift + Double(i)/7 + 0.2).truncatingRemainder(dividingBy: 1)
                height += pulse((Double(i)+0.5)*rect.width/7, phase*theme.wave.seconds, 9)
            }
            return height
        }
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
    var impact = Impact()
    var age: Double = 10
    private let theme = Theme.shared

    var body: some View {
        ZStack {
            Cloth(base: theme.meat)
            if fraction > 0 {
                Wave(fraction: fraction, shift: 1-shift, closed: true)
                    .fill(theme.foam.opacity(0.38))
                Cloth(base: theme.dairy)
                    .overlay(LinearGradient(colors:[theme.foam.opacity(0.54),theme.dairy.opacity(0.37)],
                                            startPoint:UnitPoint(x:0.5,y:1-fraction), endPoint:.bottom))
                    .clipShape(Wave(fraction: fraction, shift: shift, closed: true, impact: impact, age: age))
                if fraction < 1 {
                    Canvas { ctx, size in
                        for i in 0..<7 {
                            let rise = (shift + Double(i)*0.143).truncatingRemainder(dividingBy: 1)
                            let bx = size.width * (0.09+Double(i)*0.135+0.02*sin(rise*6.28))
                            let by = size.height * (1-rise*fraction)
                            let radius = Double(3+i%3*2)
                            if by < size.height-1 && by > size.height*(1-fraction)+17 {
                                let bubble = CGRect(x:bx-radius,y:by-radius,width:2*radius,height:2*radius)
                                ctx.stroke(Path(ellipseIn:bubble),with:.color(theme.ink.opacity(0.6)))
                                ctx.fill(Path(ellipseIn:CGRect(x:bx-radius*0.55,y:by-radius*0.55,width:radius*0.4,height:radius*0.4)),with:.color(theme.ink))
                            }
                            let p = (shift + Double(i)/7).truncatingRemainder(dividingBy: 1)
                            let x = (Double(i)+0.5)*size.width/7
                            let a = (x / theme.wave.length + shift)*2*Double.pi
                            let height = min(theme.wave.amplitude, size.height*fraction*0.53, size.height*(1-fraction)*0.53)
                            let level = size.height*(1-fraction) + height*(sin(a)+0.22*sin(2*a-6*Double.pi*shift))
                            if p < 0.8 {
                                let y = level*p*p/0.64
                                ctx.fill(Path(ellipseIn: CGRect(x: x-3,y: y-6,width: 6,height: 12)),with: .color(theme.ink.opacity(0.68)))
                            } else {
                                let r = (p-0.8)*130
                                ctx.stroke(Path(ellipseIn: CGRect(x: x-r,y: level-r/4,width: 2*r,height: r/2)),with: .color(theme.ink.opacity((1-p)*4)))
                            }
                        }
                    }
                }
            }
        }
    }
}

extension Date {
    var clock: String { formatted(.dateTime.hour(.twoDigits(amPM: .omitted)).minute(.twoDigits)) }
}

struct RivalPair: View {
    let row: Int
    let meat: Bool
    var beat: Double = 0
    private static let rows: [[UIImage]] = (0..<4).map { n in
        let url = Bundle.main.bundleURL.appendingPathComponent("themes/tablecloth/pair"+String(n)+".png")
        let source = UIImage(contentsOfFile:url.path)?.cgImage
        return (0..<4).map { i in
            let slice = CGRect(x:i*256,y:0,width:256,height:256)
            guard let part = source?.cropping(to:slice) else { return UIImage() }
            return UIImage(cgImage:part)
        }
    }
    var body: some View {
        GeometryReader { geo in
            let w = geo.size.width
            let h = geo.size.height
            ZStack {
                Image(uiImage:Self.rows[row][meat ? 3 : 1]).resizable().scaledToFit()
                    .frame(width:w*0.40).rotationEffect(.degrees(-6+3*sin(beat)))
                    .position(x:w*0.78,y:h*0.62)
                Image(uiImage:Self.rows[row][meat ? 0 : 2]).resizable().scaledToFit()
                    .frame(width:w*0.57).rotationEffect(.degrees(8*sin(beat*2)))
                    .position(x:w*0.34,y:h*(0.5-0.08*abs(sin(beat*2))))
            }
        }
    }
}
