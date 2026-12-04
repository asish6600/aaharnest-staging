import SwiftUI

struct SplashView: View {
    @State private var logoScale: CGFloat = 0.84
    @State private var logoOpacity: Double = 0.0
    @State private var glowScale: CGFloat = 0.8
    @State private var glowOpacity: Double = 0.15

    private var resolvedLogoScale: CGFloat {
        AppConfig.isUITesting ? 1.0 : logoScale
    }

    private var resolvedLogoOpacity: Double {
        AppConfig.isUITesting ? 1.0 : logoOpacity
    }

    private var resolvedGlowScale: CGFloat {
        AppConfig.isUITesting ? 1.0 : glowScale
    }

    private var resolvedGlowOpacity: Double {
        AppConfig.isUITesting ? 0.35 : glowOpacity
    }

    var body: some View {
        ZStack {
            AaharNestColors.warmCream
                .ignoresSafeArea()

            Circle()
                .fill(
                    RadialGradient(
                        gradient: Gradient(colors: [
                            AaharNestColors.harvestGold.opacity(0.32),
                            AaharNestColors.sageSurface.opacity(0.28),
                            Color.clear
                        ]),
                        center: .center,
                        startRadius: 16,
                        endRadius: 150
                    )
                )
                .frame(width: 280, height: 280)
                .scaleEffect(resolvedGlowScale)
                .opacity(resolvedGlowOpacity)

            VStack(spacing: 16) {
                AaharNestLogoMark(size: 112)
                    .scaleEffect(resolvedLogoScale)
                    .opacity(resolvedLogoOpacity)
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel("AaharNest logo")
                    .accessibilityIdentifier("splash_logo")

                VStack(spacing: 5) {
                    Text("AaharNest")
                        .font(AaharNestTypography.editorialHeadline(32, weight: .bold))
                        .foregroundColor(AaharNestColors.deepForest)
                        .accessibilityIdentifier("splash_brand_title")

                    Text("Pure. Genuine. Authentic Indian.")
                        .font(AaharNestTypography.body(14, weight: .medium))
                        .foregroundColor(AaharNestColors.mutedSageText)
                }
                .opacity(resolvedLogoOpacity)
            }
        }
        .onAppear {
            guard !AppConfig.isUITesting else { return }
            withAnimation(.easeOut(duration: 0.75)) {
                logoScale = 1.0
                logoOpacity = 1.0
            }
            withAnimation(.easeInOut(duration: 1.4).repeatForever(autoreverses: true)) {
                glowScale = 1.1
                glowOpacity = 0.45
            }
        }
    }
}
