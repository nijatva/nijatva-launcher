#!/usr/bin/env python3
"""Move the chosen variant's files to the repository root and delete both variant dirs.

    python3 tools/flatten-variant.py compose|java-view

The variant trees use `_pkg_` where the Java/Kotlin package path goes; this script reads
.copier-answers.yml and substitutes it, so no template path depends on a Jinja filter.
Idempotent: a second run (copier update) finds nothing to move and exits 0.
"""
from __future__ import annotations

import re
import shutil
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
VARIANTS = ("compose", "java-view")
ANSWERS = ROOT / ".copier-answers.yml"


def answer(key: str) -> str:
    m = re.search(rf"^{key}:\s*(.+)$", ANSWERS.read_text(), re.M)
    if not m:
        raise SystemExit(f"flatten-variant: {key} missing from {ANSWERS.name}")
    return m.group(1).strip().strip("'\"")


def main() -> int:
    if len(sys.argv) != 2 or sys.argv[1] not in VARIANTS:
        print(f"usage: flatten-variant.py {'|'.join(VARIANTS)}", file=sys.stderr)
        return 2
    variant = sys.argv[1]
    pkg = answer("package_prefix").replace(".", "/") + "/" + answer("slug")

    src = ROOT / variant
    moved = 0
    if src.is_dir():
        for f in sorted(p for p in src.rglob("*") if p.is_file()):
            rel = f.relative_to(src)
            parts = list(rel.parts)
            if "_pkg_" in parts:
                i = parts.index("_pkg_")
                parts = parts[:i] + pkg.split("/") + parts[i + 1:]
            dst = ROOT.joinpath(*parts)
            dst.parent.mkdir(parents=True, exist_ok=True)
            shutil.move(str(f), str(dst))
            moved += 1

    for v in VARIANTS:
        shutil.rmtree(ROOT / v, ignore_errors=True)

    print(f"flatten-variant: {moved} file(s) from {variant} placed under {pkg}/")
    return 0


if __name__ == "__main__":
    sys.exit(main())
