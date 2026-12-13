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

struct PartyFace: View {
    let image: UIImage
    let chosen: Bool
    let index: Int
    let hit: Date
    @Environment(\.accessibilityReduceMotion) private var reduced
    var body: some View {
        TimelineView(.animation(minimumInterval:1.0/60,paused:reduced)) { stamp in
            let t = stamp.date.timeIntervalSinceReferenceDate*1.75 + Double(index)
            let u = min(1.0,max(0.0,stamp.date.timeIntervalSince(hit)/0.62))
            let lift = abs(sin(u*Double.pi*2))*(1-u)
            let angle = sin(t)*5 + sin(u*Double.pi*5)*(1-u)*29
            ZStack {
                Image(uiImage:image).resizable().scaledToFit()
                    .scaleEffect((chosen ? 1.13 : 0.94)*(1+lift*0.18))
                    .rotationEffect(.degrees(angle)).offset(y:sin(t)*3-lift*11)
                if u < 1 {
                    Canvas { ctx,size in
                        for i in 0..<9 {
                            let a = Double(i)*2*Double.pi/9+u*0.6
                            let r = size.width*(0.28+0.43*sqrt(u))
                            let x = size.width/2+r*cos(a)
                            let y = size.height/2+r*sin(a)
                            let color = i%2 == 0 ? Theme.shared.accent : Theme.shared.ink
                            let star = Path(ellipseIn:CGRect(x:x-3,y:y-3,width:6,height:6))
                            ctx.fill(star,with:.color(color.opacity(1-u)))
                        }
                    }
                }
            }.frame(width:72,height:72)
        }
    }
}

struct Fly: ViewModifier {
    let entered: Bool
    let order: Int
    @Environment(\.accessibilityReduceMotion) private var reduced
    func body(content: SwiftUI._ViewModifier_Content<Fly>) -> some View {
        content.offset(x:entered || reduced ? 0 : (order%2==0 ? 640 : -640))
            .opacity(entered ? 1 : 0)
            .animation(entered ? Animation.spring(duration:0.48,bounce:0.25).delay(Double(order)*0.055)
                           : .easeIn(duration:0.21).delay(Double(8-order)*0.018),value:entered)
    }
}
