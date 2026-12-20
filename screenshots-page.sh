#!/bin/bash
# Puts the screenshots the tests took on one page: build/screenshots-android/index.html or build/screenshots-ios/index.html.
# The tests on a phone run it themselves: screenshots-page.sh android <folders with the screenshots>
set -euo pipefail
cd "$(dirname "$0")"

case $1 in
  android) heading="Chalice on Android" ;;
  ios) heading="Chalice on iPhone" ;;
  *) echo "Use android or ios"; exit 1 ;;
esac
page="build/screenshots-$1"
mkdir -p "$page"
find "$page" -maxdepth 1 -type f \( -name '*.png' -o -name index.html \) -delete
for folder in "${@:2}"; do
  # The shared tests may not have run yet.
  [ ! -d "$folder" ] || find "$folder" -type f -name '*--*.png' -exec cp {} "$page/" \;
done

{
  echo "<!doctype html><meta charset=\"utf-8\"><title>$heading</title><style>body{background:#1b1b20;color:#eee;font:15px system-ui;margin:32px}figure{display:inline-block;margin:0 24px 24px 0}img{max-height:520px;max-width:90vw;border:1px solid #444;border-radius:14px}figcaption{color:#bbb}</style>"
  echo "<h1>$heading</h1>"
  # "Timer--2_paused.png" is "paused", under "Timer".
  find "$page" -maxdepth 1 -name '*.png' | sed 's|.*/||' | LC_ALL=C sort | awk '{
    split($0, name, "--"); group = name[1]; title = name[2]
    gsub("_", " ", group); sub(/\.png$/, "", title); gsub("_", " ", title); sub(/^[^ ]* /, "", title)
    if (group != last) print "<h2>" group "</h2>"
    last = group
    print "<figure><a href=\"" $0 "\"><img src=\"" $0 "\" alt=\"" title "\"></a><figcaption>" title "</figcaption></figure>"
  }'
} > "$page/index.html"
echo "Screenshots: $PWD/$page/index.html"
