import Foundation
import SwiftUI

enum AppTab: Int, CaseIterable, Hashable {
    case home
    case categories
    case buildBox
    case cart
    case account

    var title: String {
        switch self {
        case .home: return "Home"
        case .categories: return "Categories"
        case .buildBox: return "Box"
        case .cart: return "Cart"
        case .account: return "Account"
        }
    }

    var systemImage: String {
        switch self {
        case .home: return "house.fill"
        case .categories: return "square.grid.2x2.fill"
        case .buildBox: return "shippingbox.fill"
        case .cart: return "cart.fill"
        case .account: return "person.crop.circle.fill"
        }
    }
}

enum RootScreen: Equatable {
    case splash
    case auth
    case main
}

enum AuthStep: Equatable {
    case emailEntry
    case passwordSignIn(email: String)
    case otpVerification(email: String, isNewAccount: Bool, infoBanner: String?)
    case forgotPasswordRequest(email: String)
    case forgotPasswordReset(email: String, infoBanner: String?)
}

@MainActor
final class StoreViewModel: ObservableObject {
    @Published var rootScreen: RootScreen = .splash
    @Published var selectedTab: AppTab = .home
    @Published var selectedOrderNumber: String?

    @Published var cart: [CartItem] = []
    @Published var wishlistSlugs: [String] = []
    @Published var addresses: [Address] = []
    @Published var orders: [Order] = []
    @Published var reviews: [ProductReview] = []
    @Published var session: AuthSession = AuthSession()

    @Published var authStep: AuthStep = .emailEntry
    @Published var isAuthBusy: Bool = false
    @Published var authError: String?
    @Published var authNotice: String?

    @Published var serverStatusBanner: String?
    @Published var isCheckingServer: Bool = false
    @Published var toastMessage: String?

    private let persistence: StorePersistence
    private let api: AaharNestAPIService
    private var hasStartedBootstrap = false

    init(
        persistence: StorePersistence = StorePersistence(),
        api: AaharNestAPIService = AaharNestAPIService()
    ) {
        self.persistence = persistence
        self.api = api

        let snapshot = persistence.loadSnapshot()
        self.cart = snapshot.cart
        self.wishlistSlugs = snapshot.wishlistSlugs
        self.addresses = snapshot.addresses
        self.orders = snapshot.orders
        self.reviews = snapshot.reviews
        self.session = snapshot.session

        _ = api.updateBaseURL(snapshot.session.resolvedBaseURLString)
    }

    // MARK: - Derived Store Totals

    var cartCount: Int {
        cart.reduce(0) { $0 + $1.quantity }
    }

    var subtotal: Int {
        cart.reduce(0) { $0 + ($1.unitPrice * $1.quantity) }
    }

    var boxDiscount: BoxDiscountSummary {
        BoxDiscountEngine.calculate(cartItems: cart)
    }

    var discountedSubtotal: Int {
        max(0, subtotal - boxDiscount.discountAmount)
    }

    var shippingFee: Int {
        guard !cart.isEmpty else { return 0 }
        return discountedSubtotal >= AppConfig.freeShippingThreshold ? 0 : AppConfig.standardShippingFee
    }

    var freeShippingRemaining: Int {
        max(0, AppConfig.freeShippingThreshold - discountedSubtotal)
    }

    var grandTotal: Int {
        discountedSubtotal + shippingFee
    }

    var defaultAddress: Address? {
        addresses.first(where: { $0.isDefault }) ?? addresses.first
    }

    var wishlistProducts: [Product] {
        wishlistSlugs.compactMap { CatalogData.product(for: $0) }
    }

    // MARK: - Splash & Session Bootstrap

    func startAppLifecycle() async {
        guard !hasStartedBootstrap else { return }
        hasStartedBootstrap = true

        async let minimumSplashDelay: Void = splashMinimumWait()

        if ProcessInfo.processInfo.arguments.contains("-UITesting") {
            await minimumSplashDelay
            authStep = .emailEntry
            rootScreen = .auth
            return
        }

        let serverUser = try? await api.fetchCurrentUser()
        await minimumSplashDelay

        if let verifiedUser = serverUser {
            applySignedInSession(verifiedUser)
            rootScreen = .main
        } else {
            // If offline or server didn't confirm session, clear stale signed-in flag unless session cookie verified.
            if session.isSignedIn {
                var cleared = session
                cleared.isSignedIn = false
                session = cleared
                persist()
            }
            authStep = .emailEntry
            rootScreen = .auth
        }
    }

