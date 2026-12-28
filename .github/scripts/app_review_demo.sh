#!/usr/bin/env bash
# My Lift Squad's review demo hook (run by record_ios_review_demo.sh after
# install): open on the made-up demo squads (Demo in MyLiftSquadApp.swift,
# Debug only, in-memory, no network), since the recorded launch is a tap on
# the Home Screen icon and can't pass -MLSDemo.
set -euo pipefail
xcrun simctl spawn "$UDID" defaults write "$IOS_BUNDLE_ID" MLSDemo squads
