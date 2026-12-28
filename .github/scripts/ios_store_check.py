#!/usr/bin/env python3
"""ios_store_check.py KIND SRC_DIR OUT_DIR DEVICE

Checks the simulator screenshots in SRC_DIR are an App Store portrait size
for KIND (iphone: 6.9" 1320x2868 or 6.7" 1290x2796; ipad: 13" 2064x2752 or
2048x2732), saves them to OUT_DIR as RGB PNGs with no alpha channel, and
prints each as a small base64 JPEG on a "SHOT kind/name ..." line (cloud
sessions can't download artifacts). Exits 1 if the size is wrong.
"""
import base64
import io
import os
import pathlib
import shutil
import sys

from PIL import Image

SIZES = {
    "iphone": {(1320, 2868): '6.9"', (1290, 2796): '6.7"'},
    "ipad": {(2064, 2752): '13"', (2048, 2732): '13"'},
}

kind, src, out, device = sys.argv[1], pathlib.Path(sys.argv[2]), pathlib.Path(sys.argv[3]), sys.argv[4]
files = sorted(src.glob("*.png"))
want = int(os.environ.get("SHOT_COUNT", "5"))
if len(files) != want:
    sys.exit(f"expected {want} screenshots from {device}, got {len(files)}")
images = {}
for f in files:
    im = Image.open(f)
    im.load()
    if im.size not in SIZES[kind]:
        print(f"{device}: {f.name} is {im.size[0]}x{im.size[1]}, not an App Store {kind} size; trying another device")
        sys.exit(1)
    images[f.name] = im

if out.exists():
    shutil.rmtree(out)
out.mkdir(parents=True)
for name, im in images.items():
    had = im.mode
    if im.mode in ("RGBA", "LA", "P"):
        im = im.convert("RGBA")
        flat = Image.new("RGB", im.size, (0, 0, 0))
        flat.paste(im, mask=im.getchannel("A"))
        im = flat
    else:
        im = im.convert("RGB")
    path = out / name
    im.save(path, "PNG")
    check = Image.open(path)
    assert check.mode == "RGB" and check.size in SIZES[kind], (path, check.mode, check.size)
    print(f"OK {path} {check.size[0]}x{check.size[1]} {check.mode} ({SIZES[kind][check.size]} {device}, source mode {had})")
    thumb = check.copy()
    thumb.thumbnail((600, 1300))
    buf = io.BytesIO()
    thumb.save(buf, "JPEG", quality=72)
    print(f"SHOT {kind}/{path.stem} {base64.b64encode(buf.getvalue()).decode()}")
