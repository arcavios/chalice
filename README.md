# reservoir

[![CI](https://img.shields.io/github/actions/workflow/status/arcavios/reservoir/build.yml?branch=main&logo=github&label=CI)](https://github.com/arcavios/reservoir/actions/workflows/build.yml?query=branch%3Amain)
[![release](https://img.shields.io/github/v/release/arcavios/reservoir)](https://github.com/arcavios/reservoir/releases/latest)
[![license](https://img.shields.io/badge/license-MIT-green)](https://github.com/arcavios/reservoir/blob/main/LICENSE)
[![platforms](https://img.shields.io/badge/platforms-Android%20%7C%20iOS-green)](https://github.com/arcavios/reservoir#installation)

A polished, simple life counter for Magic: the Gathering on Android, iPhone and iPad.

## Features

❤️ Life totals for 2 to 6 players, with panels that turn to face each player

☠️ Counters for everything else

- Poison, energy, experience and commander tax
- Commander damage from each opponent
- The monarch, the initiative and the City's Blessing

💧 A tracker for mana and storm

🎲 Dice, coin flips and a random player picker

📜 A history of every change, and a saved game to come back to

## Help

The source code can be found [here](https://github.com/arcavios/reservoir).

See [How to Use](#how-to-use) for all the controls, or the [support page](https://arcavios.github.io/reservoir/) for the
basics. The app collects no data; see the [privacy policy](https://arcavios.github.io/reservoir/privacy).

## Installation

### Android

Download the [latest APK](https://github.com/arcavios/reservoir/releases/latest/download/reservoir.apk) and open it on your phone to install it. Android
will ask you to allow installs from your browser or file manager the first time. Requires Android 8.0 or newer.

### iPhone and iPad

Download the [latest IPA](https://github.com/arcavios/reservoir/releases/latest/download/reservoir.ipa). The app isn't signed by Apple, so iOS won't open
the file directly. Install it with a sideloading tool such as [AltStore](https://altstore.io) or
[Sideloadly](https://sideloadly.io), which signs it with your own Apple ID. With a free Apple ID the app stops opening
after 7 days until you refresh it with the same tool. Requires iOS 16 or newer.

## How to Use

The controls follow [Carbon](https://apps.apple.com/us/app/carbon-mtg-tabletop-utility/id1209153225),
the MTG life counter a lot of players liked:

- **Tap above** a life total to gain 1, **tap below** it to lose 1 (or right and left, with landscape taps). **Press and hold** for 10.
  A badge above the total shows how much it just changed.
- **Swipe down** on a player (or tap their name) to open their counters: poison, energy, experience,
  commander tax, the monarch, the initiative and the City's Blessing, plus **commander damage from each opponent**.
  Commander damage also comes off the life total. Counters in use show as small badges beside the life total.
- **Tap the MONARCH or INITIATIVE badge** to pass it to another player, or to nobody.
- A player whose life reaches 0, who has 10 poison, or who has taken 21 damage from one commander is
  dimmed and marked **OUT**.
- The game menu opens when the app starts, and **tapping the onyx medallion** in the middle reopens it. In it you can:
  - choose 2–6 players and 20, 30 or 40 starting life, which take effect when you start a new game
  - roll a d6 or a die with any number of sides (dN), flip a coin, or pick a random player
  - open the **history**, where quick taps are merged ("−3", not "−1 −1 −1")
  - open the **tracker** to count mana of each color, colorless mana and storm: tap the right of a counter to add 1,
    the left to remove 1, or hold for 10. The counts stay until you reset them or close the app
  - start a **new game**, which randomly picks who goes first by highlighting that player
- Close the menu without starting a new game to pick up the saved game where you left off.
- The **cog** in the menu opens settings, which take effect right away:
  - **orientation**, for 2 players: portrait (sitting across from each other) or landscape (sitting
    next to each other, with the phone sideways in front of you)
  - **tap orientation**: portrait (tap the top of a panel to gain life, the bottom to lose it) or
    landscape (tap the right to gain, the left to lose)

Panels turn to face each player: with two players in portrait the top panel is upside down, in landscape
the app turns to landscape with both panels upright (so menus and the keyboard read the same way), and with
three or more the phone lies between two rows of players. The screen stays on during a game, and the current game is
saved if you leave the app.

## Contributing

Pull requests into `main` are built by GitHub Actions, and every build of `main` is published as a GitHub release.

The two apps share one codebase, built with Compose Multiplatform:

- `shared`: the game and the whole UI (`commonMain`), plus the storage for each platform (`androidMain`, `iosMain`)
- `app`: the Android app around it, with its activity and launcher icon
- `iosApp`: the Xcode project around it

To build the Android app locally you need JDK 17 and the Android SDK:

```sh
./gradlew assembleRelease -Psideload=true
# app/build/outputs/apk/release/app-release.apk
```

`-Psideload=true` builds the app under the ID used by the APK on GitHub. Without it, the app gets its Google Play ID
(`com.arcavios.reservoir`) and installs next to that one.

To build the iOS app you need a Mac with Xcode and JDK 17. Open `iosApp/iosApp.xcodeproj`, choose your team under
Signing & Capabilities, and run. The first build takes a while, as it compiles the Kotlin code as well.

### Signing

The APK on GitHub is signed with `app/release.keystore`, which is committed so that every build, including CI
builds, has the same signature and installs as an update over the previous one. That key is public, so it is
only used for this APK.

The Google Play version is signed with a private upload key, which must never be committed. To build it, run the
**Build for stores** workflow on `main` and download `reservoir-google-play` from the finished run. The workflow needs
two repository secrets:

- `PLAY_UPLOAD_KEYSTORE`: the keystore file, base64-encoded. Its key alias is `upload`.
- `PLAY_UPLOAD_PASSWORD`: the password for both the keystore and the key.

Raise the Play `versionName` in `app/build.gradle.kts` for each release. The build number goes up by itself.

## Report a Bug

If you find a bug 🐛 please open a [bug report](https://github.com/arcavios/reservoir/issues/new?labels=bug). If you have an idea for an improvement or new feature 🚀 please open a [feature request](https://github.com/arcavios/reservoir/issues/new?labels=enhancement).

## Credits

The code is available under the [MIT License](LICENSE).

The app uses the [Outfit](https://github.com/Outfitio/Outfit-Fonts) typeface, licensed under the
SIL Open Font License 1.1 (see `licenses/OFL-Outfit.txt`).

Aetherflux Reservoir, pictured below, is illustrated by Cliff Childs. The image comes from [Scryfall](https://scryfall.com).

Reservoir is unofficial Fan Content permitted under the Fan Content Policy. Not approved/endorsed by Wizards. Portions of
the materials used are property of Wizards of the Coast. ©Wizards of the Coast LLC.

---

![Aetherflux Reservoir](https://cards.scryfall.io/display/front/9/6/96b6b2e1-c3e6-464c-8a13-b15deb34e862.webp?1783937164)
