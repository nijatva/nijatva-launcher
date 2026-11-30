#!/usr/bin/env python3
"""Read and verify docs/NIJATVA-SOURCES.lock.yml without needing PyYAML.

    python3 tools/lock.py get nijatva-design      # prints the ref
    python3 tools/lock.py verify --design-dir .design

Exit 0 ok, 1 a problem, 2 setup problem.
"""
from __future__ import annotations

import argparse
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
LOCK = ROOT / "docs" / "NIJATVA-SOURCES.lock.yml"
SHA = re.compile(r"^[0-9a-f]{40}$")
LINE = re.compile(r"^\s*([\w-]+)\s*:\s*\{(.*)\}\s*$")


def entries() -> dict[str, dict[str, str]]:
    if not LOCK.is_file():
        raise SystemExit(f"lock: {LOCK.relative_to(ROOT)} is missing")
    out: dict[str, dict[str, str]] = {}
    for line in LOCK.read_text().splitlines():
        m = LINE.match(line)
        if not m:
            continue
        fields = dict(re.findall(r'([\w-]+)\s*:\s*"?([^",}]+)"?', m.group(2)))
        out[m.group(1)] = {k: v.strip() for k, v in fields.items()}
    return out


def main() -> int:
    ap = argparse.ArgumentParser()
    sub = ap.add_subparsers(dest="cmd", required=True)
    g = sub.add_parser("get")
    g.add_argument("key")
    g.add_argument("--field", default=None)
    v = sub.add_parser("verify")
    v.add_argument("--design-dir", type=Path, default=None)
    args = ap.parse_args()

    data = entries()

    if args.cmd == "get":
        if args.key not in data:
            print(f"lock: {args.key} not in the lock file", file=sys.stderr)
            return 2
        print(data[args.key].get(args.field or "ref") or data[args.key].get("version", ""))
        return 0

    problems = []
    for key in ("nijatva-design", "nijatva-suite", "nijatva-qa"):
        ref = data.get(key, {}).get("ref", "")
        if not SHA.match(ref):
            problems.append(f"{key} is pinned to {ref!r}; a 40-character commit is required")
    for key in ("nijatva-core", "no-gms-check"):
        if not data.get(key, {}).get("version"):
            problems.append(f"{key} has no version")
    if not data.get("nijatva-design", {}).get("icon-set"):
        problems.append("nijatva-design has no icon-set")

    if args.design_dir and args.design_dir.is_dir():
        head = subprocess.run(["git", "-C", str(args.design_dir), "rev-parse", "HEAD"],
                              capture_output=True, text=True).stdout.strip()
        want = data.get("nijatva-design", {}).get("ref", "")
        if head and head != want:
            problems.append(f".design is at {head[:8]} but the lock pins {want[:8]}")

    if problems:
        for p in problems:
            print(f"::error file=docs/NIJATVA-SOURCES.lock.yml::{p}")
        print(f"lock: {len(problems)} problem(s)", file=sys.stderr)
        return 1
    print("lock: 5 sources pinned")
    return 0


if __name__ == "__main__":
    sys.exit(main())
