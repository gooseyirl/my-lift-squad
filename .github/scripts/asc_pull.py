#!/usr/bin/env python3
"""asc_pull.py BUNDLE_ID LISTING_DIR SCREENSHOT_DIR  (e.g. ios/app-store ios/screenshots)

Downloads the live App Store listing into the repo, so the repo starts from
what is on the store: name, subtitle and privacy URL (app info), and the
description, keywords, promotional text and support URL of the newest
version. The primary locale goes in LISTING_DIR/*.txt, other locales in
LISTING_DIR/<locale>/*.txt. The primary locale's 6.9" (or 6.7"/6.5") iPhone
and 13" iPad screenshots go to SCREENSHOT_DIR/live-iphone and live-ipad, for
comparison with the repo's own (made by "iOS App Store screenshots").
Prints the categories, to copy into .github/app.env. Changes nothing on the store.
Env: KEY_ID, ISSUER, KEY_PATH. Needs PyJWT, cryptography, Pillow.
"""
import io, json, os, pathlib, sys, time, urllib.error, urllib.parse, urllib.request

import jwt
from PIL import Image

bundle, listing, shots = sys.argv[1], pathlib.Path(sys.argv[2]), pathlib.Path(sys.argv[3])
API = "https://api.appstoreconnect.apple.com"


def token():
    now = int(time.time())
    return jwt.encode(
        {"iss": os.environ["ISSUER"], "iat": now, "exp": now + 900, "aud": "appstoreconnect-v1"},
        open(os.environ["KEY_PATH"]).read(), algorithm="ES256", headers={"kid": os.environ["KEY_ID"], "typ": "JWT"},
    )


def get(path):
    req = urllib.request.Request(API + path, headers={"Authorization": f"Bearer {token()}"})
    try:
        with urllib.request.urlopen(req) as r:
            return json.load(r)
    except urllib.error.HTTPError as e:
        sys.exit(f"::error::GET {path.split('?')[0]}: HTTP {e.code} {e.read().decode()[:500]}")


def write(locale, primary, name, value):
    d = listing if locale == primary else listing / locale
    d.mkdir(parents=True, exist_ok=True)
    (d / name).write_text((value or "").strip() + "\n", encoding="utf-8")


apps = get(f"/v1/apps?filter[bundleId]={urllib.parse.quote(bundle)}")["data"]
if not apps:
    sys.exit(f"::error::No app with bundle ID {bundle} in App Store Connect.")
app = apps[0]
primary = app["attributes"]["primaryLocale"]
print(f"App: {app['attributes']['name']} ({app['id']}), primary locale {primary}")

infos = get(f"/v1/apps/{app['id']}/appInfos?include=primaryCategory,primarySubcategoryOne,primarySubcategoryTwo,secondaryCategory")
info = next((i for i in infos["data"] if i["attributes"].get("appStoreState") == "READY_FOR_DISTRIBUTION"), infos["data"][0])
rel = info.get("relationships", {})
cat = {k: (rel.get(k, {}).get("data") or {}).get("id", "") for k in ("primaryCategory", "primarySubcategoryOne", "primarySubcategoryTwo", "secondaryCategory")}
print("Categories for .github/app.env:")
print(f"  ASC_PRIMARY_CATEGORY={cat['primaryCategory']}")
print(f"  ASC_PRIMARY_SUBCATEGORIES={' '.join(x for x in (cat['primarySubcategoryOne'], cat['primarySubcategoryTwo']) if x)}")
print(f"  ASC_SECONDARY_CATEGORY={cat['secondaryCategory']}")
(listing / "categories-from-store.txt").parent.mkdir(parents=True, exist_ok=True)
(listing / "categories-from-store.txt").write_text(json.dumps(cat, indent=1) + "\n")

for loc in get(f"/v1/appInfos/{info['id']}/appInfoLocalizations")["data"]:
    a = loc["attributes"]
    write(a["locale"], primary, "name.txt", a.get("name"))
    write(a["locale"], primary, "subtitle.txt", a.get("subtitle"))
    write(a["locale"], primary, "privacy_url.txt", a.get("privacyPolicyUrl"))
    print(f"{a['locale']}: name, subtitle, privacy URL")

versions = get(f"/v1/apps/{app['id']}/appStoreVersions?filter[platform]=IOS&limit=50")["data"]
live = [v for v in versions if v["attributes"]["appStoreState"] == "READY_FOR_SALE"] or versions
ver = live[0]
print(f"Version {ver['attributes']['versionString']} ({ver['attributes']['appStoreState']})")

for loc in get(f"/v1/appStoreVersions/{ver['id']}/appStoreVersionLocalizations")["data"]:
    a = loc["attributes"]
    for name, key in (("description.txt", "description"), ("keywords.txt", "keywords"),
                      ("promotional_text.txt", "promotionalText"), ("support_url.txt", "supportUrl")):
        write(a["locale"], primary, name, a.get(key))
    print(f"{a['locale']}: description, keywords, promotional text, support URL")
    if a["locale"] != primary:
        continue
    sets = {s["attributes"]["screenshotDisplayType"]: s for s in get(f"/v1/appStoreVersionLocalizations/{loc['id']}/appScreenshotSets")["data"]}
    for folder, kinds in ((shots / "live-iphone", ("APP_IPHONE_67", "APP_IPHONE_65", "APP_IPHONE_61")), (shots / "live-ipad", ("APP_IPAD_PRO_3GEN_129", "APP_IPAD_PRO_129"))):
        s = next((sets[k] for k in kinds if k in sets), None)
        if not s:
            continue
        folder.mkdir(parents=True, exist_ok=True)
        for old in folder.glob("*.png"):
            old.unlink()
        items = get(f"/v1/appScreenshotSets/{s['id']}/appScreenshots")["data"]
        for i, item in enumerate(items, 1):
            asset = item["attributes"].get("imageAsset") or {}
            url = asset.get("templateUrl", "").replace("{w}", str(asset.get("width", 0))).replace("{h}", str(asset.get("height", 0))).replace("{f}", "png")
            if not url:
                continue
            with urllib.request.urlopen(url) as r:
                im = Image.open(io.BytesIO(r.read())).convert("RGB")
            im.save(folder / f"{i:02d}-store.png", "PNG")
        print(f"{s['attributes']['screenshotDisplayType']}: {len(items)} screenshots to {folder}")
print("Done. Nothing was changed on the App Store.")
