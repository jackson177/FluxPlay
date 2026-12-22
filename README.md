# Flux Play Android

Application ID dev.fluxwave.play
Version 1.5.2

Open this folder in Android Studio with Android SDK 37.2 installed. Build an unsigned release with gradlew.bat assembleRelease on Windows or ./gradlew assembleRelease on Linux or macOS. The private signing key is excluded.

## New in 1.5.1

The Discover games action is now an animated square icon button. Home playtime cards use connected corner geometry, and list artwork retries after returning to the library so covers remain visible.

## New in 1.5.0

Home can be customized with optional compact mode, section visibility, ordering, size controls and featured game selection. Library adds collections, custom names and icons, full-bleed cards, pinch density controls, custom ordering and undo for removal. Game details include dynamic artwork colors, a split Play control, per-game playtime, storage summary and a private screenshots and recordings gallery. Playtime includes a weekly recap card, local badges and optional game icons in the calendar. Appearance adds system, light, dark and AMOLED themes, custom or featured-game colors, card shapes, density, typography, animation speed and haptics. The in-game overlay adds layout, opacity, blur, horizontal shortcuts, a compact live dashboard and configurable readings. The Discover games button opens Google Play Games. Immersive Home remains optional and off by default.
## New in 1.4.0

In You → Appearance, turn on Immersive Home to blend a color from the featured game into the Home background as you swipe. It is off by default. Choose Pill, Circle, Underline or None under Navigation indicator. Pill remains the default.

Tap a game card to open its details with a larger cover. The Play button still launches the game directly. Reduce motion skips the animated reveal and background transition.

Tap your profile in You to choose a banner and avatar. The ring uses your theme color. The banner stays in private app storage alongside the avatar and survives media cache clearing. With Usage Access, the profile shows your playtime and active days for the last seven days.

Open You → Library grid or use the Library sort menu. Choose Auto, 2, 3 or 4 columns and Icons, Wide, Square or Poster. Select Show grid to switch from list view. Narrow windows may fit fewer columns. List cover photos are independent.

Tap a bar on Home or Playtime, or a date in the 30-day activity calendar, for a per-game breakdown. Playtime requires Android Usage Access. A blank day can mean Android no longer has records for that date.

## New in 1.3.1

Enable List layout and List cover photos in You, or use the sort button in the Library search field while in list layout. Artwork is optional and off by default. It uses the same photo choices, online setting and offline artwork as Home. Only visible rows load covers. Grid and Playtime layouts stay independent.

You → Appearance includes Wallpaper colors on Android 12 and later. The launcher uses the Flux browser’s primary, secondary and neutral colors across navigation, cards, buttons and the overlay. Full-width navigation and wallpaper colors are defaults unless you already set a preference. Floating navigation and hidden labels remain available.

The bottom bar keeps four launcher tabs and adopts the browser’s pill dimensions, icon sizing, dynamic selection colors, text style and indicator animation. Reduce motion disables the expansion.

## New in 1.3.0

Home shows a large cover and a narrow, rounded preview when at least two games are available. Swipe in either direction or tap the preview to expand it. The last game shows the preceding game on the left. Reduce motion disables the animated settling transition.

Tap the profile in You to set a local display name and circular photo. Photos save when selected. Use Save name to confirm a name change. The launcher copies a resized version of a selected image to private storage without requesting access to the rest of your photo library. This is separate from your Google Play Games profile.

Open a game's details and choose Change cover to set a custom image or return to automatic artwork. Clearing the media cache keeps custom photos. Removing app data or uninstalling Flux Play removes them.

Automatic covers try Google Play feature art and screenshots in the device region and US. Recognized VALORANT companion apps use a map image from Riot’s public VALORANT maps page when available. Turn off Online covers to disable these requests. The offline fallback uses the installed app’s own banner or a full-width composition based on its icon. A generated cover may appear while online images load or if a store image is unavailable.

## Root filters in 1.3.0

Choose You → Game mode → Root filters. Root presets are off by default, including on upgrade from 1.2.3. Choosing a preset applies it at the start of each enabled game session on compatible rooted devices. Confirm superuser access in your root manager if prompted. Root controls are absent from the overlay. While a root preset is selected, the overlay hides the filter button. With root off, Filters in overlay independently controls whether to show the regular screen-sharing filters. FPS and recording still require Android’s approval.

Direct presets affect the whole screen including notifications and other apps. They use a temporary SurfaceFlinger color matrix, an internal Android interface that may differ on your device. These SDR presets approximate Game Turbo styles. Turn off other display adjustments first. The helper checks for Night Light, Extra Dim, inversion and color correction. Reapply any third-party color settings after the session.

Return to Flux Play, end the session or lock the screen to reset colors. With Usage Access the launcher also requests a reset several seconds after leaving the game. Without Usage Access, filters may remain active outside the game until the session ends. The helper attempts a reset on loss of contact. If a forced shutdown leaves colors changed, toggle Night Light or restart the phone.

## New in 1.2.2

Filters opens directly to Original, Game HDR, Saturated, Bright and Bright & saturated. These presets approximate Xiaomi Game Turbo styles with an SDR preview. They use no Xiaomi code or privileged display access. Select Original to stop the preview. Switching between presets uses the active projection.

Tap FPS or Record from the in-game button and approve Android’s sharing prompt. Select only your game when possible. If Android prevents the prompt from opening, tap the request notification. You can also expand the Game mode notification to start FPS or recording. If notifications are disabled, enable them in Game mode.

From the library, open a game’s details and choose Play with FPS or Play and record. These shortcuts request full-display sharing before launching the game. This can include notifications and other apps. Denying the request cancels the launch. Recording tries smaller H.264 sizes if the encoder rejects the initial size.

## New in 1.2

- The News destination has a News / All games selector. The bottom bar keeps four tabs. Swipe the top Home card to browse up to eight recent games.
- Allow display over other apps for the draggable game button. Tap for capture FPS, recording and filters. Press and hold for focus controls, battery level, session time and a 20-minute break reminder.
- Capture FPS counts frames delivered by MediaProjection. No frames are saved in this mode. The Android screen-capture consent prompt is required for each session. The recorder uses Android MediaRecorder and saves silent H.264 clips in Movies/Flux Play. Use Quick Settings separately for your device’s native recorder.
- Live filters on Android 14 and later with single-app sharing blend a color-adjusted preview over the game. Select the game alone. Full-screen sharing may cause visual feedback. Filters can add latency and protected content may appear blank.
- Only one capture tool runs at once. Stop it by tapping the same button, selecting Original for filters, using the capture notification or ending the session. Screen lock stops capture. Without Usage Access, full-screen sharing can include other apps until stopped.
- Some games block screen capture or overlays.

## New in 1.1

- Translucent selection indicators in both navigation styles and animated Material-style switches.
- Circular game icons, connected list cards, pin badges and dedicated play buttons.
- Today shows a configurable playtime goal with a default of one hour. It only tracks progress. Pick for me previews a random installed game before launch.
- Home shows your most played game, quick tools and optional headlines. Turn off Home headlines under You to avoid fetching news when opening Home.
- Photo stories use Android-specific Pocket Gamer and filtered Android Central feeds. Artwork is cached locally.

The launcher discovers apps through Android launcher and game metadata. Playtime requires Usage Access. Do Not Disturb, overlay and write-settings controls require the corresponding user grants. Google Play Games opens its own profile and achievement experience. Android does not expose a universal achievement API for unrelated games.

Flux Play does not kill other apps or clear their caches. Its performance tools report device state, release its own media cache and open Android system settings.



