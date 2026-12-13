import AVFoundation
import SwiftUI

enum Arcade {
    static var enabled: Bool {
        get { UserDefaults.standard.object(forKey:"gameSounds") as? Bool ?? true }
        set { UserDefaults.standard.set(newValue,forKey:"gameSounds") }
    }
    private static var sounds: [String:AVAudioPlayer] = [:]
    static func play(_ name:String, pitch:Float = 1) {
        guard enabled else { return }
        if sounds.isEmpty {
            try? AVAudioSession.sharedInstance().setCategory(.ambient)
        }
        if sounds[name] == nil {
            let url = Bundle.main.bundleURL.appendingPathComponent("themes/tablecloth/"+name+".wav")
            sounds[name] = try? AVAudioPlayer(contentsOf:url)
            sounds[name]?.enableRate = true
        }
        guard let clip = sounds[name] else { return }
        clip.volume = 0.55
        clip.rate = pitch
        clip.currentTime = 0
        clip.play()
    }
}
