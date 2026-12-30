# Chalice

A life tracker for Magic: the Gathering, for Android and iOS. The screens and rules are shared Kotlin in `shared`;
`app` (Android) and `iosApp` (iOS) only host them.

## Tests come with every change

Every feature of the app is tested, and stays that way. In the same commit as a change to the app:

- **New feature:** add tests for it, and a `screenshot(...)` of each new screen or state. Never of an animation: only take
  screenshots of a screen at rest.
- **Changed feature:** update its tests and screenshots to the new behavior.
- **Removed feature:** remove its tests and screenshots.
- **Bug fix:** add a test that fails without the fix.

Don't delete, skip or loosen a test just to make it pass. Run the tests and look at the screenshots before pushing.

| What | Where | Android | iPhone |
| --- | --- | --- | --- |
| Rules, limits and what is saved | `shared/src/commonTest/.../GameStateTest.kt` | `./gradlew :shared:testAndroidHostTest` | `./gradlew :shared:iosSimulatorArm64Test` |
| Every feature, on its screens | `shared/src/commonTest/.../AppTest.kt` | The same command | The same command |
| What only a real phone can show | `PhoneTest.kt` in `app`, `PhoneTest.swift` in `iosApp` | `./gradlew :app:pixel7DebugAndroidTest` | `iosApp/test.sh` |

- **Almost every test belongs in `AppTest.kt`.** It is written once and runs for both phones, in seconds. Its `AppRobot` has
  the steps the tests share, such as opening a menu, holding a button or taking a screenshot.
- **`PhoneTest` is only for the phone itself:** the keyboard, turning the screen, what is really saved, and leaving the app.
  Change the Kotlin and Swift ones together.
- **No test may depend on how fast the computer is.** In `AppTest.kt` the clock only moves when a test says so, with
  `play(...)` or `later(...)`, so test anything with timing there. In `PhoneTest`, wait for something to happen. Never sleep
  for a fixed time, count what happened in a few seconds, or look for something that fades.
- The tests on a phone start it themselves, then put all the screenshots on one page, with the ones from the shared tests if
  those ran first: `build/screenshots-android/index.html` and `build/screenshots-ios/index.html`. Android needs Java 17 and
  the Android SDK. iPhone needs a Mac with Java 17, Xcode and its iOS simulator.
- `./compare-screenshots.sh` fails if only one phone has a screenshot, once all tests have run. A screenshot that belongs to
  one phone only is listed in that script.
- **Pull requests run the shared tests**, and need them to pass: **unit tests android** and **unit tests ios**
  (`unit-tests.yml`). The tests on a phone take longer, so they wait for the merge.
- **After merging**, `build.yml` runs **integration tests android** and **integration tests ios** (`test-android.yml` and
  `test-ios.yml`: the shared tests and the tests on a phone). Each phone's app is only built once its own tests pass, so
  Android never waits for a Mac. Each phone's apps go into one **draft release** for the merge, in whichever order they
  are built: the first drafts it, replacing any older draft, and the other joins it. **compare screenshots** runs once
  both phones' tests pass. A failure there is fixed in a new pull request; a job GitHub cancelled for want of a Mac is
  just run again. `test.yml` runs both phones' tests and compares them, for any branch.
- **Publishing the draft** on GitHub's Releases page makes it the latest release, and `stores.yml` sends the same builds
  to the stores: **publish android** to Google Play's closed testing track (`alpha`), and **publish ios**, which is off until
  the App Store is set up. The `PLAY_TRACK` repository variable picks another track. It signs in to Google without a key, which
  Google only allows from the `release` environment.
  Any of these can also be run by hand for any branch, from GitHub's Actions page.
- **Publishing a release made by hand** on that page, with a new tag such as `v0.0.9`, runs `build.yml` for that tag: it adds
  each phone's apps to the release once its tests pass, then `stores.yml` sends it to the stores.
- **Google Play takes each version code only once.** So the bundle in a release is named after its version and version code,
  such as `chalice-google-play-0.0.5-58.aab`. When uploading it by hand, take it from the newest release, which is a draft
  until it is published: GitHub's **Latest** label is on the one before.
- Every job on GitHub gets Java, Gradle and what they download from `.github/actions/setup`, which keeps the downloads
  between runs. Use it in new jobs too, and leave it out of jobs that don't build anything.
- Pull requests can only use downloads kept by `main`. So after each merge, `downloads.yml` keeps what the tests need, if a
  library or build file changed. `prepareTestsAndroid` and `prepareTestsIos` in Gradle fetch it.

## Names

Anything that exists for both phones ends in `android` or `ios`, on both sides: checks, jobs, downloads and folders, such as
**unit tests android** and **unit tests ios**. `main` requires some checks by name, so renaming one means updating that rule.
