import SwiftUI

struct OrdersView: View {
    @ObservedObject var store: StoreViewModel
    let navigate: (StoreRoute) -> Void

    private let timelineSteps: [OrderStatus] = [.placed, .packed, .shipped, .delivered]

    var body: some View {
        ScrollView {
            VStack(spacing: 14) {
                if store.orders.isEmpty {
                    VStack(spacing: 12) {
                        Image(systemName: "shippingbox")
                            .font(.system(size: 44))
                            .foregroundColor(AaharNestColors.mutedSageText)
                        Text("No orders placed yet")
                            .font(AaharNestTypography.editorialHeadline(20, weight: .bold))
                            .foregroundColor(AaharNestColors.deepForest)
                        Text("Once you place an order, you can track delivery milestones here.")
                            .font(AaharNestTypography.body(13.5))
                            .foregroundColor(AaharNestColors.mutedSageText)
                            .multilineTextAlignment(.center)
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 52)
                } else {
                    ForEach(store.orders) { order in
                        orderCard(order)
                    }
                }
            }
            .padding(16)
        }
        .background(AaharNestColors.warmCream.ignoresSafeArea())
        .navigationTitle("My Orders")
        .navigationBarTitleDisplayMode(.inline)
    }

    private func orderCard(_ order: Order) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text("Order #\(order.orderNumber)")
                        .font(AaharNestTypography.body(15, weight: .bold))
                        .foregroundColor(AaharNestColors.deepForest)
                    Text(order.createdAtLabel)
                        .font(AaharNestTypography.body(11.5))
                        .foregroundColor(AaharNestColors.mutedSageText)
                }
                Spacer()
                Text(order.status.rawValue.uppercased())
                    .font(.system(size: 10, weight: .bold))
                    .foregroundColor(order.status == .cancelled ? AaharNestColors.dangerRed : AaharNestColors.deepForest)
                    .padding(.horizontal, 9)
                    .padding(.vertical, 4)
                    .background(order.status == .cancelled ? AaharNestColors.dangerSurface : AaharNestColors.sageSurface)
                    .clipShape(Capsule())
            }

            if order.status != .cancelled {
                HStack(spacing: 6) {
                    ForEach(timelineSteps, id: \.rawValue) { step in
                        let reached = step.stepIndex <= order.status.stepIndex
                        VStack(spacing: 4) {
                            Capsule()
                                .fill(reached ? AaharNestColors.primaryGreen : AaharNestColors.warmBorder)
                                .frame(height: 5)
                            Text(step.rawValue)
                                .font(.system(size: 10, weight: reached ? .bold : .regular))
                                .foregroundColor(reached ? AaharNestColors.deepForest : AaharNestColors.mutedSageText)
                        }
                    }
                }
                .padding(.vertical, 4)
            }

            Divider()

            ForEach(order.items) { item in
                Button {
                    navigate(.productDetail(productSlug: item.productSlug))
                } label: {
                    HStack {
                        Text("\(item.quantity)x \(item.name) (\(item.packSize))")
                            .font(AaharNestTypography.body(13))
                            .foregroundColor(AaharNestColors.charcoalText)
                            .lineLimit(1)
                        Spacer()
                        Text(formatINR(item.unitPrice * item.quantity))
                            .font(AaharNestTypography.body(13, weight: .semibold))
                            .foregroundColor(AaharNestColors.deepForest)
                    }
                }
                .buttonStyle(.plain)
            }

            Divider()

            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text(order.paymentMethod.displayTitle)
                        .font(AaharNestTypography.body(11.5))
                        .foregroundColor(AaharNestColors.mutedSageText)
                    Text("Deliver to: \(order.deliveryAddress.city), \(order.deliveryAddress.pincode)")
                        .font(AaharNestTypography.body(11.5))
                        .foregroundColor(AaharNestColors.mutedSageText)
                }
                Spacer()
                Text("Total: \(formatINR(order.total))")
                    .font(AaharNestTypography.body(15, weight: .bold))
                    .foregroundColor(AaharNestColors.deepForest)
            }

            if order.status.canCancel {
                Button {
                    store.cancelOrder(orderNumber: order.orderNumber)
                } label: {
                    Text("Cancel Order")
                        .font(AaharNestTypography.body(12.5, weight: .bold))
                        .foregroundColor(AaharNestColors.dangerRed)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 9)
                        .background(AaharNestColors.dangerSurface)
                        .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
                }
            }
        }
        .padding(14)
        .background(AaharNestColors.pureWhite)
        .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 16, style: .continuous)
                .stroke(AaharNestColors.warmBorder, lineWidth: 1)
        )
    }
}
