import SwiftUI
import UIKit

enum BrandAssetLoader {
    static func image(forSubpath subpath: String) -> UIImage? {
        let cleaned = subpath.trimmingCharacters(in: CharacterSet(charactersIn: "/"))
        if let resourceURL = Bundle.main.resourceURL {
            let directURL = resourceURL.appendingPathComponent("BrandAssets").appendingPathComponent(cleaned)
            if let image = UIImage(contentsOfFile: directURL.path) {
                return image
            }
        }
        let nsPath = cleaned as NSString
        let ext = nsPath.pathExtension
        let baseName = (nsPath.lastPathComponent as NSString).deletingPathExtension
        let subdirPart = nsPath.deletingLastPathComponent
        let subdir = subdirPart.isEmpty ? "BrandAssets" : "BrandAssets/\(subdirPart)"
        if let url = Bundle.main.url(forResource: baseName, withExtension: ext, subdirectory: subdir),
           let image = UIImage(contentsOfFile: url.path) {
            return image
        }
        return nil
    }
}

struct BrandAssetImage: View {
    let subpath: String
    var contentMode: ContentMode = .fill

    var body: some View {
        Group {
            if let uiImage = BrandAssetLoader.image(forSubpath: subpath) {
                Image(uiImage: uiImage)
                    .resizable()
                    .aspectRatio(contentMode: contentMode)
            } else {
                ZStack {
                    AaharNestColors.sageSurface
                    Image(systemName: "leaf.fill")
                        .font(.title2)
                        .foregroundColor(AaharNestColors.primaryGreen.opacity(0.45))
                }
            }
        }
    }
}

struct AaharNestLogoMark: View {
    var size: CGFloat = 44

    var body: some View {
        if let uiImage = BrandAssetLoader.image(forSubpath: "aaharnest-mark.png") {
            Image(uiImage: uiImage)
                .resizable()
                .scaledToFit()
                .frame(width: size, height: size)
        } else {
            Image(systemName: "leaf.circle.fill")
                .resizable()
                .scaledToFit()
                .frame(width: size, height: size)
                .foregroundColor(AaharNestColors.deepForest)
        }
    }
}

struct TopAnnouncementMarquee: View {
    private let bannerCopy =
        "Free Shipping over ₹499  •  Support Local Farmers  •  Made in India  •  Today's Deals  •  100% Pure & Genuine   •   "

    @State private var textWidth: CGFloat = 0
    @State private var scrollOffset: CGFloat = 0

    var body: some View {
        GeometryReader { _ in
            HStack(spacing: 0) {
                marqueeText
                    .background(
                        GeometryReader { geo in
                            Color.clear
                                .onAppear {
                                    startScroll(width: geo.size.width)
                                }
                                .onChange(of: geo.size.width) { newWidth in
                                    startScroll(width: newWidth)
                                }
                        }
                    )
                marqueeText
                marqueeText
            }
            .offset(x: scrollOffset)
        }
        .frame(height: 30)
        .background(AaharNestColors.deepForest)
        .clipped()
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(bannerCopy)
        .accessibilityIdentifier("announcement_marquee")
    }

    private var marqueeText: some View {
        Text(bannerCopy)
            .font(AaharNestTypography.body(11.5, weight: .semibold))
            .foregroundColor(AaharNestColors.warmCream)
            .tracking(0.3)
            .fixedSize(horizontal: true, vertical: false)
            .frame(height: 30)
    }

    private func startScroll(width: CGFloat) {
        guard !AppConfig.isUITesting, width > 0, abs(textWidth - width) > 1 else { return }
        textWidth = width
        scrollOffset = 0
        withAnimation(.linear(duration: 18).repeatForever(autoreverses: false)) {
            scrollOffset = -width
        }
    }
}

struct AaharNestHeaderBar: View {
    let wishlistCount: Int
    var onSearchTap: () -> Void
    var onWishlistTap: () -> Void

