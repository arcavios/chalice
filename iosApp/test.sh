#!/bin/sh
# Uses every feature of the app on a virtual iPhone, then puts the screenshots on one page:
# build/screenshots-ios/index.html. Needs Xcode with its iOS simulator, and Java 17.
# To run one test: iosApp/test.sh -only-testing:ChaliceUITests/AppTest/testTheMenuOpensWithTheApp
set -eu
cd "$(dirname "$0")/.."

phone="Chalice tests"
output="$PWD/build/ios-tests"
rm -rf "$output/screenshots" "$output/results.xcresult"
mkdir -p "$output/screenshots"

# A phone of its own, so the tests leave the others alone.
xcrun simctl list devices available | grep -q "^ *$phone (" || xcrun simctl create "$phone" "iPhone 17"
trap 'xcrun simctl shutdown "$phone" 2>/dev/null || true' EXIT
xcrun simctl bootstatus "$phone" -b
# Otherwise a tip about typing covers the keyboard the first time it opens.
xcrun simctl spawn "$phone" defaults write com.apple.keyboard.preferences DidShowContinuousPathIntroduction -bool true

status=0
# xcodebuild passes TEST_RUNNER_ variables on to the tests, without the prefix.
TEST_RUNNER_SCREENSHOTS_DIR="$output/screenshots" xcodebuild test -quiet \
  -project iosApp/iosApp.xcodeproj \
  -scheme Chalice \
  -destination "platform=iOS Simulator,name=$phone" \
  -derivedDataPath "$output" \
  -resultBundlePath "$output/results.xcresult" \
  "$@" || status=$?
xcrun xcresulttool get test-results summary --path "$output/results.xcresult" --compact || true
./gradlew --quiet screenshotsIos
exit $status
