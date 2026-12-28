#!/usr/bin/env bash
# Records the App Review demo video (Guideline 2.1) to ios/review-demo.mp4:
# the latest iPhone Pro Max simulator on the newest iOS runtime, clean status
# bar, the video starts on the Home Screen and the ReviewDemoUITests flow
# launches the app and plays through it. Then checks the file: H.264,
# 20 to 35 seconds, under 100 MB, decodes without errors.
#
# Same file in every iOS app repo. Per-app values come from .github/app.env
# (IOS_PROJECT, IOS_BUNDLE_ID, IOS_REVIEW_DEMO_SCHEME) or the environment.
# Optional hook .github/scripts/app_review_demo.sh runs after the app is
# installed, with UDID and IOS_BUNDLE_ID set (e.g. to seed defaults so the
# flow is deterministic). Run from the repo root, on a Mac with Xcode.
set -euo pipefail

if [ -f .github/app.env ]; then
  while IFS='=' read -r k v; do [ -z "${!k:-}" ] && export "$k=$v"; done \
    < <(grep -E '^[A-Z][A-Z0-9_]*=' .github/app.env)
fi
: "${IOS_PROJECT:?set IOS_PROJECT (e.g. MyApp.xcodeproj)}"
: "${IOS_BUNDLE_ID:?set IOS_BUNDLE_ID}"
SCHEME=${IOS_REVIEW_DEMO_SCHEME:-ReviewDemo}
OUT=${REVIEW_DEMO_OUT:-ios/review-demo.mp4}
DERIVED=ios/build/review-demo
WORK=$(mktemp -d)
trap 'rm -rf "$WORK"' EXIT

# Newest iOS runtime and newest iPhone Pro Max, reusing a device if there is one.
read -r RUNTIME DEVTYPE NAME < <(xcrun simctl list -j runtimes devicetypes | python3 -c '
import json, sys
d = json.load(sys.stdin)
rt = max((r for r in d["runtimes"] if r["platform"] == "iOS" and r["isAvailable"]),
         key=lambda r: [int(x) for x in r["version"].split(".")])
types = {t["identifier"]: t["name"] for t in rt["supportedDeviceTypes"]}
pro_max = [i for i, n in types.items() if n.startswith("iPhone") and n.endswith("Pro Max")]
best = max(pro_max or [i for i, n in types.items() if n.startswith("iPhone")],
           key=lambda i: [int(x) for x in "".join(c if c.isdigit() else " " for c in types[i]).split()] or [0])
print(rt["identifier"], best, (types[best] + " " + rt["version"]).replace(" ", "_"))')
UDID=$(xcrun simctl list -j devices | python3 -c '
import json, sys
d = json.load(sys.stdin)["devices"].get(sys.argv[1], [])
print(next((x["udid"] for x in d if x["deviceTypeIdentifier"] == sys.argv[2] and x["isAvailable"]), ""))' "$RUNTIME" "$DEVTYPE")
[ -n "$UDID" ] || UDID=$(xcrun simctl create "Review demo ${NAME//_/ }" "$DEVTYPE" "$RUNTIME")
echo "Simulator: ${NAME//_/ } ($UDID)"

xcrun simctl boot "$UDID" 2>/dev/null || true
xcrun simctl bootstatus "$UDID" -b >/dev/null
open -a Simulator --args -CurrentDeviceUDID "$UDID" 2>/dev/null || true
xcrun simctl status_bar "$UDID" override --time 9:41 --dataNetwork wifi --wifiMode active \
  --wifiBars 3 --cellularMode active --cellularBars 4 --batteryState charged --batteryLevel 100

xcodebuild build-for-testing -quiet -project "ios/$IOS_PROJECT" -scheme "$SCHEME" \
  -configuration Debug -destination "id=$UDID" -derivedDataPath "$DERIVED"
APP=$(find "$DERIVED/Build/Products/Debug-iphonesimulator" -maxdepth 1 -name '*.app' ! -name '*-Runner.app' | head -1)
XCTESTRUN=$(find "$DERIVED/Build/Products" -maxdepth 1 -name '*.xctestrun' | head -1)

# Fresh install, app hook, then one warm-up launch so the recorded launch isn't a cold blank screen.
xcrun simctl terminate "$UDID" "$IOS_BUNDLE_ID" 2>/dev/null || true
xcrun simctl uninstall "$UDID" "$IOS_BUNDLE_ID" || true
xcrun simctl install "$UDID" "$APP"
export UDID IOS_BUNDLE_ID
[ -f .github/scripts/app_review_demo.sh ] && bash .github/scripts/app_review_demo.sh
xcrun simctl launch "$UDID" "$IOS_BUNDLE_ID" >/dev/null; sleep 4
xcrun simctl terminate "$UDID" "$IOS_BUNDLE_ID"

# The test presses Home and creates the ready file; recording starts then.
READY="$WORK/ready"
TEST_RUNNER_DEMO_READY_FILE="$READY" xcodebuild test-without-building -quiet \
  -xctestrun "$XCTESTRUN" -destination "id=$UDID" -resultBundlePath "$WORK/result.xcresult" \
  > "$WORK/test.log" 2>&1 &
TEST_PID=$!
for _ in $(seq 240); do [ -f "$READY" ] || ! kill -0 $TEST_PID 2>/dev/null && break; sleep 0.5; done
[ -f "$READY" ] || { cat "$WORK/test.log"; echo "::error::the demo test never reached the Home Screen"; exit 1; }
rm -f "$OUT"
xcrun simctl io "$UDID" recordVideo --codec=h264 --force "$OUT" 2>"$WORK/rec.log" &
REC_PID=$!
STATUS=0; wait $TEST_PID || STATUS=$?
sleep 0.5
kill -INT $REC_PID; wait $REC_PID || true   # SIGINT so the moov atom is written
xcrun simctl status_bar "$UDID" clear
if [ $STATUS -ne 0 ]; then cat "$WORK/test.log"; echo "::error::ReviewDemoUITests failed"; exit 1; fi

# Check the video.
CODEC=$(ffprobe -v error -select_streams v:0 -show_entries stream=codec_name -of default=nw=1:nk=1 "$OUT")
DUR=$(ffprobe -v error -show_entries format=duration -of default=nw=1:nk=1 "$OUT")
BYTES=$(stat -f%z "$OUT")
# Decodes every frame; fails on a corrupt or unfinished file.
if ffmpeg -v error -err_detect explode -xerror -i "$OUT" -map 0:v -f null - >/dev/null 2>&1; then ERRS=0; else ERRS=1; fi
printf 'Video: %s\n  codec %s, %.1f s, %.1f MB, decodes cleanly: %s\n' "$PWD/$OUT" "$CODEC" "$DUR" "$(echo "$BYTES/1048576" | bc -l)" "$([ $ERRS = 0 ] && echo yes || echo no)"
[ "$CODEC" = h264 ] || { echo "::error::codec is $CODEC, not h264"; exit 1; }
python3 -c "import sys; d=float(sys.argv[1]); sys.exit(0 if 20 <= d <= 35 else 1)" "$DUR" \
  || { echo "::error::duration ${DUR}s is outside 20 to 35 s"; exit 1; }
[ "$BYTES" -lt 104857600 ] || { echo "::error::video is over 100 MB"; exit 1; }
[ "$ERRS" = 0 ] || { echo "::error::video has decode errors"; exit 1; }
