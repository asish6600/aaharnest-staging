import XCTest

final class AaharNestUITests: XCTestCase {

    override func setUpWithError() throws {
        continueAfterFailure = false
    }

    @MainActor
    func testEndToEndGuestSmokeFlowAndScreenshots() throws {
        let app = XCUIApplication()
        app.launchArguments = ["-UITesting"]
        app.launch()

        // 1. Splash screen
        let splashLogo = app.descendants(matching: .any)["splash_logo"]
        let logoAppeared = splashLogo.waitForExistence(timeout: 10)
        let titleElement = app.staticTexts["AaharNest"]
        let titleAppeared = logoAppeared ? titleElement.exists : titleElement.waitForExistence(timeout: 4)
        XCTAssertTrue(logoAppeared || titleAppeared, "Splash screen logo or AaharNest title should be visible at launch")
        attachScreenshot(name: "01-splash-screen")

        // 2. Guest browsing from Auth screen -> Home screen
        let guestButton = app.buttons["guest_browse_button"]
        XCTAssertTrue(guestButton.waitForExistence(timeout: 12), "Browse AaharNest Store guest CTA should appear after splash")
        let hittablePredicate = NSPredicate(format: "isHittable == true")
        let hittableExpectation = XCTNSPredicateExpectation(predicate: hittablePredicate, object: guestButton)
        XCTAssertEqual(XCTWaiter.wait(for: [hittableExpectation], timeout: 5), .completed, "Guest browse CTA should be hittable")
        guestButton.tap()

        // 3. Home screen, header logo & announcement marquee
        let headerLogo = app.descendants(matching: .any)["header_logo_mark"]
        XCTAssertTrue(headerLogo.waitForExistence(timeout: 8), "Home screen header logo should be visible")
        let marquee = app.descendants(matching: .any)["announcement_marquee"]
        XCTAssertTrue(marquee.waitForExistence(timeout: 4), "Announcement marquee should be present on Home screen")
        let homeSearchBar = app.buttons["home_search_bar"]
        XCTAssertTrue(homeSearchBar.exists, "Home search bar should be visible")
        attachScreenshot(name: "02-home-screen")

        let homeFoxtailCard = app.descendants(matching: .any)["product_card_organic-foxtail-millet"]
        let homeDealCard = app.descendants(matching: .any)["product_card_cold-pressed-sesame-oil"]
        XCTAssertTrue(homeDealCard.waitForExistence(timeout: 6), "Today's Deals product image should render on Home")
        XCTAssertTrue(homeFoxtailCard.waitForExistence(timeout: 6), "Organic Foxtail Millet product image should render on Home")

        // 4. Search screen
        homeSearchBar.tap()
        let searchField = app.textFields["search_query_field"]
        XCTAssertTrue(searchField.waitForExistence(timeout: 6), "Search screen query field should open")
        let ragiChip = app.buttons["Ragi"]
        if ragiChip.waitForExistence(timeout: 4) {
            ragiChip.tap()
        }
        XCTAssertTrue(
            app.descendants(matching: .any)["product_card_organic-ragi-whole"].waitForExistence(timeout: 6),
            "Search results for Ragi should display Organic Ragi"
        )
        attachScreenshot(name: "04-search-screen")

        // 5. Categories screen
        let categoriesTab = app.tabBars.buttons["Categories"]
        XCTAssertTrue(categoriesTab.waitForExistence(timeout: 6), "Categories tab should exist")
        categoriesTab.tap()

        let milletsCategoryCard = app.buttons["category_card_organic-millets-grains"]
        XCTAssertTrue(milletsCategoryCard.waitForExistence(timeout: 6), "Categories grid should display Millets & Grains")
        attachScreenshot(name: "03-categories-screen")

        // 6. Product listing screen
        milletsCategoryCard.tap()
        let countLabel = app.staticTexts["product_list_count"]
        XCTAssertTrue(countLabel.waitForExistence(timeout: 6), "Product listing screen should open")
        let foxtailListingCard = app.buttons["product_card_organic-foxtail-millet"]
        XCTAssertTrue(foxtailListingCard.waitForExistence(timeout: 6), "Product listing should show top-ranked Organic Foxtail Millet")
        attachScreenshot(name: "05-product-listing")

        // 7. Product details screen
        foxtailListingCard.tap()
        let pdpImage = app.descendants(matching: .any)["pdp_product_image"]
        XCTAssertTrue(pdpImage.waitForExistence(timeout: 6), "Product details image container should be visible")
        XCTAssertGreaterThanOrEqual(pdpImage.frame.height, 220, "Product details image should preserve responsive uncropped height")
        let pdpTitle = app.staticTexts["pdp_product_title"]
        XCTAssertTrue(pdpTitle.waitForExistence(timeout: 6), "Product details screen should open")
        let addToCartButton = app.buttons["pdp_add_to_cart_button"]
        XCTAssertTrue(addToCartButton.waitForExistence(timeout: 6), "Add to Cart button should be visible on PDP")
        attachScreenshot(name: "06-product-details")

        // Add item so Cart screenshot displays active cart contents & totals
        addToCartButton.tap()

        // 8. Cart screen
        let cartTab = app.tabBars.buttons["Cart"]
        XCTAssertTrue(cartTab.waitForExistence(timeout: 6), "Cart tab should exist")
        cartTab.tap()
        let placeOrderButton = app.buttons["cart_place_order_button"]
        XCTAssertTrue(placeOrderButton.waitForExistence(timeout: 6), "Cart screen with Place Order CTA should open")
        attachScreenshot(name: "07-cart-screen")

        // 9. Account screen
        let accountTab = app.tabBars.buttons["Account"]
        XCTAssertTrue(accountTab.waitForExistence(timeout: 6), "Account tab should exist")
        accountTab.tap()
        let profileName = app.staticTexts["account_profile_name"]
        XCTAssertTrue(profileName.waitForExistence(timeout: 6), "Account screen should display guest profile status")
        XCTAssertTrue(app.buttons["account_sign_in_button"].exists, "Sign In CTA should appear for guest user")
        attachScreenshot(name: "08-account-screen")
    }

    @MainActor
    private func attachScreenshot(name: String) {
        let screenshot = XCUIScreen.main.screenshot()
        let attachment = XCTAttachment(screenshot: screenshot)
        attachment.name = name
        attachment.lifetime = .keepAlways
        add(attachment)
    }
}
