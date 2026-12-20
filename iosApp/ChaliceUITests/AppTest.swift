import XCTest

/// Every feature of the app, used on an iPhone. The tests also take the screenshots for the gallery.
/// They match AppTest.kt, which does the same on Android, so a change to one usually belongs in both.
/// The real app runs in real time, so nothing here may depend on how fast the computer is. Whatever does, such as how fast a
/// held button steps or when something fades, is in TimingTest.kt, which controls the clock.
final class AppTest: XCTestCase {
    private let robot = AppRobot()

    override func setUp() {
        continueAfterFailure = false
    }

    override func tearDown() {
        robot.app.terminate()
    }

    // Life totals

    func testTappingChangesLifeByOne() {
        game(highlightsStay: true) {
            $0.tap($0.lifeHint("+", seat: 1))
            $0.sees("21")
            $0.sees("+1")
            $0.screenshot("Board", "1 after gaining life")
            for _ in 1...2 { $0.tap($0.lifeHint("−", seat: 0)) }
            $0.sees("18")
        }
    }

    func testPlayersCanCarryOnBelowZeroLife() {
        game(highlightsStay: true) { robot in
            let plus = robot.spot(robot.lifeHint("+", seat: 1))
            robot.hold(robot.lifeHint("−", seat: 1)) { robot.life(seat: 1) < 0 }
            let life = robot.life(seat: 1)
            // The hints both stay.
            robot.sees(2, of: robot.texts("−"))
            robot.screenshot("Board", "2 below zero life")
            plus.tap()
            robot.sees(life == -1 ? "0" : "−\(-life - 1)")
        }
    }

    // A player's panel

    func testSwipingDownOpensTheCounters() {
        game {
            $0.sees("PLAYER 2")
            $0.swipeDown(from: $0.spot($0.topToBottom($0.texts("20"))[1]), untilSeeing: $0.button("Change color"))
        }
    }

    func testCountersShowAsBadges() {
        game {
            $0.openCounters("Player 2")
            $0.sees("Poison")
            // Poison, energy, experience, commander tax, then commander damage from player 1.
            for row in 0...4 { $0.tap($0.counterButton("+", row: row)) }
            $0.tap($0.counterButton("+", row: 1))
            $0.tap("City's Blessing")
            $0.screenshot("Player panel", "1 counters")
            $0.tap("Close")
            for badge in ["POISON  1", "ENERGY  2", "EXP  1", "TAX  1", "CMDR  1", "BLESSING"] { $0.sees(badge) }
            // Commander damage is life loss too.
            $0.sees("19")
            $0.screenshot("Player panel", "2 badges")
        }
    }

    func testTheMonarchPassesToAnotherPlayer() {
        game {
            $0.openCounters("Player 2")
            $0.tap("Monarch")
            $0.tap("Close")
            $0.sees("MONARCH")
            XCTAssert(isOnBottomPanel("MONARCH"), "player 2 has it")
            $0.tap("MONARCH")
            $0.sees("PASS THE MONARCH TO")
            $0.screenshot("Player panel", "3 pass the monarch")
            $0.tap("Player 1")
            $0.sees(0, of: $0.texts("PASS THE MONARCH TO"))
            $0.sees("MONARCH")
            XCTAssertFalse(isOnBottomPanel("MONARCH"), "player 1 has it")
            $0.tap("MONARCH")
            $0.tap("Nobody")
            $0.sees(0, of: $0.texts("MONARCH"))
        }
    }

    func testTheInitiativeShowsAsABadge() {
        game {
            $0.openCounters("Player 1")
            $0.tap("Initiative")
            $0.tap("Close")
            $0.sees("INITIATIVE")
        }
    }

    func testColorsOpenFacingTheirPlayer() {
        game {
            $0.openColors("Player 1")
            $0.openColors("Player 2")
            $0.sees(2, of: $0.buttons("Emerald"))
            let emerald = $0.topToBottom($0.buttons("Emerald")).map(\.frame)
            let amethyst = $0.topToBottom($0.buttons("Amethyst")).map(\.frame)
            // Each picker is in its own half of the screen, and reads left to right for the player sitting there.
            XCTAssertLessThan(emerald[0].maxY, emerald[1].minY)
            XCTAssertGreaterThan(emerald[0].minX, amethyst[0].minX, "upside down for the top player")
            XCTAssertLessThan(emerald[1].minX, amethyst[1].minX, "upright for the bottom player")
            $0.screenshot("Player panel", "4 colors")
        }
    }

