#!/bin/sh
# Run a Gradle task inside the build container, e.g. tools/build.sh assembleDebug
# Builds the image on first use. The Gradle cache lives in ~/.cache/seilf-androidtv-gradle.
set -e
cd "$(dirname "$0")/.."
IMAGE=localhost/seilf-androidtv-build
podman image exists "$IMAGE" || podman build -t "$IMAGE" -f Containerfile .
mkdir -p "$HOME/.cache/seilf-androidtv-gradle"
exec podman run --rm --userns=keep-id \
  -v "$PWD":/work:z \
  -v "$HOME/.cache/seilf-androidtv-gradle":/gradle-home:Z \
  -e HOME=/tmp -e ANDROID_USER_HOME=/gradle-home/android \
  "$IMAGE" gradle "$@"
