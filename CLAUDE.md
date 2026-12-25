# Homeshelf for Android TV, Google TV and Fire TV

Unofficial Audiobookshelf player. Kotlin, Compose for TV (`androidx.tv:tv-material`), Media3. The Roku sibling
lives in `../homeshelf`; its BrightScript is a reference for behaviour only, nothing is shared.

## Working here
- Build and test in the container, never on the host: `tools/build.sh testDebugUnitTest assembleDebug`.
- Try the UI in the emulator: `tools/emulator.sh start | install | key | text | shot | stop` (see README).
  `tools/mock-abs.py` is a fake server for it; never put real credentials into tests or screenshots.
- No Google Play Services (Fire TV has none). The screen is about 540 dp tall at 1080p, so check layouts in the emulator.
- Git flow: `main` is releases only, work on `feature/*` off `develop`, merge with `--no-ff`. Commit and push only when asked.

## Screenshots
`docs/screenshots/` is in the README and must match the app. When a change alters how any screen looks, or adds a
screen, update `tools/screenshots.sh`, run it, look at the images, and commit them with the change. Do this before
merging the feature, without waiting to be asked.
