#!/usr/bin/env bash
# Runs in the emulator job of store-screenshots.yml: takes the Play Store phone
# screenshots from the debug build (the same app as release, plus the demo
# scenes, which set up fixed content). $ANDROID_STORE_SHOTS lists them in
# store order as file:scene, or .github/scripts/app_store_shots.sh takes them.
# Output: android/play/screenshots/phone/NN-name.png at 1080x1920 (9:16), RGB.
set -eu
. .github/scripts/android_scenes.sh
OUT=android/play/screenshots/phone
mkdir -p "$OUT" work
rm -f "$OUT"/*.png

adb install -r app-debug.apk
# 9:16 so Play accepts them (it rejects screens longer than 2:1).
adb shell wm size 1080x1920

# Tidy status bar: fixed clock, full battery, no notifications.
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 2030 >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command network -e wifi show -e level 4 -e mobile hide >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null

shot() {
  adb exec-out screencap -p > "$OUT/$1.png"
  python3 - "$OUT/$1.png" "work/$1.jpg" <<'PY' && echo "SHOT $1 $(base64 -w0 "work/$1.jpg")"
import sys
from PIL import Image
im = Image.open(sys.argv[1]).convert("RGB")
print("size", im.size, file=sys.stderr)
im.save(sys.argv[1])          # Play wants no alpha channel
im.thumbnail((400, 900))
im.save(sys.argv[2], quality=70)
PY
}

if [ -f .github/scripts/app_store_shots.sh ]; then
  # An app whose shots need gestures (drags, taps) takes them itself, with
  # open_scene, shot and crashed from here.
  . .github/scripts/app_store_shots.sh
else
  for pair in $ANDROID_STORE_SHOTS; do
    file=${pair%%:*}; scene=${pair#*:}
    adb logcat -c
    open_scene "$scene"
    if crashed "$scene"; then exit 1; fi
    shot "$file"
  done
fi

adb shell am broadcast -a com.android.systemui.demo -e command exit >/dev/null
adb shell wm size reset
