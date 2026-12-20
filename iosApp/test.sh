#!/bin/bash
# Uses every feature of the app on a virtual iPhone, then puts the screenshots on one page:
# build/screenshots-ios/index.html. Needs Xcode with its iOS simulator, and Java 17.
# To run one test: iosApp/test.sh -only-testing:ChaliceUITests/AppTest/testTheMenuOpensWithTheApp
# To run a part of them, such as the first half: PART=1/2 iosApp/test.sh
set -euo pipefail
cd "$(dirname "$0")/.."

phone="Chalice tests"
output="$PWD/build/ios-tests"
rm -rf "$output/screenshots" "$output/results.xcresult"
mkdir -p "$output/screenshots"

expected=0
if [ -n "${PART:-}" ]; then
  # Every test in every file takes a turn, so that new ones are always in one of the parts.
  tests=$(awk -v part="${PART%/*}" -v parts="${PART#*/}" '
    /class [A-Za-z0-9_]+ *: *XCTestCase/ { sub(/.*class /, ""); sub(/ *:.*/, ""); class = $0 }
    /func test[A-Za-z0-9_]*\(/ { sub(/.*func /, ""); sub(/\(.*/, ""); if (++n % parts == part % parts) print class "/" $0 }
  ' iosApp/ChaliceUITests/*.swift)
  for test in $tests; do
    set -- "$@" "-only-testing:ChaliceUITests/$test"
    expected=$((expected + 1))
  done
fi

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
# Otherwise a tip about typing covers the keyboard the first time it opens.
xcrun simctl spawn "$phone" defaults write com.apple.keyboard.preferences DidShowContinuousPathIntroduction -bool true

status=0
# xcodebuild passes TEST_RUNNER_ variables on to the tests, without the prefix.
export TEST_RUNNER_SCREENSHOTS_DIR="$output/screenshots"
xcode test-without-building -resultBundlePath "$output/results.xcresult" "$@" || status=$?
summary=$(xcrun xcresulttool get test-results summary --path "$output/results.xcresult" --compact || true)
echo "$summary"
ran=$(echo "$summary" | grep -oE '"totalTestCount" ?: ?[0-9]+' | grep -oE '[0-9]+$' || true)
if [ "$expected" -gt 0 ] && [ "${ran:-0}" -ne "$expected" ]; then
  echo "error: ${ran:-0} of $expected tests ran. Is every file in ChaliceUITests part of the Xcode project?"
  status=1
fi
./screenshots-page.sh ios "$output/screenshots"
exit $status