    func testPickingAColorClosesThePicker() {
        game {
            $0.openColors("Player 1")
            $0.tap("Jade")
            $0.sees(2, of: $0.texts("20"))
            $0.screenshot("Player panel", "5 after picking jade")
            $0.openColors("Player 1")
            $0.sees($0.button("Jade, selected"))
            $0.tap("Close")
            $0.sees(2, of: $0.texts("20"))
        }
    }

    // The main menu

    func testTheMenuOpensWithTheApp() {
        robot.start()
        robot.sees("NEW GAME")
        robot.screenshot("Menu", "1 main menu")
        robot.tap("Close menu")
        robot.sees(0, of: robot.texts("NEW GAME"))
        robot.openMenu()
        robot.sees("NEW GAME")
    }

    func testNewGamesTakeTheChosenPlayersAndLife() {
        robot.start()
        for players in 3...6 {
            let life = players % 2 == 0 ? 40 : 30
            robot.newGame(players: players, life: life)
            robot.sees(players, of: robot.texts("\(life)"))
            robot.openColors("Player 1")
            robot.openColors("Player \(players)")
            robot.screenshot("Player counts", "\(players) players")
            robot.openMenu()
        }
    }

    func testANewGameStopsAPick() {
        game(highlightsStay: true) {
            $0.openMenu()
            $0.tap("player")
            $0.sees($0.picked)
            $0.openMenu()
            $0.newGame()
            $0.sees(2, of: $0.texts("20"))
            $0.seesNo($0.picked)
        }
    }

    func testARandomPlayerIsPicked() {
        game(highlightsStay: true) {
            $0.openMenu()
            $0.tap("player")
            $0.sees($0.picked)
            $0.screenshot("Board", "3 random player")
        }
    }

    func testDiceAndCoinsGiveResults() {
        game {
            $0.openMenu()
            $0.tap("d6")
            for _ in 1...5 {
                assertRolled("D6", "[1-6]")
                $0.tap("Roll Again")
            }
            $0.screenshot("Menu", "2 die roll")
            $0.tap("Close")

            $0.tap("dN")
            $0.replace($0.field, with: "1")
            XCTAssertFalse($0.button("Roll").isEnabled)
            $0.replace($0.field, with: "20")
            $0.screenshot("Menu", "3 die size")
            $0.tap("Roll")
            assertRolled("D20", "[1-9]|1\\d|20")
            $0.tap("Roll Again")
            $0.sees("DIE SIZE")
            $0.tap("Cancel")

            $0.tap("coin")
            assertRolled("COIN", "heads|tails")
            $0.tap("Flip Again")
            assertRolled("COIN", "heads|tails")
        }
    }

    func testHistoryListsWhatHappened() {
        game {
            $0.openHistory()
            $0.sees("Nothing has happened yet this game.")
            $0.tap("Close")
            $0.tap($0.lifeHint("+", seat: 1))
            $0.openHistory()
            $0.sees("Life")
            $0.sees("→ 21")
            $0.screenshot("Menu", "4 history")
        }
    }

    func testManaAndStormAreCounted() {
        game { robot in
            robot.openMana()
            for _ in 1...3 { robot.tap("Add one White") }
            robot.tap("Remove one White")
            robot.sees("2")
            let twoDigits = robot.texts(matching: "\\d\\d").firstMatch
            robot.hold(robot.button("Add one Storm")) { twoDigits.exists }
            let storm = robot.number(twoDigits)
            robot.screenshot("Menu", "5 mana")
            robot.tap("Close mana")
            robot.openMana()
            robot.sees("\(storm)")
            robot.tap("Reset")
            // Five colors, colorless and storm.
            robot.sees(7, of: robot.texts("0"))
        }
    }

    // The timer

    func testTheTimerStartsPausesAndResets() {
        game { robot in
            robot.openTimer()
            robot.sees("50")
            robot.tap("Add one minute")
            robot.sees("51")
            let twoDigits = robot.texts(matching: "\\d\\d").firstMatch
            robot.hold(robot.button("Remove one minute")) { robot.number(twoDigits) < 50 }
            let minutes = robot.number(twoDigits)
            robot.screenshot("Timer", "1 setting the minutes")
            robot.tap("Start")
            robot.sees(1, of: robot.texts(matching: "\\d\\d:\\d\\d"))
            robot.tap("Pause")
            robot.sees(robot.button("Resume"))
            robot.screenshot("Timer", "2 paused")
            robot.tap("Resume")
            robot.sees(robot.button("Pause"))
            robot.tap("Reset")
            robot.sees("\(minutes)")
        }
    }