    private func splashMinimumWait() async {
        try? await Task.sleep(nanoseconds: 1_750_000_000)
    }

    func continueAsGuest() {
        authError = nil
        authNotice = nil
        rootScreen = .main
    }

    func openSignIn() {
        authError = nil
        authNotice = nil
        authStep = .emailEntry
        rootScreen = .auth
    }

    // MARK: - Live FastAPI Authentication

    func checkEmailAndProceed(_ rawEmail: String) async {
        let email = rawEmail.trimmingCharacters(in: .whitespacesAndNewlines)
        guard isValidEmail(email) else {
            authError = "Please enter a valid email address."
            return
        }

        isAuthBusy = true
        authError = nil
        authNotice = nil
        defer { isAuthBusy = false }

        do {
            let result = try await api.checkEmail(email)
            if result.exists && result.hasPassword {
                authStep = .passwordSignIn(email: email)
            } else {
                let otpResp = try await api.requestOTP(email: email)
                let msg = otpResp.message ?? "A verification code has been sent to \(email)."
                authStep = .otpVerification(email: email, isNewAccount: !result.exists, infoBanner: msg)
            }
        } catch {
            authError = error.localizedDescription
        }
    }

    func signInWithPassword(email: String, password: String) async {
        guard !password.isEmpty else {
            authError = "Please enter your password."
            return
        }

        isAuthBusy = true
        authError = nil
        authNotice = nil
        defer { isAuthBusy = false }

        do {
            let newSession = try await api.login(email: email, password: password)
            applySignedInSession(newSession)
            rootScreen = .main
        } catch {
            authError = error.localizedDescription
        }
    }

    func requestOTP(email: String, isNewAccount: Bool = false) async {
        isAuthBusy = true
        authError = nil
        authNotice = nil
        defer { isAuthBusy = false }

        do {
            let response = try await api.requestOTP(email: email)
            let msg = response.message ?? "Verification code sent to \(email)."
            authStep = .otpVerification(email: email, isNewAccount: isNewAccount, infoBanner: msg)
        } catch {
            authError = error.localizedDescription
        }
    }

    func verifyOTPAndSignIn(email: String, code: String, name: String?) async {
        let trimmedCode = code.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmedCode.isEmpty else {
            authError = "Please enter the OTP code sent to your email."
            return
        }

        isAuthBusy = true
        authError = nil
        authNotice = nil
        defer { isAuthBusy = false }

        do {
            let newSession = try await api.verifyOTP(email: email, code: trimmedCode, name: name)
            applySignedInSession(newSession)
            rootScreen = .main
        } catch {
            authError = error.localizedDescription
        }
    }

    func sendForgotPasswordOTP(email: String) async {
        let cleanEmail = email.trimmingCharacters(in: .whitespacesAndNewlines)
        guard isValidEmail(cleanEmail) else {
            authError = "Please enter a valid email address."
            return
        }

        isAuthBusy = true
        authError = nil
        authNotice = nil
        defer { isAuthBusy = false }

        do {
            let resp = try await api.forgotPassword(email: cleanEmail)
            let msg = resp.message ?? "If an account exists, a password reset code has been sent."
            authStep = .forgotPasswordReset(email: cleanEmail, infoBanner: msg)
        } catch {
            authError = error.localizedDescription
        }
    }

    func resetPassword(email: String, code: String, newPassword: String) async {
        let cleanCode = code.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !cleanCode.isEmpty else {
            authError = "Please enter the reset code."
            return
        }
        guard newPassword.count >= 8 else {
            authError = "New password must be at least 8 characters."
            return
        }

        isAuthBusy = true
        authError = nil
        authNotice = nil
        defer { isAuthBusy = false }

        do {
            let resp = try await api.resetPassword(email: email, code: cleanCode, newPassword: newPassword)
            authNotice = resp.message ?? "Password updated. Sign in with your new password."
            authStep = .passwordSignIn(email: email)
        } catch {
            authError = error.localizedDescription
        }
    }

