#!/usr/bin/env bash
# Takes the App Store screenshots in the iOS Simulator, from the Debug build
# (launch argument "$IOS_DEMO_ARG <scene>" opens a demo scene, see the app's
# Demo code). $IOS_STORE_SHOTS lists them in store order as file:scene;
# $IOS_DEVICES says which sets to make (iphone, ipad).
# Output: ios/screenshots/iphone/NN-name.png (6.9" or 6.7" iPhone portrait)
#     and ios/screenshots/ipad/NN-name.png   (13" iPad portrait), RGB, no alpha.
# Needs: APP (path to the .app for the simulator), PY (python with Pillow).
set -euo pipefail
BUNDLE=$IOS_BUNDLE_ID
SCENES=$IOS_STORE_SHOTS
# The store scenes may use their own launch argument (IOS_STORE_ARG).
ARG=${IOS_STORE_ARG:-$IOS_DEMO_ARG}
FIRST_SCENE=${SCENES%% *}; FIRST_SCENE=${FIRST_SCENE#*:}; FIRST_SCENE=${FIRST_SCENE%%,*}
export SHOT_COUNT=$(echo $SCENES | wc -w)
mkdir -p work

# Device types to try, largest iPhones then 13" iPads, newest first, each with
# the newest iOS runtime that supports it (some runtimes are for one device only).
candidates() {
  "$PY" -c '
import json, re, subprocess, sys
kind = sys.argv[1]
data = {}
for what in ("devicetypes", "runtimes"):
    data.update(json.loads(subprocess.check_output(["xcrun", "simctl", "list", "-j", what])))
def nums(s): return [int(x) for x in re.findall(r"\d+", s)]
runtimes = [r for r in data["runtimes"] if r["platform"] == "iOS" and r["isAvailable"]]
pats = [r"iPhone \d+ Pro Max", r"iPhone \d+ Plus"] if kind == "iphone" else [r"iPad Pro 13-inch \(M\d+\)", r"iPad Pro \(12\.9-inch\).*"]
for pat in pats:
    hit = [t for t in data["devicetypes"] if re.fullmatch(pat, t["name"])]
    hit.sort(key=lambda t: nums(t["name"]), reverse=True)
    for t in hit:
        ok = [r for r in runtimes if any(d["identifier"] == t["identifier"] for d in r.get("supportedDeviceTypes", []))]
        if ok:
            r = max(ok, key=lambda r: nums(r["version"]))
            print(t["identifier"] + "|" + t["name"] + "|" + r["identifier"])
' "$1"
}

for kind in ${IOS_DEVICES:-iphone}; do
  done_kind=0
  while IFS='|' read -r -u 3 TYPE NAME RUNTIME; do
    echo "== $kind: trying $NAME on $RUNTIME"
    UDID=$(xcrun simctl create "Store $NAME" "$TYPE" "$RUNTIME") || continue
    # One booted simulator at a time, so "booted" means this one.
    xcrun simctl shutdown all >/dev/null 2>&1 || true
    xcrun simctl boot "$UDID"
    xcrun simctl bootstatus "$UDID" -b >/dev/null
    xcrun simctl status_bar booted override --time 9:41 --batteryState charged --batteryLevel 100 --wifiBars 3 --cellularMode active --cellularBars 4
    xcrun simctl install booted "$APP"
    rm -rf "work/$kind"; mkdir -p "work/$kind"
    # Let the status bar override and the first launch settle.
    xcrun simctl launch booted "$BUNDLE" "$ARG" "$FIRST_SCENE" >/dev/null; sleep 5
    for pair in $SCENES; do
      # file:scene, or file:scene,-Flag,value for extra launch arguments
      file=${pair%%:*}; IFS=, read -r -a args <<< "${pair#*:}"
      xcrun simctl terminate booted "$BUNDLE" 2>/dev/null || true
      xcrun simctl launch booted "$BUNDLE" "$ARG" "${args[@]}" >/dev/null
      sleep 6
      xcrun simctl io booted screenshot --type=png "work/$kind/$file.png" 2>/dev/null
    done
    xcrun simctl terminate booted "$BUNDLE" 2>/dev/null || true
    if "$PY" .github/scripts/ios_store_check.py "$kind" "work/$kind" "ios/screenshots/$kind" "$NAME"; then
      done_kind=1
    fi
    xcrun simctl shutdown "$UDID" || true
    xcrun simctl delete "$UDID" || true
    [ "$done_kind" = 1 ] && break
  done 3< <(candidates "$kind")
  [ "$done_kind" = 1 ] || { echo "::error::No simulator gave an App Store size for $kind"; exit 1; }
done
