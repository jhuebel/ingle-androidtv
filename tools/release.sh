#!/bin/sh
# Build the release APK and sign it with the release key.  tools/release.sh
#   -> app/build/outputs/apk/release/ingle-<version>.apk
# The key is ~/.config/ingle-android-release.jks and its password is line 1 of
# ~/.config/ingle-android-signing (alias on line 2). They are never committed. Keep a backup of both:
# an update can only replace an installed copy if it is signed with the same key.
set -e
cd "$(dirname "$0")/.."
tools/build.sh assembleRelease
VERSION=$(sed -n 's/.*versionName = "\(.*\)".*/\1/p' app/build.gradle.kts | head -1)
DIR=app/build/outputs/apk/release
UNSIGNED=$(ls $DIR/*-unsigned.apk | head -1)
IMAGE=localhost/ingle-androidtv-build
podman run --rm --userns=keep-id -v "$PWD/$DIR":/apk:z -v "$HOME/.config":/cfg:ro,z --entrypoint sh "$IMAGE" -c '
  set -e
  PW=$(sed -n 1p /cfg/ingle-android-signing); ALIAS=$(sed -n 2p /cfg/ingle-android-signing)
  /opt/android-sdk/build-tools/35.0.0/zipalign -f -p 4 /apk/'"$(basename "$UNSIGNED")"' /tmp/aligned.apk
  /opt/android-sdk/build-tools/35.0.0/apksigner sign --ks /cfg/ingle-android-release.jks --ks-key-alias "$ALIAS" \
    --ks-pass "pass:$PW" --key-pass "pass:$PW" --out /apk/ingle-'"$VERSION"'.apk /tmp/aligned.apk
  /opt/android-sdk/build-tools/35.0.0/apksigner verify --print-certs /apk/ingle-'"$VERSION"'.apk | head -2'
echo "$DIR/ingle-$VERSION.apk"
sha256sum "$DIR/ingle-$VERSION.apk"
