import Foundation

struct Custom: Decodable, Identifiable {
    let id: String
    let name: String
    let minutes: Int
}

/// All wording and waiting times, read from the JSON files in content/.
struct Content {
    let customs: [Custom]
    let durations: [Int]
    private let ui: [String: String]
    private let lines: [String: [String: [String]]]

    static let shared = Content()

    private init() {
        struct Customs: Decodable { let durations: [Int]; let customs: [Custom] }
        struct Copy: Decodable { let ui: [String: String]; let lines: [String: [String: [String]]] }
        let list: Customs = Bundle.main.json("content/customs")
        let copy: Copy = Bundle.main.json("content/copy.he")
        customs = list.customs
        durations = list.durations
        ui = copy.ui
        lines = copy.lines
    }

    func text(_ key: String) -> String { ui[key] ?? key }

    func custom(_ id: String?) -> Custom? { customs.first { $0.id == id } }

    func durationLabel(_ minutes: Int) -> String {
        switch minutes {
        case 60: return text("hour")
        case 180: return text("hours3")
        case 360: return text("hours6")
        default: return String(minutes) + " " + text("minutes")
        }
    }

    /// Which list of lines fits this point of the wait.
    func stage(_ fraction: Double) -> String {
        switch fraction {
        case ..<0.35: return "early"
        case ..<0.7: return "midway"
        case ..<0.92: return "near"
        default: return "final"
        }
    }

    /// A line for this moment, never the same one twice in a row.
    func line(_ moment: String, _ customId: String?, previous: String? = nil) -> String {
        let pool = lines[moment] ?? [:]
        let all = (pool["all"] ?? []) + (pool[customId ?? ""] ?? [])
        return all.filter { $0 != previous }.randomElement() ?? previous ?? ""
    }
}

extension Bundle {
    /// Bundled JSON is part of the build, so a broken file is a programmer error.
    func json<T: Decodable>(_ path: String) -> T {
        let url = bundleURL.appendingPathComponent(path + ".json")
        return try! JSONDecoder().decode(T.self, from: Data(contentsOf: url))
    }
}
