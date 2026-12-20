import XCTest

/// Uses the app like a player would, and takes screenshots of the whole phone, keyboard included.
final class AppRobot {
    let app = XCUIApplication()

    /// Only reached when something is wrong, so it is long enough for the slowest computer.
    private static let timeout: TimeInterval = 90

    /// What the app finds saved when it was just installed. The keys are the ones in GameState.
    private static let newlyInstalled = [
        "player_count": "<integer>2</integer>",
        "starting_life": "<integer>20</integer>",
        "orientation": "Portrait",
        "tap_orientation": "Portrait",
        "timer_minutes": "<integer>50</integer>",
        "timer_ends_at": "<integer>-1</integer>",
        "timer_paused_at": "<integer>-1</integer>",
        "timer_expired_at": "<integer>-1</integer>",
    ]

    /// Opens the app as if newly installed, with anything `saved` already in place. With `highlights_stay`, a recent life
    /// change or a picked player doesn't fade, so that a slow computer can't miss it.
    func start(saved: [String: String] = [:], locale: String = "en_US") {
        launch(Self.newlyInstalled.merging(saved) { $1 }, locale: locale)
    }

    /// Closes the app and opens it again, as a cold start. Only the `saved` settings are the ones it really saved, as
    /// earlier tests may have left others behind.
    func restart(saved: [String]) {
        app.terminate()
        launch(Self.newlyInstalled.filter { !saved.contains($0.key) }, locale: "en_US")
    }

    /// iOS lets launch arguments stand in for saved settings, without changing them.
    private func launch(_ settings: [String: String], locale: String) {
        app.launchArguments = ["-AppleLocale", locale, "-AppleLanguages", "(en)"] + settings.flatMap { ["-\($0.key)", $0.value] }
        app.launch()
    }

    /// Switches to the home screen and back.
    func leaveAndReturn() {
        XCUIDevice.shared.press(.home)
        XCTAssert(app.wait(for: .runningBackground, timeout: Self.timeout) || app.state == .runningBackgroundSuspended, "left the app")
        app.activate()
        XCTAssert(app.wait(for: .runningForeground, timeout: Self.timeout), "back in the app")
        // iOS ignores taps while the app is still zooming open.
        _ = stillPicture()
    }

    // Steps

    /// Starts a game from the open menu.
    func newGame(players: Int = 2, life: Int = 20) {
        tap("\(players)")
        tap("\(life)")
        tap("NEW GAME")
    }

    func openMenu() { tap("Game menu") }
    func openSettings() { openFromMenu("Settings") }
    func openPlayerList() { openFromMenu("Edit players") }
    func openHistory() { openFromMenu("History") }
    func openMana() { openFromMenu("Mana") }
    func openTimer() { openFromMenu("Timer") }

    private func openFromMenu(_ button: String) {
        openMenu()
        tap(button)
    }

    /// Opens a player's counters from the badge with their name.
    func openCounters(_ name: String) { tap(name.uppercased()) }

    /// Opens the colors inside a player's own panel.
    func openColors(_ name: String) {
        openCounters(name)
        // The button of a panel opened earlier is gone once that panel shows its colors.
        tap("Change color")
    }

    /// Taps the button with this label, or text that isn't a button of its own.
    func tap(_ label: String, file: StaticString = #filePath, line: UInt = #line) {
        waitFor("\(label) to tap", file: file, line: line) { button(label).exists || text(label).exists }
        waitUntilStill()
        middle(button(label).exists ? button(label) : text(label)).tap()
    }

    func tap(_ element: XCUIElement, file: StaticString = #filePath, line: UInt = #line) {
        waitFor("\(element) to tap", file: file, line: line) { element.exists }
        waitUntilStill()
        middle(element).tap()
    }

    /// Holds a button until something is `done`. A slow computer steps less often in the same time, so it holds again.
    func hold(_ element: XCUIElement, file: StaticString = #filePath, line: UInt = #line, until done: () -> Bool) {
        sees(element, file: file, line: line)
        let spot = spot(element)
        for _ in 1...30 {
            waitUntilStill()
            spot.press(forDuration: 2)
            waitUntilStill()
            if done() { return }
        }
        XCTFail("holding \(element) wasn't enough", file: file, line: line)
    }