    func testTheTimersMinutesCanBeTyped() {
        game { robot in
            robot.openTimer()
            func type(_ minutes: String) {
                // The middle neither adds nor removes a minute.
                robot.tap(robot.text("MINUTES"))
                robot.waitForKeyboard(shown: true)
                robot.app.typeText(minutes)
            }
            robot.tap(robot.text("MINUTES"))
            robot.seesAboveKeyboard(robot.field)
            XCTAssertEqual(robot.field.value as? String, "50")
            // Typing replaces the number instead of adding to it.
            robot.app.typeText("90")
            robot.screenshot("Timer", "4 typing the minutes")
            robot.pressDone()
            robot.waitForKeyboard(shown: false)
            robot.sees("90")

            // A blank one isn't kept, and a long one is cut to the most the timer can do.
            type(XCUIKeyboardKey.delete.rawValue)
            robot.pressDone()
            robot.sees("90")
            type("999")
            robot.tap("Remove one minute")
            robot.sees("239")
            type("5")
            robot.tap("Start")
            robot.waitForKeyboard(shown: false)
            robot.sees(1, of: robot.texts(matching: "[0-5]:\\d\\d"))
        }
    }

    func testTheTimersMinutesCanBeTypedSideBySide() {
        robot.start(saved: ["orientation": "Landscape"])
        robot.waitForLandscape()
        robot.tap("Timer")
        robot.tap(robot.text("MINUTES"))
        robot.seesAboveKeyboard(robot.field)
        robot.screenshot("Side by side", "5 typing the minutes")
    }

    func testTheTimerWarnsWhenItRunsOut() {
        startWithExpiredTimer(locale: "en_US")
        // The space before AM or PM can be a narrow one.
        robot.sees(1, of: robot.texts(matching: "Timer expired at: \\d?\\d:\\d\\d\\s[AP]M"))
        robot.screenshot("Timer", "3 expired")
        robot.tap("OK")
        robot.sees("NEW GAME")
    }

    func testTheTimersWarningFollowsThePhonesTimeFormat() {
        startWithExpiredTimer(locale: "en_GB")
        robot.sees(1, of: robot.texts(matching: "Timer expired at: \\d\\d:\\d\\d"))
    }

    // The player list

    func testNamesAreTypedInThePlayerList() {
        game {
            $0.openPlayerList()
            $0.screenshot("Player list", "1 two players")
            $0.tap($0.nameField("Player 1"))
            $0.waitForKeyboard(shown: true)
            $0.screenshot("Player list", "2 typing")
            $0.replace($0.nameField("Player 1"), with: "Ada")
            $0.pressDone()
            $0.waitForKeyboard(shown: false)
            $0.sees($0.nameField("Ada"))

            // A blank name isn't kept, even when deleted letter by letter, and a long one is cut short.
            $0.replace($0.nameField("Player 2"), with: "")
            $0.pressDone()
            $0.sees($0.nameField("Player 2"))
            $0.replace($0.nameField("Player 2"), with: "A name that is far too long")
            $0.sees($0.nameField("A name that is far t"))
            $0.tap("Close players")
            $0.tap("Close menu")
            $0.sees("ADA")
        }
    }

    func testTappingANameInTheCountersOpensThePlayerList() {
        game {
            $0.openCounters("Player 1")
            $0.sees($0.button("Change color"))
            $0.tap("PLAYER 1")
            $0.sees("PLAYERS")
            $0.screenshot("Player list", "5 from the counters")
            $0.replace($0.nameField("Player 1"), with: "Ada")
            $0.tap("Close players")
            // Back to the counters, with the new name.
            $0.sees("ADA")
            $0.sees($0.button("Change color"))
        }
    }

    func testColorsCanBePickedInThePlayerList() {
        game {
            $0.openPlayerList()
            $0.tap("Color of Player 2")
            $0.sees("PLAYER 2'S COLOR")
            $0.screenshot("Player list", "3 colors")
            $0.tap("Amber")
            $0.sees(0, of: $0.texts("PLAYER 2'S COLOR"))
            $0.tap("Color of Player 2")
            $0.sees($0.button("Amber, selected"))
        }
    }

