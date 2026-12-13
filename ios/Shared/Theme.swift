import CoreText
import SwiftUI

/// Everything visual comes from themes/<id>/theme.json. Code holds no colors of its own.
struct Theme: Decodable {
    struct Checker: Decodable { let size: Double; let stripeAlpha: Double }
    struct Wave: Decodable { let amplitude: Double; let length: Double; let seconds: Double }
    struct Mascot: Decodable { let emoji: String }

    private let colors: [String: String]
    let checker: Checker
    let wave: Wave
    let corner: Double
    let font: String
    private let mascots: [String: Mascot]
    let floaters: [String: [String]]

    static let shared: Theme = Bundle.main.json("themes/tablecloth/theme")

    var foam: Color { color("foam") }
    var meat: Color { color("meat") }
    var dairy: Color { color("dairy") }
    var background: Color { color("background") }
    var surface: Color { color("surface") }
    var ink: Color { color("ink") }
    var inkSoft: Color { color("inkSoft") }
    var accent: Color { color("accent") }
    var onAccent: Color { color("onAccent") }

    func mascot(_ customId: String?) -> String { mascots[customId ?? ""]?.emoji ?? "🥛" }

    private func color(_ name: String) -> Color {
        let value = UInt32((colors[name] ?? "").dropFirst(), radix: 16) ?? 0
        return Color(.sRGB, red: Double(value >> 16 & 255) / 255, green: Double(value >> 8 & 255) / 255,
                     blue: Double(value & 255) / 255, opacity: 1)
    }

    // MARK: Fonts

    static var userFontURL: URL { Shared.folder.appendingPathComponent("user-font") }

    /// The user's own font file if one was picked, otherwise the theme font.
    func face(_ size: Double) -> Font {
        let themeFont = Bundle.main.bundleURL.appendingPathComponent("themes/tablecloth/\(font)")
        let name = Theme.register(themeFont)
        guard let name else { return .system(size: size, weight: .heavy, design: .rounded) }
        return .custom(name, fixedSize: size).weight(.heavy)
    }

    private static var registered: [String: String] = [:]
    private static let lock = NSLock()

    static func register(_ url: URL) -> String? {
        guard FileManager.default.fileExists(atPath: url.path) else { return nil }
        lock.lock()
        defer { lock.unlock() }
        let stamp = (try? url.resourceValues(forKeys: [.contentModificationDateKey]))?.contentModificationDate
        let key = url.path + String(stamp?.timeIntervalSince1970 ?? 0)
        if let name = registered[key] { return name }
        CTFontManagerRegisterFontsForURL(url as CFURL, .process, nil)
        guard let name = postScriptName(url) else { return nil }
        registered[key] = name
        return name
    }

    static func postScriptName(_ url: URL) -> String? {
        guard let list = CTFontManagerCreateFontDescriptorsFromURL(url as CFURL) as? [CTFontDescriptor],
              let first = list.first else { return nil }
        return CTFontDescriptorCopyAttribute(first, kCTFontNameAttribute) as? String
    }
}
