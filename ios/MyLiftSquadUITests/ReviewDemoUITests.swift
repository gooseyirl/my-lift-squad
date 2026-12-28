import XCTest

/**
 * The App Review demo video (Guideline 2.1), recorded by
 * `.github/scripts/record_ios_review_demo.sh`. Only the ReviewDemo scheme
 * runs it.
 *
 * Starts on the Home Screen and taps the app icon, so the video shows the
 * launch. The script's hook sets the MLSDemo default, so the app opens on
 * the made-up demo squads (an in-memory store, no network). Then a squad's
 * lifters and Settings. Keep it between 20 and 35 seconds.
 */
final class ReviewDemoUITests: XCTestCase {
    private let app = XCUIApplication()

    func testReviewDemo() throws {
        let springboard = XCUIApplication(bundleIdentifier: "com.apple.springboard")
        XCUIDevice.shared.press(.home)
        // The script starts recording when this file appears.
        if let ready = ProcessInfo.processInfo.environment["DEMO_READY_FILE"] {
            FileManager.default.createFile(atPath: ready, contents: nil)
        }
        pause(1.5)

        // Launch from the Home Screen.
        let icon = springboard.icons["My Lift Squad"]
        for _ in 0..<5 where !icon.isHittable { springboard.swipeLeft() }
        icon.tap()

        // Squads and favourites.
        let squad = app.staticTexts["Club Squad"]
        XCTAssert(squad.waitForExistence(timeout: 15))
        pause(3.0)

        // A squad's lifters.
        squad.tap()
        pause(3.0)
        app.swipeUp()
        pause(2.0)
        app.navigationBars.buttons.element(boundBy: 0).tap()
        pause(1.5)

        // Settings, from the menu button.
        app.buttons["Menu"].tap()
        pause(1.2)
        app.buttons["Settings"].tap()
        pause(2.5)
        app.swipeUp()
        pause(2.0)
        app.navigationBars.buttons.element(boundBy: 0).tap()
        pause(1.0)
    }

    private func pause(_ s: TimeInterval) { Thread.sleep(forTimeInterval: s) }
}