    func testThePlayerListShowsEveryoneInTheGame() {
        robot.start()
        robot.newGame(players: 6)
        robot.openPlayerList()
        robot.sees(6, of: robot.app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Color of'")))
        robot.tap(robot.nameField("Player 6"))
        robot.seesAboveKeyboard(robot.nameField("Player 6"))
        robot.screenshot("Player list", "4 six players")
    }

    // Settings

    func testTwoPlayersCanSitSideBySide() {
        game {
            $0.openSettings()
            $0.tap("Landscape")
            $0.waitForLandscape()
            $0.screenshot("Side by side", "1 settings")
            $0.tap("Close settings")
            $0.screenshot("Side by side", "2 main menu")
            $0.tap("Edit players")
            $0.tap($0.nameField("Player 2"))
            $0.seesAboveKeyboard($0.nameField("Player 2"))
            $0.screenshot("Side by side", "3 typing a name")
            $0.pressDone()
            $0.waitForKeyboard(shown: false)
            $0.tap("Close players")
            $0.tap("Close menu")
            $0.openColors("Player 1")
            $0.openColors("Player 2")
            $0.screenshot("Side by side", "4 colors")
            // The screen turns back too.
            $0.openSettings()
            $0.tap("Portrait")
            $0.waitForLandscape(false)
        }
    }

    func testLifeCanBeTappedLeftAndRight() {
        game {
            $0.openSettings()
            // iOS adds the symbols on the button to its name.
            $0.tap("Landscape taps, −, +")
            $0.tap("Close settings")
            $0.tap("Close menu")
            $0.sees(2, of: $0.texts("20"))
            $0.screenshot("Board", "4 left and right taps")
            XCTAssertLessThan($0.lifeHint("−", seat: 1).frame.maxX, $0.lifeHint("+", seat: 1).frame.minX)
            $0.tap($0.lifeHint("+", seat: 1))
            $0.sees("21")
        }
    }

    func testOrientationIsOnlyForTwoPlayers() {
        robot.start()
        robot.newGame(players: 3)
        robot.openSettings()
        robot.sees("Only for 2-player games.")
    }

    func testAboutShowsTheVersionAndPolicy() {
        game {
            $0.openSettings()
            $0.tap("About")
            $0.sees(1, of: $0.texts(matching: "Chalice \\d+\\.\\d+\\.\\d+"))
            $0.sees($0.button("Privacy Policy"))
            $0.sees(1, of: $0.app.staticTexts.matching(NSPredicate(format: "label CONTAINS 'unofficial Fan Content'")))
            $0.screenshot("Menu", "6 about")
        }
    }

    // Saving

    func testAColdStartIsAFreshGameWithTheSameSettings() {
        robot.start()
        robot.newGame(life: 40)
        robot.tap(robot.lifeHint("+", seat: 1))
        robot.sees("41")
        robot.openColors("Player 1")
        robot.tap("Garnet")
        robot.restart(saved: ["player_count", "starting_life"])
        robot.tap("Close menu")
        robot.sees(2, of: robot.texts("40"))
        robot.openColors("Player 1")
        robot.sees(robot.button("Sapphire, selected"))
    }

    func testTheTimerKeepsRunningWhileTheAppIsClosed() {
        game {
            $0.openTimer()
            $0.tap("Start")
            $0.sees($0.button("Pause"))
            $0.restart(saved: ["timer_minutes", "timer_ends_at", "timer_paused_at", "timer_expired_at"])
            $0.tap("Timer")
            $0.sees($0.button("Pause"))
            $0.sees(1, of: $0.texts(matching: "4\\d:\\d\\d"))
            $0.tap("Reset")
        }
    }

    func testTheGameStaysWhileTheAppIsOpen() {
        game {
            $0.tap($0.lifeHint("+", seat: 1))
            $0.openCounters("Player 1")
            $0.sees($0.button("Change color"))
            $0.tap("PLAYER 1")
            $0.replace($0.nameField("Player 1"), with: "Ada")
            $0.tap("Close players")
            $0.tap("Change color")
            $0.tap("Garnet")
            $0.leaveAndReturn()
            $0.sees("21")
            $0.openColors("Ada")
            $0.sees($0.button("Garnet, selected"))
            $0.openMenu()
            $0.newGame()
            $0.sees("ADA")
        }
    }

    /// A two-player game at 20 life, with the menu closed.
    private func game(highlightsStay: Bool = false, _ test: (AppRobot) -> Void) {
        robot.start(saved: highlightsStay ? ["highlights_stay": "YES"] : [:])
        robot.tap("Close menu")
        robot.sees(2, of: robot.texts("20"))
        test(robot)
    }

    private func startWithExpiredTimer(locale: String) {
        let secondAgo = Int(Date().timeIntervalSince1970 * 1000) - 1000
        robot.start(saved: ["timer_ends_at": "<integer>\(secondAgo)</integer>"], locale: locale)
    }

    private func isOnBottomPanel(_ text: String) -> Bool {
        robot.text(text).frame.minY > robot.button("Game menu").frame.midY
    }

    private func assertRolled(_ title: String, _ result: String, file: StaticString = #filePath, line: UInt = #line) {
        robot.sees(title, file: file, line: line)
        robot.sees(1, of: robot.texts(matching: result), file: file, line: line)
    }
}
