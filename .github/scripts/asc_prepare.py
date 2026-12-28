#!/usr/bin/env python3
"""asc_prepare.py BUNDLE_ID NAME

Before an App Store upload: registers BUNDLE_ID with Apple if it isn't yet
(so it can be picked when creating the app in App Store Connect), then checks
that an app with that bundle ID exists in App Store Connect. Exits 1 with a
clear message if the app hasn't been created yet.
Env: KEY_ID, ISSUER, KEY_PATH (the App Store Connect API key). Needs PyJWT
and cryptography. Prints no secrets.
"""
import json, os, sys, time, urllib.error, urllib.parse, urllib.request

import jwt

bundle, name = sys.argv[1], sys.argv[2]
token = jwt.encode(
    {"iss": os.environ["ISSUER"], "iat": int(time.time()), "exp": int(time.time()) + 600, "aud": "appstoreconnect-v1"},
    open(os.environ["KEY_PATH"]).read(),
    algorithm="ES256",
    headers={"kid": os.environ["KEY_ID"], "typ": "JWT"},
)


def call(method, path, body=None):
    req = urllib.request.Request(
        "https://api.appstoreconnect.apple.com" + path,
        method=method,
        data=json.dumps(body).encode() if body else None,
        headers={"Authorization": f"Bearer {token}", "Content-Type": "application/json"},
    )
    try:
        with urllib.request.urlopen(req) as r:
            return json.load(r)
    except urllib.error.HTTPError as e:
        sys.exit(f"::error::App Store Connect API {method} {path.split('?')[0]}: HTTP {e.code} {e.read().decode()[:500]}")


q = urllib.parse.quote(bundle)
ids = call("GET", f"/v1/bundleIds?filter[identifier]={q}&limit=200")["data"]
if any(d["attributes"]["identifier"] == bundle for d in ids):
    print(f"Bundle ID {bundle} is registered.")
else:
    call("POST", "/v1/bundleIds", {"data": {"type": "bundleIds", "attributes": {"identifier": bundle, "name": name, "platform": "IOS"}}})
    print(f"Registered bundle ID {bundle} ({name}).")

apps = call("GET", f"/v1/apps?filter[bundleId]={q}")["data"]
if not apps:
    sys.exit(
        f"::error::No app with bundle ID {bundle} in App Store Connect yet. Create it once: "
        f"App Store Connect > Apps > + > New App, platform iOS, name \"{name}\", bundle ID {bundle}, then run this again."
    )
print(f"App Store Connect app: {apps[0]['attributes']['name']} (id {apps[0]['id']}).")
