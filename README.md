# Homeshelf for Android TV, Google TV and Fire TV

An **unofficial** [Audiobookshelf](https://www.audiobookshelf.org) audiobook player for Android TV,
Google TV (including Onn streaming devices) and Amazon Fire TV. It is the sibling of the Roku app, Homeshelf, and is
written from scratch in Kotlin with Compose for TV and Media3.

Status: early. Sign-in works; browsing and playback are next.

## Build
No Android tooling is needed on the host, only Podman. `tools/build.sh` builds a container with the JDK,
Gradle and the Android SDK on first use, then runs Gradle in it.

    tools/build.sh testDebugUnitTest assembleDebug
    adb connect <device-ip>:5555
    adb install -r app/build/outputs/apk/debug/app-debug.apk

Enable developer options (Android TV / Google TV / Onn: Settings > System > About, press Build 7 times;
Fire TV: Settings > My Fire TV > About, press the device name 7 times), then turn on network debugging.

The app needs Android 8 (API 26) or newer and uses no Google services, so it runs on Fire TV as well.

## Branching
Git flow, with plain git commands (no `git flow` tool needed).
- `main` holds released code only, tagged `vX.Y.Z`. Nothing is committed to it directly.
- `develop` is the integration branch.
- `feature/<name>` branches start from `develop` and are merged back with `--no-ff`.
- `release/X.Y.Z` starts from `develop`; the version is bumped there, then it is merged into `main` (tagged)
  and back into `develop`.
- `hotfix/X.Y.Z` starts from `main` for urgent fixes and is merged into both `main` and `develop`.
