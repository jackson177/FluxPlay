<p align="center">
  <img src="docs/icon.png" width="128" alt="Flux Play app icon">
</p>

<h1 align="center">Flux Play</h1>

<p align="center">A game launcher with a customizable library, playtime charts and in-game tools.</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-10%2B-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 10 or newer">
  <img src="https://img.shields.io/badge/Version-1.6.0-2A3365?style=flat-square" alt="Version 1.6.0">
</p>

<p align="center">
  <a href="https://github.com/jackson177/FluxPlay/releases/download/v1.6.0/FluxPlay.apk"><img src="https://img.shields.io/badge/Download-Flux%20Play%201.6.0-F26B3A?style=for-the-badge&logo=android&logoColor=white" alt="Download Flux Play 1.6.0"></a>
</p>

<p align="center">
  <a href="https://github.com/jackson177/FluxPlay/releases/tag/v1.6.0">Release notes and checksum</a> ·
  <a href="https://github.com/jackson177/FluxPlay/issues">Report an issue</a>
</p>

<p align="center">
  <a href="#screenshots">Screenshots</a> ·
  <a href="#start-playing">Start playing</a> ·
  <a href="#permissions-and-privacy">Privacy</a> ·
  <a href="#build">Build</a>
</p>

## Screenshots

<table>
  <tr>
    <td align="center" valign="top" width="33%">
      <a href="docs/screenshots/home.webp"><img src="docs/screenshots/home.webp" width="250" alt="Home screen in Flux Play"></a><br>
      <strong>Home</strong><br>
      <sub>Resume a game, reach recent titles or let Quick play pick one.</sub>
    </td>
    <td align="center" valign="top" width="33%">
      <a href="docs/screenshots/library.webp"><img src="docs/screenshots/library.webp" width="250" alt="Library screen in Flux Play"></a><br>
      <strong>Library</strong><br>
      <sub>Browse games with artwork, filters and collections.</sub>
    </td>
    <td align="center" valign="top" width="33%">
      <a href="docs/screenshots/playtime.webp"><img src="docs/screenshots/playtime.webp" width="250" alt="Playtime screen in Flux Play"></a><br>
      <strong>Playtime</strong><br>
      <sub>Daily bars and a weekly recap of your play.</sub>
    </td>
  </tr>
</table>

<details>
<summary><strong>See 4 more screenshots</strong></summary>
<br>

<table>
  <tr>
    <td align="center" valign="top" width="33%">
      <a href="docs/screenshots/news.webp"><img src="docs/screenshots/news.webp" width="250" alt="Game news screen in Flux Play"></a><br>
      <strong>Game news</strong><br>
      <sub>Read the latest Android gaming headlines.</sub>
    </td>
    <td align="center" valign="top" width="33%">
      <a href="docs/screenshots/calendar.webp"><img src="docs/screenshots/calendar.webp" width="250" alt="Activity calendar screen in Flux Play"></a><br>
      <strong>Activity calendar</strong><br>
      <sub>See which game you played most each day.</sub>
    </td>
    <td align="center" valign="top" width="33%">
      <a href="docs/screenshots/menu.webp"><img src="docs/screenshots/menu.webp" width="250" alt="Menu screen in Flux Play"></a><br>
      <strong>Menu</strong><br>
      <sub>Shortcuts to search, game mode and appearance.</sub>
    </td>
  </tr>
  <tr>
    <td align="center" valign="top" width="33%">
      <a href="docs/screenshots/profile.webp"><img src="docs/screenshots/profile.webp" width="250" alt="Your profile screen in Flux Play"></a><br>
      <strong>Your profile</strong><br>
      <sub>Game stats, badges and in-game tools.</sub>
    </td>
  </tr>
</table>

</details>

## Start playing

1. Install the APK and open Home. Flux Play checks Android’s list of launchable apps for games. If a game is missing, open **Library → +** and add it manually.
2. Swipe through the featured covers. Tap **Play** to launch a game, tap its cover for details or hold it for more actions.
3. Pin favorites for quick access or organize the library into collections. Use **Menu → Customize Home** to choose and reorder sections.
4. Open **Playtime** to see today, the past week or the past 30 days. Usage Access is optional. A daily goal tracks your progress without blocking games.

<details>
<summary><strong>New in 1.6.0</strong></summary>

The Play button and tool icons spring into place. Drag along the navigation bar or tablet rail and the icon fills as the indicator arrives. Scroll down to shrink Discover games into a square, then scroll up to bring the label back.

Tap the Flux logo to switch its tint. The profile ring uses your accent color. Open **You → Appearance** to adjust the theme, animation speed or Reduce motion.

[Full changelog](docs/1.6.0.md) · [Earlier versions](docs/history.md)

</details>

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
