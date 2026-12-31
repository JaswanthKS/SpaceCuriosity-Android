#!/usr/bin/env bash
# Installs the optimised release build on an emulator, taps through the app with live data and fails on a crash.
set -u
APP=com.spacecuriosity.app
OUT=smoke; mkdir -p "$OUT"
adb install -r app/build/outputs/apk/release/app-release.apk || exit 1
# On a slow runner the emulator's own launcher can freeze, and its "isn't responding" box would cover the app.
adb shell settings put global hide_error_dialogs 1
adb logcat -c
adb shell am start -W -n "$APP/.MainActivity" | tee "$OUT/start.txt"
sleep 15

# A page that never stops moving can't be read, so the last screen is removed first and never passes for the new one.
screen() { adb shell rm -f /sdcard/ui.xml; adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb shell cat /sdcard/ui.xml 2>/dev/null; }
dump() { # the screen, after closing an "isn't responding" box that belongs to another app
  local xml at; xml=$(screen)
  if grep -q "isn.t responding" <<<"$xml" && ! grep -qi "SpaceCuriosity isn.t responding" <<<"$xml"; then
    echo "closed another app's 'not responding' box" >&2
    at=$(python3 .github/smoke/find.py "Wait" <<<"$xml") && { adb shell input tap $at; sleep 3; xml=$(screen); }
  fi
  printf '%s\n' "$xml"
}
shot() { # the picture also goes in the log, small, so a run can be looked at without downloading it
  adb exec-out screencap -p > "$OUT/$1.png"; echo "shot: $1"; adb exec-out screencap | python3 .github/smoke/drawn.py; dump > "$OUT/$1.xml"
}
missing=0
texts() { # what the screen says, for the log
  dump > "$OUT/last.xml"; echo "  on screen:"; grep -oE '(text|content-desc)="[^"]+"' "$OUT/last.xml" | cut -c1-110 | head -40 | sed 's/^/    /'
  adb logcat -d | grep -iE 'chromium|WebView|cr_' | grep -iE 'error|console|fail|lost|crash' | tail -8 | cut -c1-260
}
tap() { # tap a text or description, scrolling down to find it
  for _ in 1 2 3 4 5 6; do
    at=$(dump | python3 .github/smoke/find.py "$1") && { adb shell input tap $at; sleep "${2:-3}"; return; }
    adb shell input swipe 540 1500 540 800 300; sleep 1
  done
  echo "NOT FOUND: $1"; missing=1
}
see() { # scroll down until a text shows
  for _ in 1 2 3 4 5 6; do
    dump | python3 .github/smoke/find.py "$1" >/dev/null && { echo "ok: $1"; return; }
    adb shell input swipe 540 1500 540 800 300; sleep 1
  done
  echo "NOT SHOWN: $1"; missing=1
}
back_up() { for _ in 1 2 3; do adb shell input swipe 540 800 540 1900 150; done; sleep 2; }
expect() {
  for _ in 1 2 3 4 5 6 7 8 9 10; do dump | python3 .github/smoke/find.py "$1" >/dev/null && { echo "ok: $1"; return; }; sleep 2; done
  echo "NOT SHOWN: $1"; missing=1; texts
}

if [ "${PART:-all}" = all ]; then
expect "Next launch"; shot home; see "In orbit now"; see "International Space Station"; expect "Tiangong"; shot home-stations; back_up
tap "News" 4; shot news
tap "Launches" 5; shot launches
tap "Past" 10; shot past
tap "Track" 5; expect "Over the"; shot track
tap "Space stations" 5; expect "Docked now"; shot stations; see "On board"; back_up
tap "Tiangong" 3; expect "Shenzhou"; shot tiangong
tap "Explore in 3D" 45; expect "Next"; shot station3d-tiangong
tap "ISS" 45; expect "International Space Station"; shot station3d
tap "Next" 20; shot station3d-ship # the camera is at a ship, so its port is named
grep -qE 'text="[^"]+ port"' "$OUT/station3d-ship.xml" && echo "ok: port label" || { echo "NOT SHOWN: port label"; missing=1; texts; }
tap "Back" 4
tap "Live map" 4; expect "Whole world"; shot orbit
tap "Track" 3; tap "Who is in space" 5; expect "people in orbit now"; shot crew
tap "Track" 3; tap "Spaceflight Statistics" 5; expect "Launch attempts"; expect "Success rate"; shot statistics
tap "Explore" 3; expect "Solar system"; shot explore
tap "Explore in 3D" 4; expect "James Webb"; shot models
tap "James Webb" 30; expect "Primary mirror"; shot webb; tap "Next" 10; shot webb-mirror
tap "Hubble" 25; expect "Aperture door"; shot hubble; tap "Back" 3
tap "Rovers" 3; tap "Perseverance" 25; expect "Perseverance Landed"; shot rover
adb exec-out screencap | python3 .github/smoke/drawn.py >/dev/null || { echo "NOT SHOWN: the rover"; missing=1; }
tap "Back" 3; tap "Back" 3; tap "Back" 3
tap "Track" 3; tap "Deep Space Network" 15; shot web
fi
# Last, because the numbers on a spacecraft page and the 3D explorer never stop moving, so their text can't be
# read: scroll down slowly (no fling) and tap the big "Open in 3D" picture, then judge by the screen itself.
tap "Explore" 3; tap "Juno" 25
for _ in 1 2; do adb shell input swipe 540 1700 540 800 3000; sleep 2; done
adb exec-out screencap | python3 .github/smoke/drawn.py
adb shell input tap 540 900; sleep 60; adb exec-out screencap -p > "$OUT/juno-3d.png"
# A page that fills the screen is blank when the web view has no height.
adb exec-out screencap | python3 .github/smoke/drawn.py || { echo "NOT SHOWN: the 3D scene"; missing=1; }

adb shell dumpsys gfxinfo "$APP" | grep -E "Total frames|Janky|90th|95th" | head -5
echo "--- crash log"; adb logcat -d -b crash | tail -40 | tee "$OUT/crash.txt"
adb shell pidof "$APP" >/dev/null || { echo "The app is not running"; exit 1; }
grep -q "$APP" "$OUT/crash.txt" && exit 1
# The boxes are hidden, so a freeze of this app has to be read from the log.
adb logcat -d | grep "ANR in $APP" && { echo "The app stopped responding"; exit 1; }
exit $missing
