import SwiftUI

enum Theme {
    static let blue = Color(red: 0.18, green: 0.42, blue: 1.0)
    static let blueDeep = Color(red: 0.09, green: 0.27, blue: 0.79)
    static let background = Color(UIColor { $0.userInterfaceStyle == .dark
        ? UIColor(red: 0.03, green: 0.045, blue: 0.07, alpha: 1) : UIColor(red: 0.957, green: 0.965, blue: 0.984, alpha: 1) })
    static let card = Color(UIColor { $0.userInterfaceStyle == .dark
        ? UIColor(red: 0.07, green: 0.09, blue: 0.135, alpha: 1) : .white })
    static let heroGradient = LinearGradient(colors: [blue, blueDeep], startPoint: .topLeading, endPoint: .bottomTrailing)
}

extension View {
    func card() -> some View {
        self.padding(16).frame(maxWidth: .infinity, alignment: .leading)
            .background(Theme.card, in: RoundedRectangle(cornerRadius: 24, style: .continuous))
    }
}

struct CountdownRing: View {
    var progress: Double
    var body: some View {
        ZStack {
            Circle().stroke(Color.white.opacity(0.18), lineWidth: 14)
            Circle().trim(from: 0, to: CGFloat(min(max(progress, 0), 1)))
                .stroke(Color.white, style: StrokeStyle(lineWidth: 14, lineCap: .round))
                .rotationEffect(.degrees(-90))
                .animation(.linear(duration: 0.9), value: progress)
        }
    }
}

func formatCountdown(_ s: TimeInterval) -> String {
    let t = Int(max(0, s).rounded(.up))
    let h = t / 3600, m = (t % 3600) / 60, sec = t % 60
    return h > 0 ? String(format: "%d:%02d:%02d", h, m, sec) : String(format: "%02d:%02d", m, sec)
}

func formatDuration(_ s: TimeInterval) -> String {
    let mins = Int(max(0, s)) / 60
    let h = mins / 60, m = mins % 60
    if h > 0 && m > 0 { return "\(h)h \(m)m" }
    if h > 0 { return "\(h)h" }
    return "\(m)m"
}

func formatMinutes(_ m: Int) -> String {
    if m < 60 { return "\(m) min" }
    if m % 60 == 0 { return "\(m / 60) hr" }
    return "\(m / 60)h \(m % 60)m"
}

extension Date {
    var clock: String { formatted(date: .omitted, time: .shortened) }
    var dayLabel: String { formatted(.dateTime.weekday(.abbreviated).month(.abbreviated).day()) }
}