    func signOut(allDevices: Bool = false) async {
        isAuthBusy = true
        defer { isAuthBusy = false }

        if allDevices {
            try? await api.logoutAll()
        } else {
            try? await api.logout()
        }

        var next = session
        next.isSignedIn = false
        next.email = ""
        next.displayName = "AaharNest Customer"
        next.mobile = ""
        next.role = .customer
        session = next
        persist()

        authStep = .emailEntry
        authError = nil
        authNotice = allDevices ? "Signed out from all devices." : "Signed out successfully."
        rootScreen = .auth
    }

    func refreshSessionFromServer() async {
        isCheckingServer = true
        serverStatusBanner = nil
        defer { isCheckingServer = false }

        do {
            let health = try await api.healthCheck()
            let me = try? await api.fetchCurrentUser()
            if let verified = me {
                applySignedInSession(verified)
                serverStatusBanner = "Connected (\(health.env ?? "api")) • Signed in as \(verified.email)"
            } else {
                if session.isSignedIn {
                    var cleared = session
                    cleared.isSignedIn = false
                    session = cleared
                    persist()
                }
                serverStatusBanner = "Server online (\(health.status)) • Not signed in"
            }
        } catch {
            serverStatusBanner = "Connection check failed: \(error.localizedDescription)"
        }
    }

    func configureEnvironment(_ env: APIEnvironment, customURL: String) async {
        let candidateRaw = env == .custom ? customURL : env.defaultBaseURLString
        guard api.updateBaseURL(candidateRaw) else {
            serverStatusBanner = "Invalid API URL. Use an https:// or http:// URL."
            return
        }

        var updated = session
        updated.environment = env
        if env == .custom {
            updated.customBaseURL = candidateRaw.trimmingCharacters(in: .whitespacesAndNewlines)
        }
        updated.isSignedIn = false
        session = updated
        persist()

        await refreshSessionFromServer()
    }

    // MARK: - Cart & Wishlist

    func addToCart(product: Product, variant: PackVariant? = nil, quantity: Int = 1) {
        guard quantity > 0 else { return }
        let targetSlug = variant?.slug ?? product.slug
        let targetPack = variant?.packSize ?? product.packSize
        let targetPrice = variant?.price ?? product.effectivePrice
        let targetMRP = variant?.mrp ?? product.mrp

        if let index = cart.firstIndex(where: { $0.variantSlug == targetSlug }) {
            cart[index].quantity += quantity
        } else {
            cart.append(
                CartItem(
                    variantSlug: targetSlug,
                    productSlug: product.slug,
                    name: product.name,
                    packSize: targetPack,
                    unitPrice: targetPrice,
                    quantity: quantity,
                    imageSubpath: product.imageSubpath,
                    categorySlug: product.category,
                    mrp: targetMRP
                )
            )
        }
        persist()
        showToast("Added \(product.name) (\(targetPack)) to cart")
    }

    func updateCartQuantity(variantSlug: String, quantity: Int) {
        if quantity <= 0 {
            cart.removeAll { $0.variantSlug == variantSlug }
        } else if let index = cart.firstIndex(where: { $0.variantSlug == variantSlug }) {
            cart[index].quantity = quantity
        }
        persist()
    }

    func quantityInCart(variantSlug: String) -> Int {
        cart.first(where: { $0.variantSlug == variantSlug })?.quantity ?? 0
    }

    func totalQuantityInCart(productSlug: String) -> Int {
        cart.filter { $0.productSlug == productSlug }.reduce(0) { $0 + $1.quantity }
    }

    func clearCart() {
        cart.removeAll()
        persist()
    }

    func isWishlisted(_ productSlug: String) -> Bool {
        wishlistSlugs.contains(productSlug)
    }

    func toggleWishlist(_ productSlug: String) {
        if let index = wishlistSlugs.firstIndex(of: productSlug) {
            wishlistSlugs.remove(at: index)
            showToast("Removed from wishlist")
        } else {
            wishlistSlugs.insert(productSlug, at: 0)
            showToast("Saved to wishlist")
        }
        persist()
    }

    // MARK: - Addresses

