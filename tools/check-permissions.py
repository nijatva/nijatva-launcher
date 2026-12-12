#!/usr/bin/env python3
"""check-permissions.py - the app's manifest must stay inside its class allow-list.

njqa reports an allow-list violation as a warning; this makes it a failure at
build time, which is what SECURITY-POLICY.md 2.4 and audit line 3 ask for.

    python3 tools/check-permissions.py --manifest app/src/main/AndroidManifest.xml --class utility
"""
from __future__ import annotations

import argparse
import json
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
POLICY = ROOT / "policy" / "app-class-permissions.json"
ANDROID = "{http://schemas.android.com/apk/res/android}"


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--manifest", type=Path, required=True)
    ap.add_argument("--class", dest="app_class", required=True)
    ap.add_argument("--policy", type=Path, default=POLICY)
    args = ap.parse_args()

    policy = json.loads(args.policy.read_text())
    if args.app_class not in policy["allowed"]:
        print(f"check-permissions: unknown app class {args.app_class!r}; "
              f"expected one of {sorted(policy['allowed'])}", file=sys.stderr)
        return 2
    allowed = set(policy["allowed"][args.app_class])
    never = policy["never"]

    root = ET.parse(args.manifest).getroot()
    declared = []
    for el in root.findall("uses-permission") + root.findall("uses-permission-sdk-23"):
        name = el.get(f"{ANDROID}name")
        if name:
            declared.append((name, el.get(f"{ANDROID}maxSdkVersion")))

    problems = []
    for name, max_sdk in declared:
        short = name.rsplit(".", 1)[-1]
        if name in never:
            problems.append(f"{short} is banned for every app: {never[name]}")
        elif name not in allowed:
            problems.append(f"{short} is not in the {args.app_class} allow-list "
                            f"(SECURITY-POLICY.md 2.4 / njqa ALLOWED[{args.app_class!r}])")
        elif max_sdk is None and name.endswith(("READ_EXTERNAL_STORAGE", "WRITE_EXTERNAL_STORAGE")):
            problems.append(f"{short} has no android:maxSdkVersion; "
                            f"it must be capped (READ<=32, WRITE<=28)")

    # The rule comes from the class table, not from a second hardcoded list: a class may hold
    # INTERNET only if its allow-list already names it. browser and media-online do; utility,
    # media, phone, vault and file-manager do not, so they still fail here.
    declares_internet = any(n == "android.permission.INTERNET" for n, _ in declared)
    if declares_internet and "android.permission.INTERNET" not in allowed:
        problems.append("INTERNET is declared but this class does not allow it. "
                        "If the app genuinely needs the network, its class is wrong.")

    if problems:
        for p in problems:
            print(f"::error file={args.manifest}::permission: {p}")
        print(f"check-permissions: {len(problems)} problem(s) for class {args.app_class}", file=sys.stderr)
        return 1

    print(f"check-permissions: {len(declared)} permission(s), all inside the {args.app_class} allow-list")
    return 0


if __name__ == "__main__":
    sys.exit(main())
