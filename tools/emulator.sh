#!/bin/sh
# Run a Google TV emulator in the build container, without a window, and drive it with adb.
#
#   tools/emulator.sh start        create the virtual device on first use and boot it (in the background)
#   tools/emulator.sh install      install the debug APK and launch the app
#   tools/emulator.sh key DPAD_RIGHT   send a key (DPAD_UP/DOWN/LEFT/CENTER, BACK, HOME, MEDIA_PLAY_PAUSE ...)
#   tools/emulator.sh text 'hello' type text
#   tools/emulator.sh shot out.png take a screenshot
#   tools/emulator.sh watch        open a view-only window on the running emulator
#   tools/emulator.sh play         open a window you can drive with the keyboard (arrows, Enter) and mouse
#   tools/emulator.sh adb ...      any other adb command
#   tools/emulator.sh stop         shut it down
#
# The host is reachable from the emulator at 10.0.2.2 (the emulator's standard name for the host).
# Needs /dev/kvm. The virtual device is kept in ~/.cache/seilf-androidtv-avd.
set -e
cd "$(dirname "$0")/.."
IMAGE=localhost/ingle-androidtv-build
NAME=ingle-emulator
# the virtual device keeps its first name (seilf), so the saved emulator is not lost
AVD=seilf_tv
TV_IMAGE="system-images;android-36;google-tv;x86_64"
AVD_DIR="$HOME/.cache/seilf-androidtv-avd"

in_box() { podman exec "$NAME" "$@"; }

case "$1" in
  start)
    podman image exists "$IMAGE" || podman build -t "$IMAGE" -f Containerfile .
    if podman container exists "$NAME" && [ "$(podman inspect -f '{{.State.Running}}' "$NAME")" = true ]; then
      echo "already running"; exit 0
    fi
    mkdir -p "$AVD_DIR/home"   # a persistent HOME keeps the adb key, which the virtual device remembers
    podman run -d --rm --name "$NAME" --userns=keep-id --device /dev/kvm --shm-size=2g --network=host \
      -v "$PWD":/work:z -v "$AVD_DIR":/avd:Z \
      -e QEMU_AUDIO_DRV=none -e HOME=/avd/home -e ANDROID_USER_HOME=/avd/home/.android -e ANDROID_AVD_HOME=/avd \
      "$IMAGE" sh -c "
        [ -d /avd/$AVD.avd ] || echo no | avdmanager create avd -n $AVD -k '$TV_IMAGE' -d tv_1080p
        exec /opt/android-sdk/emulator/emulator -avd $AVD -no-window -no-boot-anim -no-snapshot ${EMU_WIPE:+-wipe-data} -no-metrics -gpu ${EMU_GPU:-off}"
    echo "started; waiting for boot (first start takes a few minutes)..."
    # the adb server can start before the emulator has made its key and then keeps reporting the device as
    # unauthorized, so restart the server when that happens
    until [ "$(in_box adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ]; do
      case "$(in_box adb get-state 2>&1)" in
        *unauthorized*) in_box adb kill-server >/dev/null 2>&1; in_box adb start-server >/dev/null 2>&1 ;;
      esac
      sleep 5
    done
    echo "booted"
    ;;
  install)
    in_box adb install -r app/build/outputs/apk/debug/app-debug.apk
    in_box adb shell monkey -p io.github.jhuebel.ingle -c android.intent.category.LEANBACK_LAUNCHER 1
    ;;
  watch) # a window that shows the emulator but ignores your mouse and keyboard (view-only), so nothing can be clicked by accident
    command -v scrcpy >/dev/null || { echo "install scrcpy first (brew install scrcpy)"; exit 1; }
    exec scrcpy --no-control --no-audio --window-title "Ingle emulator (view only)" --max-size 1280 ;;
  play)  # the same window, but it takes your keyboard and mouse: arrows move, Enter selects, Backspace or right-click goes back
    command -v scrcpy >/dev/null || { echo "install scrcpy first (brew install scrcpy)"; exit 1; }
    # the emulator has a sound device but no output; scrcpy picks the app's playback up from it and plays it on this PC
    exec scrcpy --audio-source=playback --window-title "Ingle emulator" --max-size 1280 ;;
  key)   in_box adb shell input keyevent "KEYCODE_$2" ;;
  text)  in_box adb shell input text "$2" ;;
  shot)  in_box adb exec-out screencap -p > "${2:-screen.png}" ;;
  adb)   shift; in_box adb "$@" ;;
  stop)  podman stop "$NAME" ;;
  *) sed -n '2,12p' "$0"; exit 1 ;;
esac
