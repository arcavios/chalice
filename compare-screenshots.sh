#!/bin/bash
# Fails if only one phone has a screenshot, as a feature is then probably missing from the other phone's tests.
# It compares their names, not the pictures. Run both phones' tests first, or pass two other folders.
set -euo pipefail
cd "$(dirname "$0")"

# Screenshots that belong to one phone only, such as "Menu--7_widget.png", one on each line.
exceptions=""

names() {
  ls "$1" | grep '\.png$' | { grep -vxF "${exceptions:-none}" || true; } | sort
}

android=$(names "${1:-build/screenshots-android}")
ios=$(names "${2:-build/screenshots-ios}")
different=$(
  comm -23 <(echo "$android") <(echo "$ios") | sed '/^$/d; s/^/Only on Android: /'
  comm -13 <(echo "$android") <(echo "$ios") | sed '/^$/d; s/^/Only on iPhone: /'
)
if [ -n "$different" ]; then
  echo "$different"
  echo "Add the missing screenshot to the other phone's PhoneTest, or list it as an exception in compare-screenshots.sh."
  exit 1
fi
echo "Both phones have the same $(echo "$android" | wc -l | tr -d ' ') screenshots."
