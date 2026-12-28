#!/usr/bin/env bash
# Shared by screens.sh and store_screenshots.sh (sourced, in the emulator job).
# open_scene SCENE opens the debug build on one of its demo scenes, by default
# with: am start <launcher activity> --es demo SCENE. An app that opens its
# scenes another way defines open_scene in .github/scripts/app_scene.sh.
PKG=$PACKAGE_NAME
component() {
  adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN \
    -c android.intent.category.LAUNCHER "$PKG" | tail -1 | tr -d '\r'
}
# A busy emulator sometimes puts "<app> isn't responding" over everything
# (often the launcher, just after boot). Tap Wait so the app is on top again.
dismiss_anr() {
  adb shell uiautomator dump /sdcard/anr.xml >/dev/null 2>&1 || return 0
  adb pull /sdcard/anr.xml /tmp/anr.xml >/dev/null 2>&1 || return 0
  grep -q "isn't responding" /tmp/anr.xml || return 0
  echo "Dismissing a system \"isn't responding\" dialog"
  local x y
  read -r x y < <(python3 .github/scripts/ui_find.py /tmp/anr.xml text Wait) || return 0
  adb shell input tap "$x" "$y"
  sleep 2
}
open_scene() {
  adb shell am start -S -W -n "$(component)" --es demo "$1" >/dev/null
  sleep 3
  dismiss_anr
}
crashed() {
  if [ -z "$(adb shell pidof "$PKG")" ]; then
    echo "::error::The app crashed in scene $1"
    adb logcat -d -b crash | tail -80
    return 0
  fi
  return 1
}
if [ -f .github/scripts/app_scene.sh ]; then
  . .github/scripts/app_scene.sh
fi
