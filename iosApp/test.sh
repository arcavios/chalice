#!/bin/bash
# Tests on a virtual iPhone what only a phone can show, then puts the screenshots on one page, with the shared tests' ones:
# build/screenshots-ios/index.html. Needs Xcode with its iOS simulator, and Java 17.
# To run one test: iosApp/test.sh -only-testing:ChaliceUITests/PhoneTest/testTheAppKnowsItsVersion
set -euo pipefail
cd "$(dirname "$0")/.."

phone="Chalice tests"
output="$PWD/build/ios-tests"
rm -rf "$output/screenshots" "$output/results.xcresult"
mkdir -p "$output/screenshots"

# Leaves out a message Xcode repeats for every test, only because no debugger is attached.
xcode() {
  xcodebuild "$@" -quiet \
    -project iosApp/iosApp.xcodeproj \
    -scheme Chalice \
    -destination "platform=iOS Simulator,name=$phone" \
    -derivedDataPath "$output" 2>&1 | { grep -v IDELaunchParametersSnapshot || true; }
}

# A phone of its own, so the tests leave the others alone.
xcrun simctl list devices available | grep "^ *$phone (" > /dev/null || xcrun simctl create "$phone" "iPhone 17"
trap 'xcrun simctl shutdown "$phone" 2>/dev/null || true' EXIT
xcode build-for-testing
# Not during the build: GitHub's Macs are too small for both, which made the build four times slower.
xcrun simctl bootstatus "$phone" -b > /dev/null
# A phone that has just started stays busy for a while, and on a slow computer that loses taps. Waits until it is quiet, but
# not forever.
busy() { ps -Ao %cpu=,command= | awk '/CoreSimulator.*RuntimeRoot/ { sum += $1 } END { print int(sum) }'; }
SECONDS=0
while [ "$(busy)" -gt 20 ] && [ $SECONDS -lt 300 ]; do sleep 2; done
echo "The phone was quiet after $SECONDS seconds, using $(busy)% of a processor."
# Otherwise a tip about typing covers the keyboard the first time it opens.
xcrun simctl spawn "$phone" defaults write com.apple.keyboard.preferences DidShowContinuousPathIntroduction -bool true

status=0
# xcodebuild passes TEST_RUNNER_ variables on to the tests, without the prefix.
export TEST_RUNNER_SCREENSHOTS_DIR="$output/screenshots"
xcode test-without-building -resultBundlePath "$output/results.xcresult" "$@" || status=$?
xcrun xcresulttool get test-results summary --path "$output/results.xcresult" --compact || true
./screenshots-page.sh ios shared/build/screenshots/ios "$output/screenshots"
exit $status
