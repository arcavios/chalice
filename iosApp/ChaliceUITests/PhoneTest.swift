import XCTest

/// What only a real phone can show: its keyboard, turning the screen, and what is left after closing the app.
/// Every feature is tested in AppTest.kt in the shared module. PhoneTest.kt does the same as this on Android.
/// The app runs in real time here, so nothing may depend on how fast the computer is.
final class PhoneTest: XCTestCase {
    private let robot = PhoneRobot()

    override func setUp() {
        continueAfterFailure = false
    }

    override func tearDown() {
        robot.app.terminate()
    }

    func testTheAppKnowsItsVersion() {
        game {
            $0.openMenu()
            $0.tap("Settings")
            $0.tap("About")
            // Xcode gives these tests the same version as the app.
            $0.sees("Chalice \(Bundle(for: PhoneTest.self).infoDictionary!["CFBundleShortVersionString"]!)")
        }
    }

    func testNamesAreTypedAboveTheKeyboard() {
        game {
            $0.openMenu()
            $0.tap("Edit players")
            $0.tap($0.nameField("Player 1"))
            $0.waitForKeyboard(shown: true)
            $0.seesTopAboveKeyboard("Close players")
            $0.screenshot("Player list", "2 typing")
            $0.replace($0.nameField("Player 1"), with: "Ada")
            $0.sees($0.nameField("Ada"))
            $0.pressDone()
            $0.waitForKeyboard(shown: false)
            $0.tap("Close players")

            // The last of six would be behind the keyboard if the list didn't make room.
            $0.tap("6")
            $0.tap("NEW GAME")
            $0.openMenu()
            $0.tap("Edit players")
            $0.tap($0.nameField("Player 6"))
            $0.seesAboveKeyboard($0.nameField("Player 6"))
            $0.screenshot("Player list", "4 six players")
        }
    }

    func testTheTimersMinutesAreTypedOnTheKeyboard() {
        game {
            $0.openMenu()
            $0.tap("Timer")
            $0.tap("MINUTES")
            $0.seesAboveKeyboard($0.field)
            // Typing replaces the number instead of adding to it.
            $0.app.typeText("90")
            $0.seesTopAboveKeyboard("Close timer")
            $0.screenshot("Timer", "4 typing the minutes")
            $0.pressDone()
            $0.waitForKeyboard(shown: false)
            $0.sees("90")
        }
    }

    func testTheScreenTurnsForPlayersSideBySide() {
        game {
            $0.openMenu()
            $0.tap("Settings")
            $0.tap("Landscape")
            $0.waitForLandscape(true)
            $0.tap("Close settings")
            $0.tap("Edit players")
            $0.tap($0.nameField("Player 2"))
            $0.seesAboveKeyboard($0.nameField("Player 2"))
            $0.screenshot("Side by side", "3 typing a name")
            $0.pressDone()
            $0.waitForKeyboard(shown: false)
            $0.tap("Close players")

            $0.tap("Timer")
            $0.tap("MINUTES")
            $0.seesAboveKeyboard($0.field)
            $0.screenshot("Side by side", "5 typing the minutes")
            $0.pressDone()
            $0.waitForKeyboard(shown: false)
            $0.tap("Close timer")

            $0.tap("Settings")
            $0.tap("Portrait")
            $0.waitForLandscape(false)
        }
    }

    func testAColdStartKeepsTheSettingsAndTheTimer() {
        robot.start()
        robot.tap("40")
        robot.tap("NEW GAME")
        robot.tapPlus(seat: 1)
        robot.sees("41")
        robot.openMenu()
        robot.tap("Timer")
        robot.tap("Start")
        // Starting the timer closes its dialog.
        robot.sees("Game menu")
        robot.restart(saved: ["player_count", "starting_life", "timer_minutes", "timer_ends_at", "timer_paused_at", "timer_expired_at"])
        robot.tap("Timer")
        robot.sees("Pause")
        robot.tap("Reset")
        robot.tap("Close timer")
        robot.tap("Close menu")
        // A fresh game.
        robot.sees(2, of: "40")
    }

    func testTheGameStaysWhileTheAppIsOpen() {
        game {
            $0.tapPlus(seat: 1)
            $0.sees("21")
            $0.leaveAndReturn()
            $0.sees("21")
        }
    }

    func testTheTimersWarningFollowsThePhonesTimeFormat() {
        for (locale, time) in [("en_US", "\\d?\\d:\\d\\d\\s[AP]M"), ("en_GB", "\\d\\d:\\d\\d")] {
            let secondAgo = Int(Date().timeIntervalSince1970 * 1000) - 1000
            robot.start(saved: ["timer_ends_at": "<integer>\(secondAgo)</integer>"], locale: locale)
            // The space before AM or PM can be a narrow one.
            robot.sees(robot.app.staticTexts.matching(NSPredicate(format: "label MATCHES %@", "Timer expired at: " + time)).firstMatch)
            robot.app.terminate()
        }
    }

    /// A two-player game at 20 life, with the menu closed.
    private func game(_ test: (PhoneRobot) -> Void) {
        robot.start()
        robot.tap("Close menu")
        robot.sees(2, of: "20")
        test(robot)
    }
}
