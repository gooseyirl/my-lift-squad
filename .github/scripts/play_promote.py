#!/usr/bin/env python3
"""Promote a release that is already on one Google Play track to another (e.g. internal -> production).

Play won't accept the same versionCode twice, so moving a tested build to
production means pointing the production track at the existing versionCode
rather than uploading the bundle again.

Usage: play_promote.py PACKAGE FROM_TRACK TO_TRACK ROLLOUT_PERCENT [VERSION_CODE]
Reads the service account key from $PLAY_SERVICE_ACCOUNT_JSON.
"""
import json
import os
import sys

from google.auth.transport.requests import AuthorizedSession
from google.oauth2 import service_account

API = "https://androidpublisher.googleapis.com/androidpublisher/v3/applications"


def check(resp):
    if not resp.ok:
        sys.exit(f"Play API error {resp.status_code}: {resp.text}")
    return resp.json() if resp.text else {}


def main():
    package, from_track, to_track, rollout = sys.argv[1:5]
    wanted = sys.argv[5] if len(sys.argv) > 5 and sys.argv[5] else None
    rollout = float(rollout)

    creds = service_account.Credentials.from_service_account_info(
        json.loads(os.environ["PLAY_SERVICE_ACCOUNT_JSON"]),
        scopes=["https://www.googleapis.com/auth/androidpublisher"],
    )
    session = AuthorizedSession(creds)
    edits = f"{API}/{package}/edits"
    edit = check(session.post(edits))["id"]

    source = check(session.get(f"{edits}/{edit}/tracks/{from_track}"))
    releases = source.get("releases", [])
    candidates = [
        (int(code), release)
        for release in releases
        for code in release.get("versionCodes", [])
    ]
    if not candidates:
        sys.exit(f"No releases on the {from_track} track to promote.")
    if wanted:
        matches = [c for c in candidates if c[0] == int(wanted)]
        if not matches:
            sys.exit(f"versionCode {wanted} isn't on {from_track}: {sorted(c for c, _ in candidates)}")
        code, release = matches[0]
    else:
        code, release = max(candidates, key=lambda c: c[0])

    target = {"versionCodes": [str(code)], "name": release.get("name") or str(code)}
    if release.get("releaseNotes"):
        target["releaseNotes"] = release["releaseNotes"]
    if rollout >= 100:
        target["status"] = "completed"
    else:
        target["status"] = "inProgress"
        target["userFraction"] = rollout / 100

    check(session.put(
        f"{edits}/{edit}/tracks/{to_track}",
        json={"track": to_track, "releases": [target]},
    ))
    check(session.post(f"{edits}/{edit}:commit"))
    print(f"{package}: versionCode {code} ({target['name']}) sent to {to_track} "
          f"at {rollout:g}% rollout. Google reviews it before it goes live.")


if __name__ == "__main__":
    main()
