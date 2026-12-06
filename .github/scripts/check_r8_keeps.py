#!/usr/bin/env python3
"""Fail the build if R8 renamed or removed a class or field that Gson reads by reflection.

Usage: check_r8_keeps.py mapping.txt 'com.example.Model:field1,field2' ...

Reads the files R8 writes next to mapping.txt:
- mapping.txt lists renamed classes and members as "original -> renamed".
  Fields R8 kept under their own name are usually left out of it, so a
  missing field there proves nothing on its own.
- seeds.txt lists everything the -keep rules matched, as "Class: type field".
- usage.txt lists the code R8 removed.
A field passes if it isn't renamed or removed, and seeds.txt or mapping.txt
shows it kept under its own name.
"""
import os
import sys


def parse_mapping(path):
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
                current["fields"][left.split()[-1]] = renamed
    return classes


def parse_seeds(path):
    """Returns {class: set(kept field names)} and the set of kept classes."""
    fields, kept_classes = {}, set()
    if not os.path.exists(path):
        return None, None
    with open(path, encoding="utf-8") as f:
        for line in f:
            line = line.strip()
            if not line:
                continue
            if ": " not in line:
                kept_classes.add(line)
                continue
            cls, member = line.split(": ", 1)
            kept_classes.add(cls)
            if "(" not in member:
                fields.setdefault(cls, set()).add(member.split()[-1])
    return fields, kept_classes


def parse_usage(path):
    """Returns ({class: set(removed field names)}, set of classes removed whole).

    A class line with indented members under it means only those members were
    removed; a class line with nothing under it means the whole class was.
    """
    fields, has_members = {}, set()
    if not os.path.exists(path):
        return fields, set()
    current = None
    with open(path, encoding="utf-8") as f:
        for line in f:
            if not line.strip():
                continue
            if not line.startswith(" "):
                current = line.strip().rstrip(":")
                fields.setdefault(current, set())
            elif current is not None:
                has_members.add(current)
                if "(" not in line:
                    fields[current].add(line.split()[-1])
    return fields, set(fields) - has_members


def main():
    mapping_path, specs = sys.argv[1], sys.argv[2:]
    folder = os.path.dirname(mapping_path)
    classes = parse_mapping(mapping_path)
    seed_fields, seed_classes = parse_seeds(os.path.join(folder, "seeds.txt"))
    removed, removed_classes = parse_usage(os.path.join(folder, "usage.txt"))
    if seed_fields is None:
        print(f"note: no seeds.txt in {folder}: {sorted(os.listdir(folder))}")
        seed_fields, seed_classes = {}, set()

    problems = []
    for spec in specs:
        cls, _, fields = spec.partition(":")
        info = classes.get(cls)
        if cls in removed_classes:
            problems.append(f"{cls}: removed by R8")
            continue
        if info is not None and info["renamed"] != cls:
            problems.append(f"{cls}: renamed to {info['renamed']}")
        if info is None and cls not in seed_classes:
            problems.append(f"{cls}: not kept (missing from mapping.txt and seeds.txt)")
            continue
        for field in filter(None, fields.split(",")):
            mapped = (info or {"fields": {}})["fields"].get(field)
            if field in removed.get(cls, set()):
                problems.append(f"{cls}.{field}: removed by R8")
            elif mapped is not None and mapped != field:
                problems.append(f"{cls}.{field}: renamed to {mapped}")
            elif mapped is None and field not in seed_fields.get(cls, set()):
                problems.append(f"{cls}.{field}: not shown as kept (missing from mapping.txt and seeds.txt)")
    if problems:
        print("R8 broke classes that Gson reads by reflection:")
        print("\n".join("  - " + p for p in problems))
        sys.exit(1)
    print(f"R8 keep check passed for {len(specs)} classes.")


if __name__ == "__main__":
    main()
