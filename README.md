<h1 align="center">Flux Play</h1>

<p align="center">A game launcher for Android 10+ with a customizable library, playtime charts and in-game tools.</p>
<p align="center">
  <a href="https://github.com/jackson177/FluxPlay/releases/download/v1.6.0/FluxPlay.apk"><strong>Download Flux Play 1.6.0</strong></a> ·
  <a href="https://github.com/jackson177/FluxPlay/releases/tag/v1.6.0">Release notes and checksum</a> ·
  <a href="https://github.com/jackson177/FluxPlay/issues">Report an issue</a>
</p>

## Screenshots

<p align="center">
  <a href="docs/screenshots/home.webp"><img src="docs/screenshots/home.webp" width="31%" alt="Home with the Statics cover and recent games"></a>
  <a href="docs/screenshots/library.webp"><img src="docs/screenshots/library.webp" width="31%" alt="Library with game artwork and filters"></a>
  <a href="docs/screenshots/playtime.webp"><img src="docs/screenshots/playtime.webp" width="31%" alt="Seven-day playtime and weekly recap"></a>
</p>

<p align="center">
  <a href="docs/screenshots/news.webp"><img src="docs/screenshots/news.webp" width="23%" alt="Game news feed"></a>
  <a href="docs/screenshots/calendar.webp"><img src="docs/screenshots/calendar.webp" width="23%" alt="Activity calendar with game icons"></a>
  <a href="docs/screenshots/menu.webp"><img src="docs/screenshots/menu.webp" width="23%" alt="Home menu and customization shortcuts"></a>
  <a href="docs/screenshots/profile.webp"><img src="docs/screenshots/profile.webp" width="23%" alt="Player profile and game tools"></a>
</p>

## Start playing

1. Install the APK and open Home. Flux Play checks Android’s list of launchable apps for games. If a game is missing, open **Library → +** and add it manually.
2. Swipe through the featured covers. Tap **Play** to launch a game, tap its cover for details or hold it for more actions.
3. Pin favorites for quick access or organize the library into collections. Use **Menu → Customize Home** to choose and reorder sections.
4. Open **Playtime** to see today, the past week or the past 30 days. Usage Access is optional. A daily goal tracks your progress without blocking games.

## New in 1.6.0

The Play button and tool icons spring into place. Drag along the navigation bar or tablet rail and the icon fills as the indicator arrives. Scroll down to shrink Discover games into a square, then scroll up to bring the label back.

Tap the Flux logo to switch its tint. The profile ring uses your accent color. Open **You → Appearance** to adjust the theme, animation speed or Reduce motion.

[Full changelog](docs/1.6.0.md) · [Earlier versions](docs/history.md)

## Permissions and privacy

| Feature | What to expect |
| --- | --- |
| Game library | Custom names, artwork and preferences stay on the device. Online covers can request store listings and game artwork. |
| News | Optional headlines use Pocket Gamer and Android Central. Disable Home headlines to avoid loading them on Home. |
| Playtime | Usage Access lets Flux Play read app usage for charts and recaps. |
| Game mode | Overlay, Do Not Disturb and brightness controls each require the relevant Android grant. |
| Capture | Android asks before screen sharing. Full-screen capture can include other apps until stopped. Some games block capture. |

Flux Play launches games already installed on your device. Discover games opens Google Play. Performance tools show device status and can clear Flux Play’s own media cache.

## Build

Use JDK 21 and Android SDK 37.2 with the included Gradle wrapper.

```sh
./gradlew testDebugUnitTest assembleDebug
```

The [Android workflow](.github/workflows/build.yml) runs the tests and builds the APKs. Signing credentials are kept outside the repository. Local debug builds use a different key from the published APK.

Application ID · `dev.fluxwave.play`