    func saveAddress(_ address: Address) {
        var nextAddresses = addresses
        if address.isDefault {
            nextAddresses = nextAddresses.map { existing in
                var copy = existing
                copy.isDefault = false
                return copy
            }
        }
        if let idx = nextAddresses.firstIndex(where: { $0.id == address.id }) {
            nextAddresses[idx] = address
        } else {
            nextAddresses.append(address)
        }
        if !nextAddresses.contains(where: { $0.isDefault }), !nextAddresses.isEmpty {
            nextAddresses[0].isDefault = true
        }
        addresses = nextAddresses
        persist()
        showToast("Address saved")
    }

    func setDefaultAddress(id: String) {
        addresses = addresses.map { existing in
            var copy = existing
            copy.isDefault = (copy.id == id)
            return copy
        }
        persist()
    }

    func deleteAddress(id: String) {
        addresses.removeAll { $0.id == id }
        if !addresses.contains(where: { $0.isDefault }), !addresses.isEmpty {
            addresses[0].isDefault = true
        }
        persist()
        showToast("Address removed")
    }

    // MARK: - Orders & Reviews

    func placeOrder(address: Address, paymentMethod: PaymentMethod, paymentReference: String = "") -> Order {
        let formatter = DateFormatter()
        formatter.dateFormat = "dd MMM yyyy, hh:mm a"
        let nowLabel = formatter.string(from: Date())
        let suffix = String(Int.random(in: 1000...9999))
        let orderNumber = "AN-\(Int(Date().timeIntervalSince1970) % 100000)-\(suffix)"

        let created = Order(
            orderNumber: orderNumber,
            createdAtLabel: nowLabel,
            status: .placed,
            items: cart,
            subtotal: subtotal,
            boxDiscount: boxDiscount.discountAmount,
            shipping: shippingFee,
            total: grandTotal,
            paymentMethod: paymentMethod,
            paymentReference: paymentReference.isEmpty
                ? (paymentMethod == .cod ? "Pay on delivery" : "Pending gateway reference")
                : paymentReference,
            deliveryAddress: address,
            cancelledAt: nil
        )

        orders.insert(created, at: 0)
        cart.removeAll()
        persist()
        return created
    }

    func cancelOrder(orderNumber: String) {
        guard let idx = orders.firstIndex(where: { $0.orderNumber == orderNumber }),
              orders[idx].status.canCancel else {
            return
        }
        let formatter = DateFormatter()
        formatter.dateFormat = "dd MMM yyyy, hh:mm a"
        orders[idx].status = .cancelled
        orders[idx].cancelledAt = formatter.string(from: Date())
        persist()
        showToast("Order \(orderNumber) cancelled")
    }

    func reviews(for productSlug: String) -> [ProductReview] {
        reviews.filter { $0.productSlug == productSlug }
    }

    func addReview(productSlug: String, rating: Int, comment: String) {
        let trimmed = comment.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        let formatter = DateFormatter()
        formatter.dateFormat = "dd MMM yyyy"
        let review = ProductReview(
            id: UUID().uuidString,
            productSlug: productSlug,
            authorName: session.isSignedIn ? session.displayName : "Verified Customer",
            rating: max(1, min(5, rating)),
            comment: trimmed,
            createdAt: formatter.string(from: Date())
        )
        reviews.insert(review, at: 0)
        persist()
        showToast("Review submitted")
    }

    func showToast(_ message: String) {
        toastMessage = message
        Task {
            try? await Task.sleep(nanoseconds: 2_200_000_000)
            if self.toastMessage == message {
                self.toastMessage = nil
            }
        }
    }

    // MARK: - Helpers

    private func applySignedInSession(_ serverSession: AuthSession) {
        var merged = serverSession
        merged.environment = session.environment
        merged.customBaseURL = session.customBaseURL
        merged.isSignedIn = true
        session = merged
        persist()
    }

    private func persist() {
        let snapshot = PersistedStoreSnapshot(
            cart: cart,
            wishlistSlugs: wishlistSlugs,
            addresses: addresses,
            orders: orders,
            reviews: reviews,
            session: session
        )
        persistence.saveSnapshot(snapshot)
    }

    private func isValidEmail(_ value: String) -> Bool {
        let parts = value.split(separator: "@")
        return parts.count == 2 && !parts[0].isEmpty && parts[1].contains(".")
    }
}
