#!/usr/bin/env bash
# Installs the previous release, opens it, upgrades to the new release, opens
# that, then does the same from a clean install. Prints any crash.
set -u
PKG=com.gooseco.myliftsquad
launch() {
  adb logcat -c
  adb shell am start -W -n "$PKG/.MainActivity" || true
  sleep 15
  echo "----- crash buffer ($1) -----"
  adb logcat -d -b crash | tee -a crash.txt
  if adb shell pidof "$PKG" >/dev/null; then echo "RESULT $1: running"; else echo "RESULT $1: NOT RUNNING"; fi
}
adb install -r old.apk && launch old-version
adb install -r new.apk && launch upgrade
adb uninstall "$PKG"
adb install new.apk && launch fresh-install
