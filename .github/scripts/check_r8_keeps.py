#!/usr/bin/env python3
"""Fail the build if R8 renamed or removed a class or field that Gson reads by reflection.

Usage: check_r8_keeps.py mapping.txt 'com.example.Model:field1,field2' ...

R8's mapping.txt lists every class in the release build as
"original.Name -> obfuscated.Name:" followed by its members as
"    type original -> obfuscated". A kept class maps to itself, and so do its
kept fields.
"""
import sys


def parse(path):
    classes = {}
    current = None
    with open(path, encoding="utf-8") as f:
        for line in f:
            if line.startswith("#"):
                continue
            if not line.startswith(" ") and " -> " in line:
                original, renamed = line.rstrip().rstrip(":").split(" -> ")
                current = classes.setdefault(original, {"renamed": renamed, "fields": {}})
            elif current is not None and " -> " in line and "(" not in line:
                left, renamed = line.strip().split(" -> ")
                name = left.split()[-1]
                current["fields"][name] = renamed
    return classes


def main():
    mapping, specs = sys.argv[1], sys.argv[2:]
    classes = parse(mapping)
    problems = []
    for spec in specs:
        cls, _, fields = spec.partition(":")
        info = classes.get(cls)
        if info is None:
            problems.append(f"{cls}: removed by R8")
            continue
        if info["renamed"] != cls:
            problems.append(f"{cls}: renamed to {info['renamed']}")
        for field in filter(None, fields.split(",")):
            got = info["fields"].get(field)
            if got is None:
                problems.append(f"{cls}.{field}: removed by R8")
            elif got != field:
                problems.append(f"{cls}.{field}: renamed to {got}")
    if problems:
        print("R8 broke classes that Gson reads by reflection:")
        print("\n".join("  - " + p for p in problems))
        sys.exit(1)
    print(f"R8 keep check passed for {len(specs)} classes.")


if __name__ == "__main__":
    main()