    var body: some View {
        HStack(spacing: 10) {
            AaharNestLogoMark(size: 40)
                .accessibilityElement(children: .ignore)
                .accessibilityLabel("AaharNest logo")
                .accessibilityIdentifier("header_logo_mark")

            VStack(alignment: .leading, spacing: 1) {
                Text("AaharNest")
                    .font(AaharNestTypography.editorialHeadline(20, weight: .bold))
                    .foregroundColor(AaharNestColors.deepForest)
                Text("Pure. Genuine. Authentic Indian.")
                    .font(AaharNestTypography.body(10.5, weight: .medium))
                    .foregroundColor(AaharNestColors.mutedSageText)
                    .lineLimit(1)
            }

            Spacer(minLength: 4)

            Button(action: onSearchTap) {
                Image(systemName: "magnifyingglass")
                    .font(.system(size: 16, weight: .semibold))
                    .foregroundColor(AaharNestColors.deepForest)
                    .frame(width: 36, height: 36)
                    .background(AaharNestColors.pureWhite)
                    .clipShape(Circle())
                    .overlay(Circle().stroke(AaharNestColors.warmBorder, lineWidth: 1))
            }
            .accessibilityLabel("Search products")

            Button(action: onWishlistTap) {
                ZStack(alignment: .topTrailing) {
                    Image(systemName: wishlistCount > 0 ? "heart.fill" : "heart")
                        .font(.system(size: 16, weight: .semibold))
                        .foregroundColor(wishlistCount > 0 ? AaharNestColors.deepAmber : AaharNestColors.deepForest)
                        .frame(width: 36, height: 36)
                        .background(AaharNestColors.pureWhite)
                        .clipShape(Circle())
                        .overlay(Circle().stroke(AaharNestColors.warmBorder, lineWidth: 1))

                    if wishlistCount > 0 {
                        Text("\(wishlistCount)")
                            .font(.system(size: 9, weight: .bold))
                            .foregroundColor(AaharNestColors.pureWhite)
                            .padding(.horizontal, 4)
                            .padding(.vertical, 1)
                            .background(AaharNestColors.deepForest)
                            .clipShape(Capsule())
                            .offset(x: 4, y: -3)
                    }
                }
            }
            .accessibilityLabel("Wishlist")
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 10)
        .background(AaharNestColors.warmCream)
    }
}

struct SectionHeader: View {
    let title: String
    var subtitle: String? = nil
    var actionTitle: String? = nil
    var onAction: (() -> Void)? = nil

    var body: some View {
        HStack(alignment: .bottom, spacing: 8) {
            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(AaharNestTypography.editorialHeadline(19, weight: .bold))
                    .foregroundColor(AaharNestColors.deepForest)
                if let subtitle, !subtitle.isEmpty {
                    Text(subtitle)
                        .font(AaharNestTypography.body(12.5))
                        .foregroundColor(AaharNestColors.mutedSageText)
                }
            }
            Spacer()
            if let actionTitle, let onAction {
                Button(action: onAction) {
                    HStack(spacing: 4) {
                        Text(actionTitle)
                        Image(systemName: "chevron.right")
                            .font(.system(size: 10, weight: .bold))
                    }
                    .font(AaharNestTypography.body(12.5, weight: .semibold))
                    .foregroundColor(AaharNestColors.primaryGreen)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 5)
                    .background(AaharNestColors.sageSurface)
                    .clipShape(Capsule())
                }
            }
        }
    }
}

struct MetallicAddButton: View {
    let title: String
    let enableShine: Bool
    let isCompact: Bool
    let action: () -> Void

    @State private var shineOffset: CGFloat = -1.2

    var body: some View {
        Button(action: action) {
            ZStack {
                Text(title)
                    .font(AaharNestTypography.body(isCompact ? 12 : 13, weight: .bold))
                    .foregroundColor(AaharNestColors.pureWhite)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, isCompact ? 8 : 10)
                    .background(AaharNestColors.deepForest)

                if enableShine {
                    LinearGradient(
                        gradient: Gradient(colors: [
                            Color.clear,
                            AaharNestColors.harvestGold.opacity(0.32),
                            Color.white.opacity(0.28),
                            Color.clear
                        ]),
                        startPoint: .topLeading,
                        endPoint: .bottomTrailing
                    )
                    .rotationEffect(.degrees(18))
                    .offset(x: shineOffset * 180)
                    .allowsHitTesting(false)
                }
            }
            .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
        }
        .buttonStyle(.plain)
        .onAppear {
            guard enableShine, !AppConfig.isUITesting else { return }
            withAnimation(.easeInOut(duration: 2.2).repeatForever(autoreverses: false).delay(0.4)) {
                shineOffset = 1.4
            }
        }
    }
}

struct ProductCardView: View {
    let product: Product
    let isWishlisted: Bool
    let cartQuantity: Int
    var enableMetallicButtonShine: Bool = false
    var onSelect: () -> Void
    var onToggleWishlist: () -> Void
    var onAddToCart: () -> Void
    var onDecrementCart: (() -> Void)? = nil

    @State private var dealPulse = false

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            ZStack(alignment: .topLeading) {
                Button(action: onSelect) {
                    BrandAssetImage(subpath: product.imageSubpath, contentMode: .fill)
                        .frame(height: 132)
                        .frame(maxWidth: .infinity)
                        .background(AaharNestColors.softCream)
                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                }
                .buttonStyle(.plain)
                .accessibilityIdentifier("product_card_\(product.slug)")

                HStack(alignment: .top) {
                    badgeView
                    Spacer()
                    Button(action: onToggleWishlist) {
                        Image(systemName: isWishlisted ? "heart.fill" : "heart")
                            .font(.system(size: 13, weight: .bold))
                            .foregroundColor(isWishlisted ? AaharNestColors.deepAmber : AaharNestColors.deepForest)
                            .frame(width: 28, height: 28)
                            .background(AaharNestColors.pureWhite.opacity(0.92))
                            .clipShape(Circle())
                    }
                }
                .padding(7)
            }

