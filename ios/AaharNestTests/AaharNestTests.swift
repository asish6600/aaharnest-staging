import XCTest
@testable import AaharNest

private final class InMemoryKeychainStore: KeychainStoring, @unchecked Sendable {
    private var storage: [String: Data] = [:]
    private let lock = NSLock()

    func saveData(_ data: Data, account: String) throws {
        lock.lock()
        defer { lock.unlock() }
        storage[account] = data
    }

    func loadData(account: String) throws -> Data? {
        lock.lock()
        defer { lock.unlock() }
        return storage[account]
    }

    func deleteData(account: String) throws {
        lock.lock()
        defer { lock.unlock() }
        storage.removeValue(forKey: account)
    }
}

private final class MockURLTransport: URLTransport, @unchecked Sendable {
    var handler: ((URLRequest) throws -> (Data, HTTPURLResponse))?
    private(set) var recordedRequests: [URLRequest] = []

    func data(for request: URLRequest) async throws -> (Data, URLResponse) {
        recordedRequests.append(request)
        guard let handler else {
            throw URLError(.badServerResponse)
        }
        return try handler(request)
    }
}

final class AaharNestTests: XCTestCase {

    func testCatalogCompletenessAndDeals() {
        XCTAssertEqual(CatalogData.categories.count, 15)
        XCTAssertEqual(CatalogData.combos.count, 4)
        XCTAssertEqual(CatalogData.allProducts.count, 86)
        XCTAssertFalse(CatalogData.todaysDeals().isEmpty)

        let ragiResults = CatalogData.filterProducts(ProductFilter(query: "Mandia"))
        XCTAssertFalse(ragiResults.isEmpty)
        XCTAssertTrue(ragiResults.contains(where: { $0.slug == "organic-ragi-whole" }))
    }

    func testBoxDiscountTiers() {
        let twoEligible = [
            CartItem(
                variantSlug: "organic-ragi-whole",
                productSlug: "organic-ragi-whole",
                name: "Ragi",
                packSize: "1 kg",
                unitPrice: 100,
                quantity: 3,
                imageSubpath: "",
                categorySlug: "organic-millets-grains",
                mrp: 110
            ),
            CartItem(
                variantSlug: "organic-moong-dal",
                productSlug: "organic-moong-dal",
                name: "Moong Dal",
                packSize: "1 kg",
                unitPrice: 150,
                quantity: 1,
                imageSubpath: "",
                categorySlug: "organic-pulses-dals",
                mrp: 170
            )
        ]
        let summaryTwo = BoxDiscountEngine.calculate(cartItems: twoEligible)
        XCTAssertEqual(summaryTwo.distinctEligibleCount, 2)
        XCTAssertEqual(summaryTwo.discountPct, 0)
        XCTAssertEqual(summaryTwo.discountAmount, 0)
        XCTAssertEqual(summaryTwo.nextTierRemaining, 1)
        XCTAssertEqual(summaryTwo.nextTierPct, 5)

        let threeEligiblePlusOil = twoEligible + [
            CartItem(
                variantSlug: "organic-turmeric-powder",
                productSlug: "organic-turmeric-powder",
                name: "Turmeric",
                packSize: "200 g",
                unitPrice: 100,
                quantity: 1,
                imageSubpath: "",
                categorySlug: "organic-spices",
                mrp: 110
            ),
            CartItem(
                variantSlug: "cold-pressed-mustard-oil",
                productSlug: "cold-pressed-mustard-oil",
                name: "Mustard Oil",
                packSize: "1 L",
                unitPrice: 300,
                quantity: 1,
                imageSubpath: "",
                categorySlug: "cold-pressed-oils",
                mrp: 320
            )
        ]
        let summaryThree = BoxDiscountEngine.calculate(cartItems: threeEligiblePlusOil)
        XCTAssertEqual(summaryThree.distinctEligibleCount, 3)
        XCTAssertEqual(summaryThree.discountPct, 5)
        XCTAssertEqual(summaryThree.eligibleSubtotal, 550)
        XCTAssertEqual(summaryThree.discountAmount, 27)
        XCTAssertEqual(summaryThree.nextTierRemaining, 2)
        XCTAssertEqual(summaryThree.nextTierPct, 10)

        let fiveEligible = threeEligiblePlusOil + [
            CartItem(
                variantSlug: "organic-ragi-flour",
                productSlug: "organic-ragi-flour",
                name: "Ragi Flour",
                packSize: "1 kg",
                unitPrice: 120,
                quantity: 1,
                imageSubpath: "",
                categorySlug: "organic-flours",
                mrp: 140
            ),
            CartItem(
                variantSlug: "organic-cumin-seeds",
                productSlug: "organic-cumin-seeds",
                name: "Cumin",
                packSize: "200 g",
                unitPrice: 130,
                quantity: 1,
                imageSubpath: "",
                categorySlug: "organic-spices",
                mrp: 150
            )
        ]
        let summaryFive = BoxDiscountEngine.calculate(cartItems: fiveEligible)
        XCTAssertEqual(summaryFive.distinctEligibleCount, 5)
        XCTAssertEqual(summaryFive.discountPct, 10)
        XCTAssertEqual(summaryFive.eligibleSubtotal, 800)
        XCTAssertEqual(summaryFive.discountAmount, 80)
        XCTAssertEqual(summaryFive.nextTierRemaining, 0)
    }

