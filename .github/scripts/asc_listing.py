#!/usr/bin/env python3
"""asc_listing.py BUNDLE_ID VERSION LISTING_DIR SCREENSHOT_DIR

Pushes the App Store listing from the repo to App Store Connect, so nothing
is pasted by hand: name, subtitle, privacy policy URL and categories (app
info), description, keywords, promotional text and support URL (the
VERSION being prepared, created if needed), the screenshots (replacing the
6.9" iPhone set, and the 13" iPad set if SCREENSHOT_DIR/../ipad has any) and
a 4+ age rating.

LISTING_DIR holds name.txt, subtitle.txt, description.txt, keywords.txt,
promotional_text.txt, support_url.txt and privacy_url.txt. A locale folder
(LISTING_DIR/de-DE/ etc.) overrides them for that locale; locales without a
folder get the top-level files.
Env: KEY_ID, ISSUER, KEY_PATH; categories from ASC_PRIMARY_CATEGORY,
ASC_PRIMARY_SUBCATEGORIES (space separated, games only) and
ASC_SECONDARY_CATEGORY (see .github/app.env). Needs PyJWT, cryptography.
Prints no secrets.
Optional LISTING_DIR/price.txt: price in euros (Ireland as base territory).
Not covered by Apple's API: App Privacy answers.
"""
import hashlib, json, os, pathlib, sys, time, urllib.error, urllib.parse, urllib.request

import jwt

bundle, version, listing, shots = sys.argv[1], sys.argv[2], pathlib.Path(sys.argv[3]), pathlib.Path(sys.argv[4])
API = "https://api.appstoreconnect.apple.com"
warnings = []


def token():
    now = int(time.time())
    return jwt.encode(
        {"iss": os.environ["ISSUER"], "iat": now, "exp": now + 900, "aud": "appstoreconnect-v1"},
        open(os.environ["KEY_PATH"]).read(), algorithm="ES256", headers={"kid": os.environ["KEY_ID"], "typ": "JWT"},
    )


def call(method, path, body=None, soft=False):
    req = urllib.request.Request(
        path if path.startswith("http") else API + path, method=method,
        data=json.dumps(body).encode() if body is not None else None,
        headers={"Authorization": f"Bearer {token()}", "Content-Type": "application/json"},
    )
    try:
        with urllib.request.urlopen(req) as r:
            raw = r.read()
            return json.loads(raw) if raw else {}
    except urllib.error.HTTPError as e:
        msg = f"{method} {path.split('?')[0]}: HTTP {e.code} {e.read().decode()[:800]}"
        if soft:
            warnings.append(msg)
            print("::warning::" + msg)
            return None
        sys.exit("::error::" + msg)


def text(name, locale=None):
    if locale and (listing / locale / name).exists():
        return (listing / locale / name).read_text().strip()
    return (listing / name).read_text().strip()


q = urllib.parse.quote
apps = call("GET", f"/v1/apps?filter[bundleId]={q(bundle)}")["data"]
if not apps:
    sys.exit(f"::error::No app with bundle ID {bundle} in App Store Connect. Create it first (Apps > + > New App).")
app = apps[0]["id"]
print(f"App: {apps[0]['attributes']['name']} ({app})")

# App info: the one still editable (not READY_FOR_DISTRIBUTION).
infos = call("GET", f"/v1/apps/{app}/appInfos")["data"]
info = next((i for i in infos if i["attributes"].get("appStoreState") != "READY_FOR_DISTRIBUTION"), infos[0])
primary = os.environ.get("ASC_PRIMARY_CATEGORY", "").strip()
if primary:
    subs = os.environ.get("ASC_PRIMARY_SUBCATEGORIES", "").split()
    secondary = os.environ.get("ASC_SECONDARY_CATEGORY", "").strip()
    rel = {"primaryCategory": {"data": {"type": "appCategories", "id": primary}}}
    for key, sub in zip(("primarySubcategoryOne", "primarySubcategoryTwo"), subs):
        rel[key] = {"data": {"type": "appCategories", "id": sub}}
    if secondary:
        rel["secondaryCategory"] = {"data": {"type": "appCategories", "id": secondary}}
    call("PATCH", f"/v1/appInfos/{info['id']}", {"data": {"type": "appInfos", "id": info["id"], "relationships": rel}}, soft=True)
    print(f"Categories: {primary} {' '.join(subs)} {secondary}".strip())

