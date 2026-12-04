import Foundation

enum APIEnvironment: String, CaseIterable, Codable, Identifiable {
    case development
    case production
    case custom

    var id: String { rawValue }

    var label: String {
        switch self {
        case .development: return "Development (Emergent)"
        case .production: return "Production (Bluehost)"
        case .custom: return "Custom Server URL"
        }
    }

    var defaultBaseURLString: String {
        switch self {
        case .development:
            return "https://aaharnest-selfhost--7hgtph46.preview.emergentagent.com"
        case .production:
            return "https://api.aaharnest.com"
        case .custom:
            return "https://aaharnest-selfhost--7hgtph46.preview.emergentagent.com"
        }
    }
}

enum AppConfig {
    static let bundleIdentifier = "com.aaharnest.ios"
    static let developmentBaseURL = "https://aaharnest-selfhost--7hgtph46.preview.emergentagent.com"
    static let futureProductionBaseURL = "https://api.aaharnest.com"
    static let freeShippingThreshold = 499
    static let standardShippingFee = 49

    static var isUITesting: Bool {
        ProcessInfo.processInfo.arguments.contains("-UITesting")
    }

    static func normalizedBaseURL(from raw: String) -> URL? {
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return nil }
        let clean = trimmed.hasSuffix("/") ? String(trimmed.dropLast()) : trimmed
        guard let url = URL(string: clean),
              let scheme = url.scheme?.lowercased(),
              scheme == "https" || scheme == "http",
              url.host != nil else {
            return nil
        }
        return url
    }
}