    /// Swipes again if the computer was so slow that the app took the swipe for a hold.
    func swipeDown(from spot: XCUICoordinate, untilSeeing element: XCUIElement, file: StaticString = #filePath, line: UInt = #line) {
        for _ in 1...5 {
            spot.press(forDuration: 0.05, thenDragTo: spot.withOffset(CGVector(dx: 0, dy: 180)), withVelocity: .fast, thenHoldForDuration: 0)
            waitUntilStill()
            if element.exists { return }
        }
        XCTFail("swiping never showed \(element)", file: file, line: line)
    }

    /// Where an element is now, which can still be tapped once the element is gone.
    func spot(_ element: XCUIElement) -> XCUICoordinate {
        let frame = element.frame
        return app.coordinate(withNormalizedOffset: .zero).withOffset(CGVector(dx: frame.midX, dy: frame.midY))
    }

    /// Replaces what is in a field, by typing on the phone's keyboard.
    func replace(_ field: XCUIElement, with text: String) {
        let old = field.value as? String ?? ""
        // At the end of the field, so the cursor goes behind the text.
        field.coordinate(withNormalizedOffset: CGVector(dx: 0.95, dy: 0.5)).tap()
        sees(app.textViews.matching(NSPredicate(format: "hasKeyboardFocus == true AND value == %@", old)).firstMatch)
        waitForKeyboard(shown: true)
        waitUntilStill()
        app.typeText(String(repeating: XCUIKeyboardKey.delete.rawValue, count: old.count) + text)
    }

    /// Presses the keyboard's Done key.
    func pressDone() { app.typeText("\n") }