for loc in call("GET", f"/v1/appInfos/{info['id']}/appInfoLocalizations")["data"]:
    call("PATCH", f"/v1/appInfoLocalizations/{loc['id']}", {"data": {"type": "appInfoLocalizations", "id": loc["id"], "attributes": {
        "name": text("name.txt", loc["attributes"]["locale"]), "subtitle": text("subtitle.txt", loc["attributes"]["locale"]),
        "privacyPolicyUrl": text("privacy_url.txt", loc["attributes"]["locale"]),
    }}}, soft=True)
    print(f"App info ({loc['attributes']['locale']}): name, subtitle, privacy URL")

# Age rating: nothing objectionable (4+), only when ASC_AGE_RATING=4+ in .github/app.env.
age = call("GET", f"/v1/appInfos/{info['id']}/ageRatingDeclaration", soft=True) if os.environ.get("ASC_AGE_RATING") == "4+" else None
if age and age.get("data"):
    attrs = {}
    for k, v in age["data"]["attributes"].items():
        if isinstance(v, bool):
            attrs[k] = False
        elif isinstance(v, str) and v in ("NONE", "INFREQUENT_OR_MILD", "FREQUENT_OR_INTENSE", "INFREQUENT", "FREQUENT"):
            attrs[k] = "NONE"
        elif v is None and k.endswith(("Violence", "Themes", "Content", "Humor", "Language", "Substances", "Simulation")):
            attrs[k] = "NONE"
    for k in ("kidsAgeBand", "ageRatingOverride", "koreaAgeRatingOverride"):
        attrs.pop(k, None)
    if call("PATCH", f"/v1/ageRatingDeclarations/{age['data']['id']}", {"data": {"type": "ageRatingDeclarations", "id": age["data"]["id"], "attributes": attrs}}, soft=True) is not None:
        print("Age rating: all none (4+)")

# Price: LISTING_DIR/price.txt holds the price in euros for Ireland (the base
# territory); Apple sets the matching price in every other country.
price_file = listing / "price.txt"
if price_file.exists():
    want = price_file.read_text().strip()
    points, url = [], f"/v1/apps/{app}/appPricePoints?filter[territory]=IRL&limit=200"
    while url:
        page = call("GET", url)
        points += page["data"]
        url = page.get("links", {}).get("next")
    point = next((p for p in points if float(p["attributes"]["customerPrice"]) == float(want)), None)
    if point is None:
        sys.exit(f"::error::No App Store price point of EUR {want} in Ireland")
    sched = call("POST", "/v1/appPriceSchedules", {
        "data": {"type": "appPriceSchedules", "relationships": {
            "app": {"data": {"type": "apps", "id": app}},
            "baseTerritory": {"data": {"type": "territories", "id": "IRL"}},
            "manualPrices": {"data": [{"type": "appPrices", "id": "${price1}"}]},
        }},
        "included": [{"type": "appPrices", "id": "${price1}", "attributes": {"startDate": None},
                      "relationships": {"appPricePoint": {"data": {"type": "appPricePoints", "id": point["id"]}}}}],
    }, soft=True)
    if sched is not None:
        print(f"Price: EUR {want} (Ireland), matching prices elsewhere")

