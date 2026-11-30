#!/usr/bin/env python3
"""Fail when a `uses:` in a workflow is not a 40-character commit SHA.

    python3 tools/check-action-pins.py .github/workflows

Exit 0 clean, 1 an unpinned action, 2 no files.
"""
from __future__ import annotations

import re
import sys
from pathlib import Path

USES = re.compile(r"^\s*(?:-\s*)?uses:\s*(\S+)\s*$")
SHA = re.compile(r"^[\w.-]+/[\w.-]+(?:\.git)?/[^@]+@[0-9a-f]{40}$")
LOCAL = re.compile(r"^\./")


def main() -> int:
    if len(sys.argv) < 2:
        print("usage: check-action-pins.py <dir-or-file> [...]", file=sys.stderr)
        return 2
    targets: list[Path] = []
    for a in sys.argv[1:]:
        p = Path(a)
        targets += [p] if p.is_file() else sorted(p.rglob("*.yml")) + sorted(p.rglob("*.yaml"))
    if not targets:
        print("check-action-pins: no workflow files found", file=sys.stderr)
        return 2

    bad = 0
    for f in targets:
        for n, line in enumerate(f.read_text().splitlines(), 1):
            m = USES.match(line)
            if not m:
                continue
            ref = m.group(1).strip("\"'")
            if LOCAL.match(ref) or ref.startswith("docker://"):
                continue
            if not SHA.match(ref):
                print(f"::error file={f},line={n}::action not pinned to a commit SHA: {ref}")
                bad += 1

    if bad:
        print(f"check-action-pins: {bad} unpinned action(s); see pins/actions.lock.yml", file=sys.stderr)
        return 1
    print(f"check-action-pins: {len(targets)} file(s), every action pinned")
    return 0


if __name__ == "__main__":
    sys.exit(main())
