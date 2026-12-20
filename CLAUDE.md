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
| The same rules on a virtual iPhone | The same file | `./gradlew :shared:iosSimulatorArm64Test` |
| Every screen, used on a virtual Android phone | `app/src/androidTest/.../AppTest.kt` | `./gradlew :app:pixel7DebugAndroidTest` |
| Every screen, used on a virtual iPhone | `iosApp/ChaliceUITests/AppTest.swift` | `iosApp/test.sh` |

- **Both phones have the same screen tests and screenshots**, so change `AppTest.kt` and `AppTest.swift` together. Each has
  an `AppRobot` with the steps its tests share, such as opening a menu, holding a button or taking a screenshot.
- `./compare-screenshots.sh` fails if only one phone has a screenshot, once both phones' tests have run. The
  **compare screenshots** check runs it too. A screenshot that belongs to one phone only is listed in that script.
- The Android tests run on the app's own clock, so wait with `compose.mainClock.advanceTimeBy(...)`, not by sleeping. The
  iPhone tests run in real time, so wait with the robot's `sees(...)`, and allow a range for anything that is held.
- The screen tests start their phone themselves, then put the screenshots on one page:
  `build/screenshots-android/index.html` and `build/screenshots-ios/index.html`. Android needs Java 17 and the Android
  SDK. iPhone needs a Mac with Java 17, Xcode and its iOS simulator.
- **Pull requests only run the unit tests** (`unit-tests.yml`: **unit tests android** and **unit tests ios**). Nothing there
  builds the apps or opens a screen, so run both phones' screen tests yourself before pushing a change to the app.
- **After merging**, `build.yml` builds both apps and runs `test.yml`: every screen test, then **compare screenshots**. The
  release is only published if all of it passes. Both can also be run by hand for any branch, from GitHub's Actions page.
- `test.yml` offers the same pages of screenshots as **screenshots-android** and **screenshots-ios**. It splits the screen
  tests over several computers, so each test has to work without the others.
- Every job on GitHub gets Java, Gradle and what they download from `.github/actions/setup`, which keeps the downloads
  between runs. Use it in new jobs too, and leave it out of jobs that don't build anything.

## Names

Anything that exists for both phones ends in `android` or `ios`, on both sides: checks, jobs, downloads and folders, such as
**unit tests android** and **unit tests ios**. `main` requires some checks by name, so renaming one means updating that rule.