            Button(action: onSelect) {
                VStack(alignment: .leading, spacing: 3) {
                    Text(product.name)
                        .font(AaharNestTypography.body(13.5, weight: .semibold))
                        .foregroundColor(AaharNestColors.charcoalText)
                        .lineLimit(2)
                        .multilineTextAlignment(.leading)
                        .frame(height: 36, alignment: .topLeading)

                    HStack(spacing: 4) {
                        if !product.odiaName.isEmpty {
                            Text(product.odiaName)
                                .foregroundColor(AaharNestColors.primaryGreen)
                                .fontWeight(.medium)
                            Text("•")
                                .foregroundColor(AaharNestColors.mutedSageText)
                        }
                        Text(product.packSize)
                            .foregroundColor(AaharNestColors.mutedSageText)
                    }
                    .font(AaharNestTypography.body(11.5))
                    .lineLimit(1)

                    priceRow
                }
            }
            .buttonStyle(.plain)

            if cartQuantity > 0, let onDecrementCart {
                HStack(spacing: 0) {
                    Button(action: onDecrementCart) {
                        Image(systemName: "minus")
                            .font(.system(size: 12, weight: .bold))
                            .frame(maxWidth: .infinity, minHeight: 32)
                    }
                    Text("\(cartQuantity)")
                        .font(AaharNestTypography.body(13, weight: .bold))
                        .frame(minWidth: 28)
                    Button(action: onAddToCart) {
                        Image(systemName: "plus")
                            .font(.system(size: 12, weight: .bold))
                            .frame(maxWidth: .infinity, minHeight: 32)
                    }
                }
                .foregroundColor(AaharNestColors.pureWhite)
                .background(AaharNestColors.primaryGreen)
                .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
            } else {
                MetallicAddButton(
                    title: "Add to Cart",
                    enableShine: enableMetallicButtonShine,
                    isCompact: true,
                    action: onAddToCart
                )
            }
        }
        .padding(10)
        .background(AaharNestColors.pureWhite)
        .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 16, style: .continuous)
                .stroke(
                    product.isTodaysDeal ? AaharNestColors.harvestGold.opacity(0.65) : AaharNestColors.warmBorder,
                    lineWidth: product.isTodaysDeal ? 1.2 : 1
                )
        )
        .onAppear {
            if product.isTodaysDeal {
                if AppConfig.isUITesting {
                    dealPulse = true
                } else {
                    withAnimation(.easeInOut(duration: 1.5).repeatForever(autoreverses: true)) {
                        dealPulse = true
                    }
                }
            }
        }
    }

    @ViewBuilder
    private var badgeView: some View {
        if product.isTodaysDeal {
            Text(product.dealBadge.isEmpty ? "DEAL" : product.dealBadge.uppercased())
                .font(.system(size: 9.5, weight: .heavy))
                .foregroundColor(AaharNestColors.deepForest)
                .padding(.horizontal, 7)
                .padding(.vertical, 3)
                .background(AaharNestColors.harvestGold)
                .clipShape(Capsule())
        } else if product.discountPct >= 15 {
            Text("\(product.discountPct)% OFF")
                .font(.system(size: 9.5, weight: .bold))
                .foregroundColor(AaharNestColors.pureWhite)
                .padding(.horizontal, 7)
                .padding(.vertical, 3)
                .background(AaharNestColors.primaryGreen)
                .clipShape(Capsule())
        } else if product.isNew {
            Text("NEW")
                .font(.system(size: 9.5, weight: .bold))
                .foregroundColor(AaharNestColors.deepForest)
                .padding(.horizontal, 7)
                .padding(.vertical, 3)
                .background(AaharNestColors.sageSurface)
                .clipShape(Capsule())
        }
    }

    private var priceRow: some View {
        HStack(alignment: .firstTextBaseline, spacing: 5) {
            Text(formatINR(product.effectivePrice))
                .font(AaharNestTypography.body(15, weight: .bold))
                .foregroundColor(product.isTodaysDeal ? AaharNestColors.deepAmber : AaharNestColors.deepForest)
                .padding(.horizontal, product.isTodaysDeal ? 5 : 0)
                .padding(.vertical, product.isTodaysDeal ? 1 : 0)
                .background(
                    product.isTodaysDeal
                        ? AaharNestColors.harvestGold.opacity(dealPulse ? 0.34 : 0.14)
                        : Color.clear
                )
                .clipShape(RoundedRectangle(cornerRadius: 6, style: .continuous))

            if product.mrp > product.effectivePrice {
                Text(formatINR(product.mrp))
                    .font(AaharNestTypography.body(11.5))
                    .foregroundColor(AaharNestColors.mutedSageText)
                    .strikethrough()
            }
            Spacer(minLength: 0)
        }
    }
}

