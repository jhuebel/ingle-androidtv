# Ingle Audiobook Player for Android TV, Google TV and Fire TV

An **unofficial** [Audiobookshelf](https://www.audiobookshelf.org) audiobook player for Android TV,
Google TV (including Onn streaming devices) and Amazon Fire TV. It is the sibling of the Roku app, Ingle, and is
written from scratch in Kotlin with Compose for TV and Media3.

*Ingle* is the Scots word for a fireside or hearth. The look is drawn from Scottish tartan: the Black Watch navy, green and
black-green on books with gilt bands on a walnut shelf, with a gold thistle between two gold lines above them.
Ingle is independent: it is not made by, affiliated with, or endorsed by the Audiobookshelf project.

Status: working. Users (sign-in, saved users, optional PINs, pictures), the home shelves, browsing, book details, search, **playback**, **stats** and **settings** all work. Playback streams with Media3 (ExoPlayer), keeps the server's listening session and sends progress every 15 s, and has chapters, speed, a sleep timer (minutes or end of chapter), named bookmarks, smart rewind after a pause, the TV remote's media keys, an offer of the next book in a series, and a mini player bar along the bottom of the browsing screens (OK opens the player, its button plays or pauses). It keeps playing when you leave the app (a media session and foreground service, so the system media controls and the remote's media keys work too). Stats shows your streak, totals, the last seven days and recent sessions. Settings holds the library view, books per row, your picture and PIN, the screensaver style (Mirrie Dancers or Afterglow) and how long before it starts.

There are two screensavers, chosen in Settings. **Afterglow** is a very blurry lava lamp: four soft glows in colours taken from the cover of the loaded book roam the screen and fade to black at the edges (`ui/Afterglow.kt`, `ui/Palette.kt`). **Mirrie Dancers** (the default) is a slow, diffuse aurora on true black that drifts through the six forms of the northern lights and rests on black between them. The loaded book (cover, title, chapter, time left) drifts through it, or the Ingle shelf and the time when none is loaded; It starts after 5 minutes without a button press, and any button ends it. The pictures are drawn by `tools/make_aurora.py` (needs numpy and Pillow); `ui/MirrieDancers.kt` moves them.

## Screenshots
| | |
|---|---|
| ![Sign in](docs/screenshots/sign-in.png) | ![Picture](docs/screenshots/avatar.png) |
| **Sign in** with a home-network address, an optional remote one, and your Audiobookshelf user name and password | **Your picture**, offered after a user's first sign-in |
| ![Users](docs/screenshots/users.png) | ![PIN](docs/screenshots/pin.png) |
| **Who is listening?** with a picture, PIN marker and server for each user | **PIN** entry with an on-screen keypad (or the remote's digit keys) |
| ![Remove user](docs/screenshots/remove-user.png) | ![Home](docs/screenshots/home.png) |
| **Remove a user** with Menu (or by holding OK): it only forgets the sign-in on this device | **Home**: details of the highlighted book above your shelves, with its cover |
| ![Sidebar](docs/screenshots/sidebar.png) | ![All books](docs/screenshots/all-books.png) |
| **Sidebar** (press Left): your library, browsing, stats, settings and account | **All books**, as a grid (or a list); long-press OK on a book for its options |
| ![Book](docs/screenshots/detail.png) | ![Series](docs/screenshots/series.png) |
| **Book**: description, progress and what you can do with it | **Series**, with how far through each you are |
| ![Authors](docs/screenshots/authors.png) | ![Search](docs/screenshots/search.png) |
| **Authors** | **Search** books, series and authors as you type (three letters or more) |
| ![Stats](docs/screenshots/stats.png) | ![Settings](docs/screenshots/settings.png) |
| **Your stats**: streak, totals, the last seven days and recent sessions | **Settings**: library view, books per row, picture, PIN, screensaver style and delay |
| ![Mini player](docs/screenshots/mini-player.png) | ![Now playing in the sidebar](docs/screenshots/sidebar-playing.png) |
| **Mini player**: a bar along the bottom while a book plays (OK opens the player) | **Now playing** appears first in the sidebar while a book is loaded |

User names and servers in the screenshots come from a test server (`tools/mock-abs.py`). They are retaken by
`tools/screenshots.sh`; see [Screenshots](#keeping-the-screenshots-current) below.

## Install
Download `ingle-<version>.apk` from the [latest release](https://github.com/jhuebel/ingle-androidtv/releases/latest) and install it on the TV
with adb (the steps under Build below turn on network debugging), or copy it to the TV with a file-transfer app such as Send Files to TV
and open it there:

    adb connect <device-ip>:5555
    adb install -r ingle-1.0.0.apk

Releases are signed with one release key, so each new version installs over the last and keeps your saved users.
The Android TV app is separate from the Roku app: it keeps its own saved users.

## Build
No Android tooling is needed on the host, only Podman. `tools/build.sh` builds a container with the JDK,
Gradle and the Android SDK on first use, then runs Gradle in it.

    tools/build.sh testDebugUnitTest assembleDebug
    tools/release.sh                      # the signed release APK, needs the release key (see the script)
    adb connect <device-ip>:5555
    adb install -r app/build/outputs/apk/debug/app-debug.apk

Enable developer options (Android TV / Google TV / Onn: Settings > System > About, press Build 7 times;
Fire TV: Settings > My Fire TV > About, press the device name 7 times), then turn on network debugging.

The app needs Android 8 (API 26) or newer and uses no Google services, so it runs on Fire TV as well.

## Test without a device
The build container also holds the Android emulator and a Google TV image (Android 16, 1080p). It runs
without a window, so it needs only `/dev/kvm`; you drive it with keys and look at screenshots.

    tools/emulator.sh start            # first start creates the virtual device and takes a few minutes
    tools/emulator.sh install          # install the debug APK and launch it
    tools/emulator.sh key DPAD_RIGHT   # DPAD_UP/DOWN/LEFT/CENTER, BACK, HOME, MEDIA_PLAY_PAUSE ...
    tools/emulator.sh text 'hello'
    tools/emulator.sh shot out.png
    tools/emulator.sh watch     # a view-only window on the emulator (needs scrcpy); mouse and keys are ignored
tools/emulator.sh stop

`tools/mock-abs.py` is a tiny fake Audiobookshelf (users `ann` and `bob`, password `pw`) for trying the screens
without a real server. Run it on the host and, from the emulator container, use `10.0.2.2:13378` as the address.

The emulator uses software graphics (`EMU_GPU=off`), which is slow but reliable in a container; the
other modes crashed it here. Set `EMU_WIPE=1` on `start` to reset the virtual device. The device and its
adb key live in `~/.cache/seilf-androidtv-avd` (the first name of the project; kept so the saved virtual device keeps working). The emulator is good for layout, focus and key
handling; test playback and performance on a real device.

## Keeping the screenshots current
`tools/screenshots.sh` rebuilds the app, resets it in the emulator and walks through the screens against the
fake server, writing `docs/screenshots/*.png`. Run it (and look at the images) whenever a change alters how a screen
looks, add a step for each new screen, and commit the new images with the change. The emulator must be running.

## Branching
Git flow, with plain git commands (no `git flow` tool needed).
- `main` holds released code only, tagged `vX.Y.Z`. Nothing is committed to it directly.
- `develop` is the integration branch.
- `feature/<name>` branches start from `develop` and are merged back with `--no-ff`.
- `release/X.Y.Z` starts from `develop`; the version is bumped there, then it is merged into `main` (tagged)
  and back into `develop`.
- `hotfix/X.Y.Z` starts from `main` for urgent fixes and is merged into both `main` and `develop`.

## Icons

The launcher icon and TV banner are drawn by `tools/make_icons.py` (needs Pillow): `python3 -I tools/make_icons.py`.
The logo is drawn again in Compose in `ui/Brand.kt`; keep the two in step.