    private func middle(_ element: XCUIElement) -> XCUICoordinate {
        element.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5))
    }

    // What is on screen. Only the window on top counts: iOS hides anything behind it from the tests.

    func texts(_ label: String) -> XCUIElementQuery { app.staticTexts.matching(NSPredicate(format: "label == %@", label)) }
    func texts(matching pattern: String) -> XCUIElementQuery { app.staticTexts.matching(NSPredicate(format: "label MATCHES %@", pattern)) }
    func text(_ label: String) -> XCUIElement { texts(label).firstMatch }
    func button(_ label: String) -> XCUIElement { buttons(label).firstMatch }
    func buttons(_ label: String) -> XCUIElementQuery { app.buttons.matching(NSPredicate(format: "label == %@", label)) }

    /// The only text field on screen.
    var field: XCUIElement { app.textViews.firstMatch }
    func nameField(_ name: String) -> XCUIElement { app.textViews.matching(NSPredicate(format: "value == %@", name)).firstMatch }

    /// The panel of the randomly picked player, which has an outline.
    var picked: XCUIElement { app.descendants(matching: .any).matching(NSPredicate(format: "value == 'Picked'")).firstMatch }

    /// The "+" or "−" beside a player's life total, which sits on the spot to tap. For two players.
    func lifeHint(_ symbol: String, seat: Int) -> XCUIElement { topToBottom(texts(symbol))[seat] }

    /// A player's life total, which is much bigger than any other number. For two players.
    func life(seat: Int) -> Int {
        let totals = topToBottom(texts(matching: "−?\\d+")).filter { $0.frame.height > 60 }
        XCTAssertEqual(totals.count, 2, "life totals on screen")
        return number(totals[seat])
    }

    /// A "+" or "−" button in an open counters sheet, counted from the top.
    func counterButton(_ symbol: String, row: Int) -> XCUIElement { topToBottom(buttons(symbol))[row] }

    func topToBottom(_ query: XCUIElementQuery) -> [XCUIElement] {
        sees(query.firstMatch)
        return query.allElementsBoundByIndex.map { ($0, $0.frame.minY) }.sorted { $0.1 < $1.1 }.map(\.0)
    }

    /// Reads a number written with a true minus sign.
    func number(_ element: XCUIElement) -> Int { Int(element.label.replacingOccurrences(of: "−", with: "-"))! }

    // Checks. They wait for the app to get there, as it runs in real time.

    func sees(_ label: String, file: StaticString = #filePath, line: UInt = #line) {
        // iOS counts a name badge as a button without text.
        waitFor(label, file: file, line: line) { text(label).exists || button(label).exists }
    }

    func sees(_ element: XCUIElement, file: StaticString = #filePath, line: UInt = #line) {
        waitFor("\(element)", file: file, line: line) { element.exists }
    }

    func seesNo(_ element: XCUIElement, file: StaticString = #filePath, line: UInt = #line) {
        waitFor("no \(element)", file: file, line: line) { !element.exists }
    }

    func sees(_ count: Int, of query: XCUIElementQuery, file: StaticString = #filePath, line: UInt = #line) {
        waitFor("\(count) of \(query), not \(query.count)", file: file, line: line) { query.count == count }
    }

    func waitForKeyboard(shown: Bool, file: StaticString = #filePath, line: UInt = #line) {
        waitFor("keyboard shown: \(shown)", file: file, line: line) { app.keyboards.firstMatch.exists == shown }
    }

    /// Checks that a field can be seen while typing in it.
    func seesAboveKeyboard(_ field: XCUIElement, file: StaticString = #filePath, line: UInt = #line) {
        waitForKeyboard(shown: true, file: file, line: line)
        waitFor("the field above the keyboard", file: file, line: line) {
            field.exists && field.frame.minY >= 0 && field.frame.maxY <= app.keyboards.firstMatch.frame.minY
        }
    }

    func waitForLandscape(_ landscape: Bool = true, file: StaticString = #filePath, line: UInt = #line) {
        waitFor("landscape: \(landscape)", file: file, line: line) { isLandscape == landscape }
    }

    private var isLandscape: Bool { app.windows.firstMatch.frame.width > app.windows.firstMatch.frame.height }

    private func waitFor(_ what: @autoclosure () -> String, file: StaticString, line: UInt, _ condition: () -> Bool) {
        let end = Date().addingTimeInterval(Self.timeout)
        while !condition() {
            // XCTest's own waits only look once a second, which made the tests several times slower.
            Thread.sleep(forTimeInterval: 0.05)
            guard Date() > end else { continue }
            let elements = (app.buttons.allElementsBoundByIndex + app.staticTexts.allElementsBoundByIndex).map(\.label)
                + app.textViews.allElementsBoundByIndex.map { "field: \($0.value ?? "")" }
            return XCTFail("timed out waiting for \(what()). On screen: \(elements)", file: file, line: line)
        }
    }

    /// Waits for anything sliding or fading to finish, as a tap would miss it.
    private func waitUntilStill() {
        var last = layout()
        for _ in 0..<40 {
            Thread.sleep(forTimeInterval: 0.05)
            let next = layout()
            if next == last { return }
            last = next
        }
    }

    /// Everything on screen and where it is.
    private func layout() -> [String] {
        func describe(_ element: XCUIElementSnapshot) -> [String] {
            ["\(element.label) \(element.frame)"] + element.children.flatMap(describe)
        }
        return (try? app.snapshot()).map(describe) ?? []
    }

    /// Saves the screen once it has stopped moving. `group` is its heading in the gallery.
    func screenshot(_ group: String, _ title: String) {
        let shot = stillPicture()
        // test.sh says where, on the Mac. Without it, as when run from Xcode, there are no screenshots.
        guard let folder = ProcessInfo.processInfo.environment["SCREENSHOTS_DIR"] else { return }
        let name = "\(group)--\(title).png".replacingOccurrences(of: " ", with: "_")
        do {
            try (isLandscape ? turned(shot) : shot).write(to: URL(fileURLWithPath: folder).appendingPathComponent(name))
        } catch {
            XCTFail("couldn't save \(name): \(error)")
        }
    }

    private func stillPicture() -> Data {
        waitUntilStill()
        var shot = XCUIScreen.main.screenshot().pngRepresentation
        var same = 0
        // A slow computer can take a moment to draw a window that is already open. The app only answers layout() between
        // drawing, so asking it before each picture waits for the app instead of for a fixed time.
        // A blinking cursor never stops, so this doesn't wait forever.
        for _ in 0..<10 where same < 3 {
            _ = layout()
            let next = XCUIScreen.main.screenshot().pngRepresentation
            same = next == shot ? same + 1 : 0
            shot = next
        }
        return shot
    }

    /// The phone's screenshots are always upright, even when the screen is turned.
    private func turned(_ png: Data) -> Data {
        let image = UIImage(cgImage: UIImage(data: png)!.cgImage!, scale: 1, orientation: .left)
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        return UIGraphicsImageRenderer(size: image.size, format: format).pngData { _ in image.draw(at: .zero) }
    }
}
