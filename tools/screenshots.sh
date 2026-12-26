#!/bin/sh
# Retake the README screenshots in docs/screenshots by driving the app in the emulator.
#
#   tools/screenshots.sh
#
# Builds and installs the debug APK, starts tools/mock-abs.py on the host (and stops it again),
# resets the app's data, then walks through the screens with key presses. Add a step here whenever
# a screen is added or changed, and run it before merging a feature that changes the UI.
# The emulator must be running (tools/emulator.sh start). Nothing here touches a real server.
set -e
cd "$(dirname "$0")/.."
E=tools/emulator.sh
PKG=io.github.jhuebel.ingle
OUT=docs/screenshots
ADDR=10.0.2.2:13378   # the fake server on the host as the emulator sees it; the emulator's standard name for the host
LOGIN="$HOME/.config/homeshelf-test-login"

command -v python3 >/dev/null || { echo "python3 is needed for the fake server" >&2; exit 1; }
podman container exists ingle-emulator || { echo "start the emulator first: tools/emulator.sh start" >&2; exit 1; }

tools/build.sh assembleDebug --console=plain -q
$E install >/dev/null

# with the test login, library screens show real public-domain books and covers; the user and host names
# are replaced by tools/mock-abs.py, so only made-up names appear in the images
UPSTREAM=""; [ -r "$LOGIN" ] && UPSTREAM="--upstream $LOGIN"
python3 -I tools/mock-abs.py $UPSTREAM >/dev/null 2>&1 &
MOCK=$!
trap 'kill $MOCK 2>/dev/null' EXIT INT TERM
sleep 1

key()  { $E key "$1" >/dev/null; sleep "${2:-0.8}"; }
shot() { $E shot "$OUT/$1.png"; echo "  $1"; }
field() { key DPAD_CENTER 0.8; $E text "$1" >/dev/null; sleep 0.5; key ENTER; }   # open a field, type, close
sign_in() {   # sign_in <user>: the form is empty and its first field is focused
  field "$ADDR"; key DPAD_DOWN; field "$1"; key DPAD_RIGHT; field pw; key DPAD_DOWN; key DPAD_CENTER 2.5
}
sidebar_item() {   # open the sidebar, go to its first item, press Down <n> times, then OK
  key DPAD_LEFT 1.2; for i in 1 2 3 4 5 6 7 8 9 10; do key DPAD_UP 0.15; done
  for i in $(seq 1 "$1"); do key DPAD_DOWN 0.3; done; key DPAD_CENTER 1.8
}
launch() { $E adb shell am force-stop $PKG; $E adb shell am start -n $PKG/.MainActivity >/dev/null; sleep 4; }

echo "taking screenshots into $OUT"
$E adb shell pm clear $PKG >/dev/null
launch
shot sign-in

sign_in ann
shot avatar
key DPAD_RIGHT; key DPAD_RIGHT; key DPAD_CENTER 1.5          # the owl
sleep 5                                                        # the shelves load
sidebar_item 8                                                 # Switch user
key DPAD_DOWN; key DPAD_CENTER 1.5                             # Add user
sign_in bob
key DPAD_DOWN 0.4; for i in 1 2 3 4 5 6 7 8; do key DPAD_RIGHT 0.2; done; key DPAD_CENTER 1.5   # a different picture
sleep 5                                                        # the shelves load
shot home
key DPAD_LEFT 1.5
shot sidebar
key BACK 0.8
sidebar_item 1; shot all-books                                 # All books
key DPAD_CENTER 3; shot detail                                 # the first book
key BACK 1.5
sidebar_item 2; shot series
sidebar_item 3; shot authors
sidebar_item 5                                                 # Search
key DPAD_CENTER 1; $E text mars >/dev/null; sleep 1; key ENTER 4; shot search
sidebar_item 6; shot stats                                     # Your stats
sidebar_item 7; shot settings                                  # Settings
sidebar_item 8                                                 # Switch user

# give the first user a PIN (1234), as Settings will; the app must not be running while its data is edited
$E adb shell am force-stop $PKG
$E adb exec-out run-as $PKG cat shared_prefs/accounts.xml > "$OUT/.accounts.xml"
python3 -I - "$OUT/.accounts.xml" <<'PY'
import sys, re, json, hashlib, html
p = sys.argv[1]; x = open(p).read()
m = re.search(r'(<string name="data">)(.*?)(</string>)', x, re.S)
d = json.loads(html.unescape(m.group(2)))
d['accounts'][0].update(pinSalt='s', pinHash=hashlib.sha256(b's:1234').hexdigest())
open(p, 'w').write(x[:m.start(2)] + html.escape(json.dumps(d), quote=False) + x[m.end(2):])
PY
podman exec -i ingle-emulator adb shell "run-as $PKG sh -c 'cat > shared_prefs/accounts.xml'" < "$OUT/.accounts.xml"
rm -f "$OUT/.accounts.xml"
launch                                                         # opens bob, who has no PIN
sleep 3
sidebar_item 8                                                 # Switch user
shot users
key DPAD_CENTER 1.5                                            # ann, who has a PIN
key 1 0.3; key 2 0.3
shot pin
key BACK 1.5
key MENU 1.5
shot remove-user

# a book playing: the mini player bar and "Now playing" in the sidebar (last, since it shifts the sidebar rows)
key BACK 1.5; key BACK 1.5
launch
sleep 3
key DPAD_CENTER 3                                              # the first book on Home: its details
key DPAD_CENTER 5                                              # Resume
key BACK 2; key BACK 2                                         # leave the player, then the details
shot mini-player
key DPAD_LEFT 1.5
shot sidebar-playing
key BACK 0.8

# the real server name and user must never reach the repo
if [ -r "$LOGIN" ]; then
  real_user=$(sed -n 1p "$LOGIN"); real_host=$(sed -n 3p "$LOGIN" | sed 's#^https\?://##')
  if git grep -I -i -q -e "$real_user" -e "$real_host" -- . ':!docs/screenshots' 2>/dev/null \
     || grep -rIil -e "$real_user" -e "$real_host" --exclude-dir=.git --exclude-dir=build --exclude-dir=.gradle --exclude-dir=.kotlin . >/dev/null 2>&1; then
    echo "ERROR: the real test user or server name appears in the working tree" >&2; exit 1
  fi
fi
echo done
