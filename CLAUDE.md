# Chalice

A life tracker for Magic: the Gathering, for Android and iOS. The screens and rules are shared Kotlin in `shared`;
`app` (Android) and `iosApp` (iOS) only host them.

## Tests come with every change

Every feature of the app is tested, and stays that way. In the same commit as a change to the app:

- **New feature:** add tests for it, and a `screenshot(...)` of each new screen or state.
- **Changed feature:** update its tests and screenshots to the new behavior.
- **Removed feature:** remove its tests and screenshots.
- **Bug fix:** add a test that fails without the fix.

Don't delete, skip or loosen a test just to make it pass. Run the tests and look at the screenshots before pushing.

| What | Where | Run it |
| --- | --- | --- |
| Rules, limits and what is saved | `shared/src/commonTest/.../GameStateTest.kt` | `./gradlew :shared:testAndroidHostTest` |
| Every screen, used on a virtual phone | `app/src/androidTest/.../AppTest.kt` | `./gradlew :app:pixel7DebugAndroidTest` |

- `AppRobot.kt` has the steps the screen tests share, such as opening a menu, holding a button or taking a screenshot.
- The screen tests run on the app's own clock, so wait with `compose.mainClock.advanceTimeBy(...)`, not by sleeping.
- The second command downloads and starts the phone itself, then puts the screenshots on one page:
  `app/build/screenshots/index.html`. It needs Java 17 and the Android SDK.
- `.github/workflows/test.yml` runs them as **unit tests** and **test android** on every new pull request and every push
  to one. Its **screenshots** artifact is the same page.
- iOS is built for every pull request, but not tested.
