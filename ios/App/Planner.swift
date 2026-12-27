import Foundation

/// Apple does not let apps read the names of installed apps (privacy), so on iOS the assistant
/// recommends a duration plus which Screen Time CATEGORIES to pick. The user approves by choosing them
/// in the system picker and pressing START LOCK.
/// Plain constants usable from any isolation context.
enum Limits { static let minMinutes = 15 }

struct Plan {
    var minutes: Int
    var categories: [String]
    var reason: String
    var source: String
    var note: String? = nil
}

let pickerCategories = ["Social", "Games", "Entertainment", "Information & Reading", "Productivity & Finance",
                        "Education", "Creativity", "Health & Fitness", "Utilities", "Shopping & Food", "Travel", "Other"]

enum Planner {
    static func recommend(_ text: String, apiKey: String) async -> Plan {
        if !apiKey.trimmingCharacters(in: .whitespaces).isEmpty {
            do { return try await ClaudePlanner.plan(text, apiKey: apiKey) }
            catch {
                var p = LocalPlanner.plan(text)
                p.note = "Claude couldn't be reached, so this plan was made on your device."
                return p
            }
        }
        return LocalPlanner.plan(text)
    }
}

enum LocalPlanner {
    private enum Goal { case sleep, study, work, social, games, video, news, general }

    private static func match(_ pattern: String, in s: String) -> [String]? {
        guard let re = try? NSRegularExpression(pattern: pattern) else { return nil }
        let ns = s as NSString
        guard let m = re.firstMatch(in: s, range: NSRange(location: 0, length: ns.length)) else { return nil }
        return (0..<m.numberOfRanges).map { i in
            let r = m.range(at: i)
            return r.location == NSNotFound ? "" : ns.substring(with: r)
        }
    }