# The version being prepared: reuse an editable one (renaming it), or make it.
editable = ("PREPARE_FOR_SUBMISSION", "DEVELOPER_REJECTED", "REJECTED", "METADATA_REJECTED", "INVALID_BINARY")
versions = call("GET", f"/v1/apps/{app}/appStoreVersions?filter[platform]=IOS&limit=50")["data"]
ver = next((v for v in versions if v["attributes"]["versionString"] == version), None)
if ver is None:
    ver = next((v for v in versions if v["attributes"]["appStoreState"] in editable), None)
    if ver is not None:
        call("PATCH", f"/v1/appStoreVersions/{ver['id']}", {"data": {"type": "appStoreVersions", "id": ver["id"], "attributes": {"versionString": version}}})
        print(f"Renamed version {ver['attributes']['versionString']} to {version}")
    else:
        ver = call("POST", "/v1/appStoreVersions", {"data": {"type": "appStoreVersions", "attributes": {"platform": "IOS", "versionString": version},
            "relationships": {"app": {"data": {"type": "apps", "id": app}}}}})["data"]
        print(f"Created version {version}")
state = ver["attributes"].get("appStoreState")
if state and state not in editable:
    sys.exit(f"::error::Version {version} is {state}, so its listing can't be changed. Run with a new version.")

for loc in call("GET", f"/v1/appStoreVersions/{ver['id']}/appStoreVersionLocalizations")["data"]:
    lid = loc["id"]
    lc = loc["attributes"]["locale"]
    call("PATCH", f"/v1/appStoreVersionLocalizations/{lid}", {"data": {"type": "appStoreVersionLocalizations", "id": lid, "attributes": {
        "description": text("description.txt", lc), "keywords": text("keywords.txt", lc),
        "promotionalText": text("promotional_text.txt", lc), "supportUrl": text("support_url.txt", lc),
    }}})
    print(f"Version {version} ({loc['attributes']['locale']}): description, keywords, promotional text, support URL")

    # Screenshots: replace the 6.9" iPhone set (and the 13" iPad set) with the repo's.
    for display, folder in (("APP_IPHONE_67", shots), ("APP_IPAD_PRO_3GEN_129", shots.parent / "ipad")):
        files = sorted(folder.glob("*.png")) if folder.is_dir() else []
        if not files:
            continue
        sets = call("GET", f"/v1/appStoreVersionLocalizations/{lid}/appScreenshotSets")["data"]
        s = next((x for x in sets if x["attributes"]["screenshotDisplayType"] == display), None)
        if s is None:
            s = call("POST", "/v1/appScreenshotSets", {"data": {"type": "appScreenshotSets", "attributes": {"screenshotDisplayType": display},
                "relationships": {"appStoreVersionLocalization": {"data": {"type": "appStoreVersionLocalizations", "id": lid}}}}})["data"]
        for old in call("GET", f"/v1/appScreenshotSets/{s['id']}/appScreenshots")["data"]:
            call("DELETE", f"/v1/appScreenshots/{old['id']}")
        for f in files:
            data = f.read_bytes()
            shot = call("POST", "/v1/appScreenshots", {"data": {"type": "appScreenshots", "attributes": {"fileName": f.name, "fileSize": len(data)},
                "relationships": {"appScreenshotSet": {"data": {"type": "appScreenshotSets", "id": s["id"]}}}}})["data"]
            for op in shot["attributes"]["uploadOperations"]:
                part = data[op["offset"]:op["offset"] + op["length"]]
                req = urllib.request.Request(op["url"], method=op["method"], data=part,
                                             headers={h["name"]: h["value"] for h in op["requestHeaders"]})
                urllib.request.urlopen(req).read()
            call("PATCH", f"/v1/appScreenshots/{shot['id']}", {"data": {"type": "appScreenshots", "id": shot["id"],
                "attributes": {"uploaded": True, "sourceFileChecksum": hashlib.md5(data).hexdigest()}}})
            print(f"  {display} {f.name}")

print("Done." if not warnings else f"Done, with {len(warnings)} warning(s) above.")
print("Still by hand in App Store Connect: App Privacy answers; a paid app also needs the Paid Apps Agreement.")
