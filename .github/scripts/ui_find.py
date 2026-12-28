#!/usr/bin/env python3
"""Finds a view in a uiautomator dump and prints the centre of its bounds as "x y".

  ui_find.py DUMP.xml text PREFIX     first view whose text or content
                                      description starts with PREFIX (A|B for either)
  ui_find.py DUMP.xml vote            first enabled, clickable tile holding "Player N"

Exits 1 when nothing matches.
"""
import re
import sys
import xml.etree.ElementTree as ET


def centre(node):
    l, t, r, b = map(int, re.findall(r"\d+", node.get("bounds", "")))
    return (l + r) // 2, (t + b) // 2


def main():
    dump, kind = sys.argv[1], sys.argv[2]
    root = ET.parse(dump).getroot()
    for node in root.iter("node"):
        if kind == "text":
            prefixes = sys.argv[3].split("|")
            labels = (node.get("text", ""), node.get("content-desc", ""))
            if any(l.startswith(p) for l in labels for p in prefixes if l):
                print(*centre(node))
                return
        elif kind == "vote":
            if node.get("clickable") != "true" or node.get("enabled") != "true":
                continue
            texts = [n.get("text", "") for n in node.iter("node")]
            if any(re.fullmatch(r"Player \d+", t) for t in texts):
                print(*centre(node))
                return
    sys.exit(1)


main()