    private static func normalize(_ text: String) -> String {
        var t = text.lowercased()
        func rep(_ p: String, _ w: String) { t = t.replacingOccurrences(of: p, with: w, options: .regularExpression) }
        rep(#"forty[\s-]?five"#, "45")
        rep(#"(an?\s+)?hour\s+and\s+a\s+half"#, "90 minutes")
        rep(#"half\s+(an?\s+)?hour"#, "30 minutes")
        rep(#"\ban?\s+hour\b"#, "1 hour")
        rep(#"\bnoon\b"#, "12 pm"); rep(#"\bmidnight\b"#, "12 am")
        let words = ["one": "1", "two": "2", "three": "3", "four": "4", "five": "5", "six": "6", "seven": "7", "eight": "8",
                     "nine": "9", "ten": "10", "twelve": "12", "fifteen": "15", "twenty": "20", "thirty": "30", "sixty": "60", "ninety": "90"]
        for (w, d) in words { rep("\\b\(w)\\b", d) }
        return t
    }

    private static func goal(_ t: String) -> Goal {
        func has(_ p: String) -> Bool { t.range(of: p, options: .regularExpression) != nil }
        if has(#"\b(sleep|nap|bed|bedtime|rest|wind down)\b"#) { return .sleep }
        if has(#"\b(study|studying|exam|homework|revise|revision|learn|class|school|read|reading)\b"#) { return .study }
        if has(#"\b(work|working|write|writing|code|coding|project|meeting|focus)\b"#) { return .work }
        if has(#"\b(social media|social|instagram|tiktok|facebook|snapchat|twitter)\b"#) { return .social }
        if has(#"\b(game|games|gaming)\b"#) { return .games }
        if has(#"\b(video|videos|youtube|netflix|binge|streaming)\b"#) { return .video }
        if has(#"\b(news|doomscroll|doomscrolling)\b"#) { return .news }
        return .general
    }

    private static func minutesUntil(hour: Int, minute: Int, from now: Date) -> Int? {
        let c = DateComponents(hour: hour, minute: minute, second: 0)
        guard let d = Calendar.current.nextDate(after: now, matching: c, matchingPolicy: .nextTime) else { return nil }
        return Int((d.timeIntervalSince(now) / 60).rounded(.up))
    }

    static func parseMinutes(_ t: String, now: Date = Date()) -> Int? {
        if let m = match(#"\b(?:until|till|til|by|before)\s+(\d{1,2})(?::(\d{2}))?\s*(a\.?m\.?|p\.?m\.?)?"#, in: t),
           let h = Int(m[1]), h <= 23 {
            let mm = Int(m[2]) ?? 0
            let ap = m[3].replacingOccurrences(of: ".", with: "")
            let candidates: [Int] = ap == "am" ? [h % 12] : ap == "pm" ? [h % 12 + 12] : (1...12).contains(h) ? [h % 12, h % 12 + 12] : [h]
            let options = candidates.compactMap { minutesUntil(hour: $0, minute: mm, from: now) }
            if let best = options.min() { return min(max(best, 1), 1440) }
        }
        if let m = match(#"(\d+(?:\.\d+)?)\s*(?:h|hr|hrs|hours?)\b(?:\s*(?:and\s*)?(\d+)\s*(?:m|mins?|minutes?)\b)?"#, in: t),
           let h = Double(m[1]) {
            return min(max(Int((h * 60).rounded()) + (Int(m[2]) ?? 0), 1), 1440)
        }
        if let m = match(#"(\d+)\s*(?:m|mins?|minutes?)\b"#, in: t), let v = Int(m[1]) { return min(max(v, 1), 1440) }
        return nil
    }

    static func plan(_ text: String, now: Date = Date()) -> Plan {
        let t = normalize(text)
        let g = goal(t)
        let cats: [String]
        let why: String
        let defMin: Int
        switch g {
        case .sleep:   cats = ["Social", "Games", "Entertainment", "Information & Reading"]; why = "so you can wind down and sleep"; defMin = 480
        case .study:   cats = ["Social", "Games", "Entertainment", "Information & Reading"]; why = "so you can study without distractions"; defMin = 60
        case .work:    cats = ["Social", "Games", "Entertainment", "Information & Reading"]; why = "so you can do deep work"; defMin = 90
        case .social:  cats = ["Social"]; why = "to keep social media out of your way"; defMin = 60
        case .games:   cats = ["Games"]; why = "to keep games out of your way"; defMin = 60
        case .video:   cats = ["Entertainment"]; why = "to keep video apps out of your way"; defMin = 60
        case .news:    cats = ["Information & Reading"]; why = "to stop news scrolling"; defMin = 60
        case .general: cats = ["Social", "Games", "Entertainment"]; why = "to help you focus"; defMin = 30
        }
        var minutes = parseMinutes(t, now: now) ?? defMin
        var note: String? = nil
        if minutes < Limits.minMinutes {
            minutes = Limits.minMinutes
            note = "iOS can only schedule locks of 15 minutes or longer, so I raised this to 15."
        }
        let reason = "Lock \(cats.joined(separator: ", ")) for \(minutes) min \(why). Everything else stays usable."
        return Plan(minutes: minutes, categories: cats, reason: reason, source: "On-device", note: note)
    }
}

enum ClaudePlanner {
    private static let model = "claude-haiku-5-5"

    static func plan(_ text: String, apiKey: String) async throws -> Plan {
        let f = DateFormatter(); f.dateFormat = "HH:mm"
        let system = "You are the planning engine of AppLock, an app that temporarily locks distracting apps on iPhone. " +
            "You cannot see the user's apps, only Screen Time categories. Reply with ONLY a JSON object: " +
            "{\"minutes\": <integer 15-1440>, \"categories\": [<names copied EXACTLY from the allowed list>], \"reason\": \"<one friendly sentence>\"}. " +
            "Allowed categories: \(pickerCategories.joined(separator: ", ")). Choose only categories that distract from the goal. " +
            "If the user gives an end time, convert it to minutes from the current local time. Never go below 15 minutes."
        let body: [String: Any] = [
            "model": model, "max_tokens": 600, "system": system,
            "messages": [["role": "user", "content": "Current local time: \(f.string(from: Date()))\nUser request: \(text)"]],
        ]
        var req = URLRequest(url: URL(string: "https://api.anthropic.com/v1/messages")!)
        req.httpMethod = "POST"
        req.timeoutInterval = 30
        req.setValue("application/json", forHTTPHeaderField: "content-type")
        req.setValue(apiKey, forHTTPHeaderField: "x-api-key")
        req.setValue("2023-06-01", forHTTPHeaderField: "anthropic-version")
        req.httpBody = try JSONSerialization.data(withJSONObject: body)
        let (data, resp) = try await URLSession.shared.data(for: req)
        guard (resp as? HTTPURLResponse)?.statusCode == 200,
              let root = try JSONSerialization.jsonObject(with: data) as? [String: Any],
              let content = (root["content"] as? [[String: Any]])?.first,
              let out = content["text"] as? String,
              let a = out.firstIndex(of: "{"), let b = out.lastIndex(of: "}"),
              let j = try JSONSerialization.jsonObject(with: Data(out[a...b].utf8)) as? [String: Any],
              let minutes = j["minutes"] as? Int
        else { throw URLError(.badServerResponse) }
        let cats = ((j["categories"] as? [String]) ?? []).filter { pickerCategories.contains($0) }
        return Plan(minutes: max(Limits.minMinutes, min(minutes, 1440)), categories: cats,
                    reason: (j["reason"] as? String) ?? "Here's a plan for your goal.", source: "Claude")
    }
}
