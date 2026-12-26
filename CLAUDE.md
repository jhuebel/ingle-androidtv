# Ingle Audiobook Player for Android TV, Google TV and Fire TV

Unofficial Audiobookshelf player. Kotlin, Compose for TV (`androidx.tv:tv-material`), Media3. The Roku sibling
lives in `../ingle-roku`; its BrightScript is a reference for behaviour only, nothing is shared.

## Working here
- Build and test in the container, never on the host: `tools/build.sh testDebugUnitTest assembleDebug`.
- Try the UI in the emulator: `tools/emulator.sh start | install | key | text | shot | stop` (see README).
  `tools/mock-abs.py` is a fake server for it; never put real credentials into tests or screenshots.
- No Google Play Services (Fire TV has none). The screen is about 540 dp tall at 1080p, so check layouts in the emulator.
- Git flow: `main` is releases only, work on `feature/*` off `develop`, merge with `--no-ff`. Commit and push only when asked.

## Test server
A test account with a library of a few public-domain books (with covers) exists on the owner's Audiobookshelf server.
Its login (user name, password, server URL; mode 600) is in `~/.config/homeshelf-test-login`: read it from there, never
print or commit it, and never write the account or server name into the repo, screenshots or commit messages.
`tools/mock-abs.py --upstream <that file>` serves the library to the emulator under fake users and replaces the real names
in every answer; `tools/screenshots.sh` does this and fails if the real names turn up in the working tree.

## Screenshots
`docs/screenshots/` is in the README and must match the app. When a change alters how any screen looks, or adds a
screen, update `tools/screenshots.sh`, run it, look at the images, and commit them with the change. Do this before
merging the feature, without waiting to be asked.
