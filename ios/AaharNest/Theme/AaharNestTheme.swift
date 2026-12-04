import SwiftUI

enum AaharNestColors {
    static let deepForest = Color(hex: 0x073B29)
    static let midnightForest = Color(hex: 0x052B1E)
    static let primaryGreen = Color(hex: 0x174B36)
    static let emeraldAccent = Color(hex: 0x236B4E)

    static let charcoalText = Color(hex: 0x1A1A1A)
    static let mutedSageText = Color(hex: 0x5C6660)

    static let harvestGold = Color(hex: 0xE8B547)
    static let softGold = Color(hex: 0xF6DF9E)
    static let deepAmber = Color(hex: 0x9C6D14)

    static let warmCream = Color(hex: 0xF8F4EA)
    static let softCream = Color(hex: 0xFBF8F2)
    static let pureWhite = Color(hex: 0xFFFFFF)

    static let sageSurface = Color(hex: 0xEDF3E8)
    static let softSage = Color(hex: 0xDDE8D5)
    static let warmBorder = Color(hex: 0xE7E2D6)

    static let dangerRed = Color(hex: 0xC62828)
    static let dangerSurface = Color(hex: 0xFFEBEE)
}

enum AaharNestTypography {
    static func editorialHeadline(_ size: CGFloat, weight: Font.Weight = .bold) -> Font {
        .system(size: size, weight: weight, design: .serif)
    }

    static func body(_ size: CGFloat = 14, weight: Font.Weight = .regular) -> Font {
        .system(size: size, weight: weight, design: .default)
    }
}

extension Color {
    init(hex: UInt32, opacity: Double = 1.0) {
        let r = Double((hex >> 16) & 0xFF) / 255.0
        let g = Double((hex >> 8) & 0xFF) / 255.0
        let b = Double(hex & 0xFF) / 255.0
        self.init(.sRGB, red: r, green: g, blue: b, opacity: opacity)
    }
}

func formatINR(_ amount: Int) -> String {
    let formatter = NumberFormatter()
    formatter.numberStyle = .decimal
    formatter.locale = Locale(identifier: "en_IN")
    let formatted = formatter.string(from: NSNumber(value: amount)) ?? "\(amount)"
    return "₹\(formatted)"
}
