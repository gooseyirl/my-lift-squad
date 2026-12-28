#!/usr/bin/env bash
# Runs in the emulator job of launch-check.yml. Installs the release APK
# (over old.apk first, if the run built one), opens it, runs the app's own
# steps from .github/scripts/app_launch_steps.sh if there is one, then a cold
# relaunch, and records any crash in crash.txt.
# Screenshots go to screenshots/ and into the log as "SHOT <name> <base64>".
# app_launch_steps.sh can use: shot NAME, check NAME, dump, tap_text "Text|Other",
# and set FAILED=1 to fail the run.
set -u
PKG=$PACKAGE_NAME
FAILED=0
mkdir -p screenshots
shot() {
  adb exec-out screencap -p > "screenshots/$1.png" || return 0
  python3 - "screenshots/$1.png" "screenshots/$1.jpg" <<'PY' && echo "SHOT $1 $(base64 -w0 "screenshots/$1.jpg")"
import sys
from PIL import Image
im = Image.open(sys.argv[1]).convert("RGB")
im.thumbnail((400, 900))
im.save(sys.argv[2], quality=70)
PY
}
check() {
  echo "----- crash buffer ($1) -----"
  adb logcat -d -b crash | tee -a crash.txt
  if adb shell pidof "$PKG" >/dev/null; then echo "RESULT $1: running"; else echo "RESULT $1: NOT RUNNING"; FAILED=1; fi
}
dump() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb pull /sdcard/ui.xml ui.xml >/dev/null 2>&1 || true
  # A busy emulator sometimes puts "<app> isn't responding" (often the
  # launcher) over the app: tap Wait and look again.
  if grep -q "isn't responding" ui.xml 2>/dev/null && P=$(python3 .github/scripts/ui_find.py ui.xml text Wait); then
    echo "Dismissing a system \"isn't responding\" dialog"
    adb shell input tap $P
    sleep 2
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
    adb pull /sdcard/ui.xml ui.xml >/dev/null 2>&1 || true
  fi
}
# tap_text "Start" taps the first view whose text (or description) starts with it.
tap_text() {
  dump
  if P=$(python3 .github/scripts/ui_find.py ui.xml text "$1"); then
    adb shell input tap $P
    sleep 1.5
  else
    echo "No view with text $1"
    return 1
  fi
}
# The launcher activity, e.g. com.example/.MainActivity
component() {
  adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN \
    -c android.intent.category.LAUNCHER "$PKG" | tail -1 | tr -d '\r'
}
launch() {
  adb logcat -c
  adb shell am start -W -n "$(component)" || true
  sleep "${1:-8}"
  dump
}

adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0

if [ -f old.apk ]; then
  adb install -r old.apk
  launch 10; shot old-version; check old-version
  adb install -r new.apk
  launch 10; shot upgrade; check upgrade
  adb uninstall "$PKG"
fi

adb install -r new.apk
launch 8
shot launch
check launch

if [ -f .github/scripts/app_launch_steps.sh ]; then
  . .github/scripts/app_launch_steps.sh
fi

adb shell am force-stop "$PKG"
launch 6
shot relaunch
check relaunch
exit $FAILED