struct ProductListRowView: View {
    let product: Product
    let isWishlisted: Bool
    let cartQuantity: Int
    var onSelect: () -> Void
    var onToggleWishlist: () -> Void
    var onAddToCart: () -> Void

    var body: some View {
        HStack(spacing: 12) {
            Button(action: onSelect) {
                BrandAssetImage(subpath: product.imageSubpath, contentMode: .fill)
                    .frame(width: 92, height: 92)
                    .background(AaharNestColors.softCream)
                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
            }
            .buttonStyle(.plain)

            VStack(alignment: .leading, spacing: 4) {
                Button(action: onSelect) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(product.name)
                            .font(AaharNestTypography.body(14.5, weight: .semibold))
                            .foregroundColor(AaharNestColors.charcoalText)
                            .lineLimit(2)
                        HStack(spacing: 4) {
                            if !product.odiaName.isEmpty {
                                Text(product.odiaName)
                                    .foregroundColor(AaharNestColors.primaryGreen)
                                Text("•")
                                    .foregroundColor(AaharNestColors.mutedSageText)
                            }
                            Text(product.packSize)
                                .foregroundColor(AaharNestColors.mutedSageText)
                        }
                        .font(AaharNestTypography.body(12))
                    }
                }
                .buttonStyle(.plain)

                Spacer(minLength: 2)

                HStack {
                    HStack(alignment: .firstTextBaseline, spacing: 6) {
                        Text(formatINR(product.effectivePrice))
                            .font(AaharNestTypography.body(15, weight: .bold))
                            .foregroundColor(product.isTodaysDeal ? AaharNestColors.deepAmber : AaharNestColors.deepForest)
                        if product.mrp > product.effectivePrice {
                            Text(formatINR(product.mrp))
                                .font(AaharNestTypography.body(12))
                                .foregroundColor(AaharNestColors.mutedSageText)
                                .strikethrough()
                        }
                    }

                    Spacer()

                    Button(action: onToggleWishlist) {
                        Image(systemName: isWishlisted ? "heart.fill" : "heart")
                            .font(.system(size: 14, weight: .semibold))
                            .foregroundColor(isWishlisted ? AaharNestColors.deepAmber : AaharNestColors.mutedSageText)
                            .frame(width: 32, height: 32)
                    }

                    Button(action: onAddToCart) {
                        Text(cartQuantity > 0 ? "Add (\(cartQuantity))" : "Add")
                            .font(AaharNestTypography.body(12.5, weight: .bold))
                            .foregroundColor(AaharNestColors.pureWhite)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 7)
                            .background(AaharNestColors.deepForest)
                            .clipShape(RoundedRectangle(cornerRadius: 9, style: .continuous))
                    }
                }
            }
        }
        .padding(10)
        .background(AaharNestColors.pureWhite)
        .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 16, style: .continuous)
                .stroke(AaharNestColors.warmBorder, lineWidth: 1)
        )
    }
}

struct FreeShippingProgressView: View {
    let subtotal: Int

    private var threshold: Int { AppConfig.freeShippingThreshold }
    private var progress: Double { min(1.0, Double(subtotal) / Double(max(1, threshold))) }
    private var remaining: Int { max(0, threshold - subtotal) }

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            HStack(spacing: 6) {
                Image(systemName: remaining == 0 ? "checkmark.seal.fill" : "truck.box.fill")
                    .foregroundColor(remaining == 0 ? AaharNestColors.primaryGreen : AaharNestColors.deepAmber)
                if remaining == 0 {
                    Text("You unlocked Free Shipping!")
                        .font(AaharNestTypography.body(13, weight: .semibold))
                        .foregroundColor(AaharNestColors.deepForest)
                } else {
                    Text("Add \(formatINR(remaining)) more for Free Shipping (over \(formatINR(threshold)))")
                        .font(AaharNestTypography.body(12.5, weight: .medium))
                        .foregroundColor(AaharNestColors.charcoalText)
                }
            }

            GeometryReader { geo in
                ZStack(alignment: .leading) {
                    Capsule()
                        .fill(AaharNestColors.sageSurface)
                    Capsule()
                        .fill(remaining == 0 ? AaharNestColors.primaryGreen : AaharNestColors.harvestGold)
                        .frame(width: geo.size.width * progress)
                }
            }
            .frame(height: 6)
        }
        .padding(12)
        .background(AaharNestColors.pureWhite)
        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 14, style: .continuous)
                .stroke(AaharNestColors.warmBorder, lineWidth: 1)
        )
    }
}
