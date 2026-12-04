import SwiftUI

struct CartView: View {
    @ObservedObject var store: StoreViewModel
    let navigate: (StoreRoute) -> Void

    @State private var paymentMethod: PaymentMethod = .cod
    @State private var showOrderConfirmedSheet: Bool = false
    @State private var latestOrder: Order?

    var body: some View {
        Group {
            if store.cart.isEmpty {
                emptyState
            } else {
                cartContent
            }
        }
        .background(AaharNestColors.warmCream.ignoresSafeArea())
        .navigationTitle("Shopping Cart")
        .navigationBarTitleDisplayMode(.inline)
        .sheet(isPresented: $showOrderConfirmedSheet) {
            if let order = latestOrder {
                orderSuccessSheet(order: order)
            }
        }
    }

    private var emptyState: some View {
        VStack(spacing: 14) {
            Spacer()
            Image(systemName: "cart")
                .font(.system(size: 46))
                .foregroundColor(AaharNestColors.mutedSageText)
            Text("Your cart is empty")
                .font(AaharNestTypography.editorialHeadline(21, weight: .bold))
                .foregroundColor(AaharNestColors.deepForest)
            Text("Explore unpolished millets, cold-pressed oils, dals and spice blends.")
                .font(AaharNestTypography.body(13.5))
                .foregroundColor(AaharNestColors.mutedSageText)
                .multilineTextAlignment(.center)
                .padding(.horizontal, 32)
            Button("Explore Staples") {
                store.selectedTab = .home
            }
            .font(AaharNestTypography.body(14, weight: .bold))
            .foregroundColor(AaharNestColors.pureWhite)
            .padding(.horizontal, 22)
            .padding(.vertical, 12)
            .background(AaharNestColors.deepForest)
            .clipShape(Capsule())
            Spacer()
        }
        .frame(maxWidth: .infinity)
    }

    private var cartContent: some View {
        VStack(spacing: 0) {
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    FreeShippingProgressView(subtotal: store.discountedSubtotal)

                    if store.boxDiscount.discountPct > 0 {
                        HStack(spacing: 8) {
                            Image(systemName: "shippingbox.fill")
                                .foregroundColor(AaharNestColors.primaryGreen)
                            Text("Build-Your-Own-Box \(store.boxDiscount.discountPct)% discount applied (- \(formatINR(store.boxDiscount.discountAmount)))")
                                .font(AaharNestTypography.body(12.5, weight: .semibold))
                                .foregroundColor(AaharNestColors.deepForest)
                        }
                        .padding(12)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(AaharNestColors.sageSurface)
                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    }

                    ForEach(store.cart) { item in
                        cartItemRow(item)
                    }

                    deliveryAddressSection
                    paymentMethodSection
                    totalsSection
                }
                .padding(16)
            }