    func testBaseURLNormalization() {
        XCTAssertEqual(
            AppConfig.normalizedBaseURL(from: "https://api.aaharnest.com/")?.absoluteString,
            "https://api.aaharnest.com"
        )
        XCTAssertEqual(
            AppConfig.normalizedBaseURL(from: "https://api.aaharnest.com")?.absoluteString,
            "https://api.aaharnest.com"
        )
        XCTAssertNil(AppConfig.normalizedBaseURL(from: "   "))
        XCTAssertNil(AppConfig.normalizedBaseURL(from: "ftp://invalid.example.com"))
    }

    func testSecureCookieStorePersistsCsrfAndSessionCookies() throws {
        let keychain = InMemoryKeychainStore()
        let store = SecureCookieStore(keychain: keychain, account: "test_cookies")
        let apiURL = try XCTUnwrap(URL(string: "https://api.aaharnest.com/api/auth/login"))

        let response = try XCTUnwrap(
            HTTPURLResponse(
                url: apiURL,
                statusCode: 200,
                httpVersion: "HTTP/1.1",
                headerFields: [
                    "Set-Cookie": "an_csrf=csrf-token-123; Path=/; Secure, an_session=sess-abc; Path=/; HttpOnly; Secure"
                ]
            )
        )
        store.storeCookies(from: response, for: apiURL)

        XCTAssertEqual(store.csrfToken(for: apiURL), "csrf-token-123")
        let header = try XCTUnwrap(store.cookieHeader(for: apiURL))
        XCTAssertTrue(header.contains("an_csrf=csrf-token-123"))
        XCTAssertTrue(header.contains("an_session=sess-abc"))

        // Verify persistence across a new SecureCookieStore reading the same Keychain account.
        let reloaded = SecureCookieStore(keychain: keychain, account: "test_cookies")
        XCTAssertEqual(reloaded.csrfToken(for: apiURL), "csrf-token-123")

        reloaded.clearAll()
        XCTAssertNil(reloaded.csrfToken(for: apiURL))
    }

    func testAPIErrorParserHandlesFastAPISchemas() {
        let strData = Data(#"{"detail":"Invalid email or password."}"#.utf8)
        XCTAssertEqual(APIErrorParser.extractMessage(from: strData, statusCode: 401), "Invalid email or password.")

        let arrayData = Data(#"{"detail":[{"msg":"value is not a valid email address"}]}"#.utf8)
        XCTAssertEqual(
            APIErrorParser.extractMessage(from: arrayData, statusCode: 422),
            "value is not a valid email address"
        )
    }

    func testAPIServiceBootstrapsCsrfAndRetriesOn403() async throws {
        let keychain = InMemoryKeychainStore()
        let cookieStore = SecureCookieStore(keychain: keychain, account: "api_test_cookies")
        let transport = MockURLTransport()

        var postAttempt = 0
        transport.handler = { request in
            let url = request.url!
            if url.path.hasSuffix("/api/csrf") {
                let tokenValue = postAttempt == 0 ? "stale-csrf" : "fresh-csrf"
                let resp = HTTPURLResponse(
                    url: url,
                    statusCode: 200,
                    httpVersion: "HTTP/1.1",
                    headerFields: ["Set-Cookie": "an_csrf=\(tokenValue); Path=/; Secure"]
                )!
                return (Data(#"{"ok":true}"#.utf8), resp)
            }

            if url.path.hasSuffix("/api/auth/check") {
                postAttempt += 1
                if postAttempt == 1 {
                    XCTAssertEqual(request.value(forHTTPHeaderField: "X-CSRF-Token"), "stale-csrf")
                    let resp = HTTPURLResponse(url: url, statusCode: 403, httpVersion: "HTTP/1.1", headerFields: nil)!
                    return (Data(#"{"detail":"CSRF token invalid"}"#.utf8), resp)
                } else {
                    XCTAssertEqual(request.value(forHTTPHeaderField: "X-CSRF-Token"), "fresh-csrf")
                    let resp = HTTPURLResponse(url: url, statusCode: 200, httpVersion: "HTTP/1.1", headerFields: nil)!
                    return (Data(#"{"exists":true,"has_password":true}"#.utf8), resp)
                }
            }

            let notFound = HTTPURLResponse(url: url, statusCode: 404, httpVersion: "HTTP/1.1", headerFields: nil)!
            return (Data(), notFound)
        }

        let service = AaharNestAPIService(
            baseURLString: "https://api.aaharnest.com/",
            cookieStore: cookieStore,
            transport: transport
        )

        let result = try await service.checkEmail("customer@aaharnest.com")
        XCTAssertTrue(result.exists)
        XCTAssertTrue(result.hasPassword)
        XCTAssertEqual(postAttempt, 2)
        XCTAssertEqual(transport.recordedRequests.count, 4)
    }

    func testAllProductAndCategoryBrandAssetsDecodeCleanly() {
        let logo = BrandAssetLoader.image(forSubpath: "aaharnest-mark.png")
        XCTAssertNotNil(logo)
        XCTAssertGreaterThan(logo?.size.width ?? 0, 0)
        XCTAssertGreaterThan(logo?.size.height ?? 0, 0)

        for category in CatalogData.categories {
            let image = BrandAssetLoader.image(forSubpath: category.assetSubpath)
            XCTAssertNotNil(image, "Missing category image for \(category.slug)")
        }

        for product in CatalogData.allProducts {
            let image = BrandAssetLoader.image(forSubpath: product.imageSubpath)
            XCTAssertNotNil(image, "Missing product image for \(product.slug)")
            XCTAssertGreaterThan(image?.size.width ?? 0, 0)
            XCTAssertGreaterThan(image?.size.height ?? 0, 0)
        }
    }
}
