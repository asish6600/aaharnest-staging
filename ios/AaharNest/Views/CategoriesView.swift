import SwiftUI

struct CategoriesView: View {
    @ObservedObject var store: StoreViewModel
    let navigate: (StoreRoute) -> Void

    private let columns = [
        GridItem(.flexible(), spacing: 12),
        GridItem(.flexible(), spacing: 12)
    ]

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                HStack {
                    VStack(alignment: .leading, spacing: 3) {
                        Text("All 15 Categories")
                            .font(AaharNestTypography.editorialHeadline(22, weight: .bold))
                            .foregroundColor(AaharNestColors.deepForest)
                        Text("Handpicked single-origin Indian staples")
                            .font(AaharNestTypography.body(13))
                            .foregroundColor(AaharNestColors.mutedSageText)
                    }
                    Spacer()
                    Button {
                        navigate(.search())
                    } label: {
                        Image(systemName: "magnifyingglass")
                            .font(.system(size: 16, weight: .semibold))
                            .foregroundColor(AaharNestColors.deepForest)
                            .frame(width: 38, height: 38)
                            .background(AaharNestColors.pureWhite)
                            .clipShape(Circle())
                            .overlay(Circle().stroke(AaharNestColors.warmBorder, lineWidth: 1))
                    }
                }

                LazyVGrid(columns: columns, spacing: 12) {
                    ForEach(CatalogData.categories) { category in
                        Button {
                            navigate(.productList(categorySlug: category.slug, title: category.shortName))
                        } label: {
                            VStack(alignment: .leading, spacing: 8) {
                                BrandAssetImage(subpath: category.assetSubpath, contentMode: .fill)
                                    .frame(height: 112)
                                    .frame(maxWidth: .infinity)
                                    .background(AaharNestColors.softCream)
                                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))

                                Text(category.shortName)
                                    .font(AaharNestTypography.body(14.5, weight: .bold))
                                    .foregroundColor(AaharNestColors.deepForest)
                                    .lineLimit(1)

                                Text(category.tagline)
                                    .font(AaharNestTypography.body(11.5))
                                    .foregroundColor(AaharNestColors.mutedSageText)
                                    .lineLimit(2)
                                    .frame(height: 30, alignment: .topLeading)

                                Text("\(CatalogData.count(forCategory: category.slug)) products")
                                    .font(AaharNestTypography.body(11, weight: .semibold))
                                    .foregroundColor(AaharNestColors.primaryGreen)
                            }
                            .padding(10)
                            .background(AaharNestColors.pureWhite)
                            .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                            .overlay(
                                RoundedRectangle(cornerRadius: 16, style: .continuous)
                                    .stroke(AaharNestColors.warmBorder, lineWidth: 1)
                            )
                        }
                        .buttonStyle(.plain)
                        .accessibilityIdentifier("category_card_\(category.slug)")
                    }
                }
            }
            .padding(16)
        }
        .background(AaharNestColors.warmCream.ignoresSafeArea())
        .navigationTitle("Categories")
        .navigationBarTitleDisplayMode(.inline)
    }
}
