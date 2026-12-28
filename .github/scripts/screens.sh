#!/usr/bin/env bash
# Runs in the emulator job of screens.yml: installs the debug APK, opens each
# demo scene in $ANDROID_SCENES, screenshots it and prints it as a
# "SHOT <scene> <base64 jpeg>" log line, so it can be read from the job log.
set -u
. .github/scripts/android_scenes.sh
mkdir -p screenshots
adb install -r app-debug.apk
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
failed=0
for scene in $ANDROID_SCENES; do
  adb logcat -c
  open_scene "$scene"
  if crashed "$scene"; then failed=1; continue; fi
  adb exec-out screencap -p > "screenshots/$scene.png"
  python3 - "$scene" <<'PY'
import base64, io, sys
from PIL import Image
scene = sys.argv[1]
im = Image.open(f"screenshots/{scene}.png").convert("RGB")
im = im.resize((im.width // 2, im.height // 2))
buf = io.BytesIO()
im.save(buf, "JPEG", quality=72)
print("SHOT", scene, base64.b64encode(buf.getvalue()).decode())
PY
done
exit $failed