            checkoutFooter
        }
    }

    private func cartItemRow(_ item: CartItem) -> some View {
        HStack(spacing: 12) {
            Button {
                navigate(.productDetail(productSlug: item.productSlug))
            } label: {
                BrandAssetImage(subpath: item.imageSubpath, contentMode: .fill)
                    .frame(width: 72, height: 72)
                    .background(AaharNestColors.softCream)
                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
            }
            .buttonStyle(.plain)

            VStack(alignment: .leading, spacing: 4) {
                Text(item.name)
                    .font(AaharNestTypography.body(14, weight: .semibold))
                    .foregroundColor(AaharNestColors.charcoalText)
                    .lineLimit(2)
                Text(item.packSize)
                    .font(AaharNestTypography.body(12))
                    .foregroundColor(AaharNestColors.mutedSageText)
                Text(formatINR(item.unitPrice * item.quantity))
                    .font(AaharNestTypography.body(14.5, weight: .bold))
                    .foregroundColor(AaharNestColors.deepForest)
            }

            Spacer()

            HStack(spacing: 0) {
                Button {
                    store.updateCartQuantity(variantSlug: item.variantSlug, quantity: item.quantity - 1)
                } label: {
                    Image(systemName: item.quantity == 1 ? "trash" : "minus")
                        .font(.system(size: 12, weight: .bold))
                        .frame(width: 30, height: 32)
                }
                Text("\(item.quantity)")
                    .font(AaharNestTypography.body(13, weight: .bold))
                    .frame(minWidth: 24)
                Button {
                    store.updateCartQuantity(variantSlug: item.variantSlug, quantity: item.quantity + 1)
                } label: {
                    Image(systemName: "plus")
                        .font(.system(size: 12, weight: .bold))
                        .frame(width: 30, height: 32)
                }
            }
            .foregroundColor(AaharNestColors.deepForest)
            .background(AaharNestColors.sageSurface)
            .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
        }
        .padding(10)
        .background(AaharNestColors.pureWhite)
        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 14, style: .continuous)
                .stroke(AaharNestColors.warmBorder, lineWidth: 1)
        )
    }

    private var deliveryAddressSection: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Text("Delivery Address")
                    .font(AaharNestTypography.editorialHeadline(16, weight: .bold))
                    .foregroundColor(AaharNestColors.deepForest)
                Spacer()
                Button("Manage") {
                    navigate(.addresses)
                }
                .font(AaharNestTypography.body(12.5, weight: .semibold))
                .foregroundColor(AaharNestColors.primaryGreen)
            }

            if let addr = store.defaultAddress {
                VStack(alignment: .leading, spacing: 3) {
                    HStack {
                        Text(addr.label.uppercased())
                            .font(.system(size: 10, weight: .bold))
                            .foregroundColor(AaharNestColors.deepForest)
                            .padding(.horizontal, 7)
                            .padding(.vertical, 2)
                            .background(AaharNestColors.sageSurface)
                            .clipShape(Capsule())
                        Text(addr.recipientName)
                            .font(AaharNestTypography.body(13.5, weight: .semibold))
                    }
                    Text("\(addr.line1), \(addr.city), \(addr.state) – \(addr.pincode)")
                        .font(AaharNestTypography.body(12.5))
                        .foregroundColor(AaharNestColors.mutedSageText)
                    Text("Phone: \(addr.phone)")
                        .font(AaharNestTypography.body(12))
                        .foregroundColor(AaharNestColors.mutedSageText)
                }
            } else {
                Button("Add Delivery Address") {
                    navigate(.addresses)
                }
                .font(AaharNestTypography.body(13, weight: .bold))
                .foregroundColor(AaharNestColors.dangerRed)
            }
        }
        .padding(14)
        .background(AaharNestColors.pureWhite)
        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 14, style: .continuous)
                .stroke(AaharNestColors.warmBorder, lineWidth: 1)
        )
    }

    private var paymentMethodSection: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("Payment Method")
                .font(AaharNestTypography.editorialHeadline(16, weight: .bold))
                .foregroundColor(AaharNestColors.deepForest)

            ForEach(PaymentMethod.allCases, id: \.rawValue) { method in
                Button {
                    paymentMethod = method
                } label: {
                    HStack {
                        Image(systemName: paymentMethod == method ? "largecircle.fill.circle" : "circle")
                            .foregroundColor(paymentMethod == method ? AaharNestColors.deepForest : AaharNestColors.mutedSageText)
                        Text(method.displayTitle)
                            .font(AaharNestTypography.body(13.5, weight: .medium))
                            .foregroundColor(AaharNestColors.charcoalText)
                        Spacer()
                    }
                    .padding(.vertical, 4)
                }
                .buttonStyle(.plain)
            }
        }
        .padding(14)
        .background(AaharNestColors.pureWhite)
        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 14, style: .continuous)
                .stroke(AaharNestColors.warmBorder, lineWidth: 1)
        )
    }

    private var totalsSection: some View {
        VStack(spacing: 8) {
            summaryLine("Items Subtotal", formatINR(store.subtotal))
            if store.boxDiscount.discountAmount > 0 {
                summaryLine("Custom Box Discount (\(store.boxDiscount.discountPct)%)", "-\(formatINR(store.boxDiscount.discountAmount))", highlight: true)
            }
            summaryLine("Shipping", store.shippingFee == 0 ? "FREE" : formatINR(store.shippingFee), highlight: store.shippingFee == 0)
            Divider()
            HStack {
                Text("Order Total")
                    .font(AaharNestTypography.body(15, weight: .bold))
                    .foregroundColor(AaharNestColors.deepForest)
                Spacer()
                Text(formatINR(store.grandTotal))
                    .font(AaharNestTypography.body(17, weight: .bold))
                    .foregroundColor(AaharNestColors.deepForest)
            }
        }
        .padding(14)
        .background(AaharNestColors.pureWhite)
        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 14, style: .continuous)
                .stroke(AaharNestColors.warmBorder, lineWidth: 1)
        )
    }

    private func summaryLine(_ title: String, _ value: String, highlight: Bool = false) -> some View {
        HStack {
            Text(title)
                .font(AaharNestTypography.body(13))
                .foregroundColor(AaharNestColors.mutedSageText)
            Spacer()
            Text(value)
                .font(AaharNestTypography.body(13, weight: .semibold))
                .foregroundColor(highlight ? AaharNestColors.primaryGreen : AaharNestColors.charcoalText)
        }
    }

    private var checkoutFooter: some View {
        HStack {
            VStack(alignment: .leading, spacing: 2) {
                Text("Total Payable")
                    .font(AaharNestTypography.body(11.5))
                    .foregroundColor(AaharNestColors.mutedSageText)
                Text(formatINR(store.grandTotal))
                    .font(AaharNestTypography.body(18, weight: .bold))
                    .foregroundColor(AaharNestColors.deepForest)
            }
            Spacer()
            Button {
                guard let address = store.defaultAddress else {
                    navigate(.addresses)
                    return
                }
                let created = store.placeOrder(address: address, paymentMethod: paymentMethod)
                latestOrder = created
                showOrderConfirmedSheet = true
            } label: {
                Text("Place Order")
                    .font(AaharNestTypography.body(15, weight: .bold))
                    .foregroundColor(AaharNestColors.pureWhite)
                    .padding(.horizontal, 26)
                    .padding(.vertical, 13)
                    .background(AaharNestColors.deepForest)
                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
            }
            .accessibilityIdentifier("cart_place_order_button")
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 10)
        .background(AaharNestColors.pureWhite.shadow(color: .black.opacity(0.08), radius: 8, y: -2))
    }

    private func orderSuccessSheet(order: Order) -> some View {
        VStack(spacing: 16) {
            Spacer()
            Image(systemName: "checkmark.circle.fill")
                .font(.system(size: 56))
                .foregroundColor(AaharNestColors.primaryGreen)
            Text("Order Confirmed!")
                .font(AaharNestTypography.editorialHeadline(24, weight: .bold))
                .foregroundColor(AaharNestColors.deepForest)
            Text("Order #\(order.orderNumber) for \(formatINR(order.total)) has been placed.")
                .font(AaharNestTypography.body(14))
                .foregroundColor(AaharNestColors.mutedSageText)
                .multilineTextAlignment(.center)
                .padding(.horizontal, 24)

            Button("Track in My Orders") {
                showOrderConfirmedSheet = false
                navigate(.orders)
            }
            .font(AaharNestTypography.body(15, weight: .bold))
            .foregroundColor(AaharNestColors.pureWhite)
            .padding(.horizontal, 24)
            .padding(.vertical, 12)
            .background(AaharNestColors.deepForest)
            .clipShape(Capsule())

            Button("Continue Shopping") {
                showOrderConfirmedSheet = false
                store.selectedTab = .home
            }
            .font(AaharNestTypography.body(14, weight: .semibold))
            .foregroundColor(AaharNestColors.primaryGreen)
            Spacer()
        }
        .frame(maxWidth: .infinity)
        .background(AaharNestColors.warmCream.ignoresSafeArea())
    }
}
