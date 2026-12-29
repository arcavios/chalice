#!/bin/bash
# Puts one phone's apps in the release for this merge (see build.yml): draft release android and draft release ios each
# run it, one at a time, in either order. Whichever runs first drafts the release, replacing any older draft, and the
# other adds its apps to it, even if it has been published since. A merge that main has moved past drafts nothing, as
# the newer merge's draft has every change it has.
# For a release made by hand, RELEASE_ID is set and the apps go into that release instead.
#
# Usage: draft-release.sh VERSION FILE...  Needs GH_TOKEN, GH_REPO, GITHUB_SHA and BUILD_NUMBER.
set -euo pipefail

version=$1
shift

# By its ID, as a draft can have the same tag. Running the job again replaces the apps.
if [ -n "${RELEASE_ID:-}" ]; then
  for file in "$@"; do
    name=$(basename "$file")
    gh api "repos/$GH_REPO/releases/$RELEASE_ID/assets" --paginate --jq ".[] | select(.name == \"$name\") | .id" |
      while read -r old; do gh api --method DELETE "repos/$GH_REPO/releases/assets/$old"; done
    gh api --method POST "https://uploads.github.com/repos/$GH_REPO/releases/$RELEASE_ID/assets?name=$name" \
      --header "Content-Type: application/octet-stream" --input "$file" --silent
  done
  exit 0
fi

# This merge's release, if the other phone already made it.
tag=$(gh api "repos/$GH_REPO/releases" --paginate \
  --jq ".[] | select(.target_commitish == \"$GITHUB_SHA\") | .tag_name" | head -n 1)
if [ -n "$tag" ]; then
  gh release upload "$tag" "$@" --clobber
  exit 0
fi

if [ "$(gh api "repos/$GH_REPO/commits/main" --jq .sha)" != "$GITHUB_SHA" ]; then
  echo "::notice::main has moved past this merge, so its apps are left out: the newer merge's draft has every change."
  exit 0
fi

# This one has every change the older drafts had, and their apps are older. By ID, as a release made by hand
# can have the same tag as a draft.
gh api "repos/$GH_REPO/releases" --paginate --jq '.[] | select(.draft) | .id' |
  while read -r old; do gh api --method DELETE "repos/$GH_REPO/releases/$old"; done

gh release create "v$version" "$@" \
  --draft \
  --target "$GITHUB_SHA" \
  --title "Chalice $version" \
  --generate-notes \
  --notes "**Android:** download **chalice.apk** below and open it on your phone to install.

**iPhone and iPad:** download **chalice.ipa** below and install it with a sideloading tool such as AltStore or
Sideloadly, which signs it with your Apple ID. The app is unsigned, so it can't be opened directly.

**chalice-google-play-$version-$BUILD_NUMBER.aab** is the same app for Google Play, where publishing this release sends it.
Its version code is $BUILD_NUMBER.

Each phone's app is added once its own tests pass, so one may arrive a little after the other."
