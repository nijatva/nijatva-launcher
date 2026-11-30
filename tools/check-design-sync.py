#!/usr/bin/env python3
"""check-design-sync.py - fail when a generated app's copied design files drift
from nijatva-design at the commit pinned in docs/NIJATVA-SOURCES.lock.yml.

Exit codes: 0 in sync - 1 drift - 2 setup problem (missing ref, missing dir).

    python3 tools/check-design-sync.py --design-dir .design
    python3 tools/check-design-sync.py --design-dir .design --write   # repair, never in CI
"""
from __future__ import annotations

import argparse
import difflib
import json
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
LOCK = ROOT / "docs" / "NIJATVA-SOURCES.lock.yml"
MAP = ROOT / "tools" / "design-map.json"


def die(msg: str) -> None:
    print(f"check-design-sync: {msg}", file=sys.stderr)
    sys.exit(2)


def lock_value(key: str, field: str) -> str:
    """Read one field of one source line, without needing PyYAML.

    sources:
      nijatva-design: { ref: "<40-hex>", icon-set: "clock" }
    """
    if not LOCK.is_file():
        die(f"{LOCK.relative_to(ROOT)} is missing")
    m = re.search(rf"^\s*{re.escape(key)}\s*:\s*\{{(.*)\}}\s*$", LOCK.read_text(), re.M)
    if not m:
        die(f"{key} not found in {LOCK.relative_to(ROOT)}")
    v = re.search(rf"\b{re.escape(field)}\s*:\s*\"?([0-9A-Za-z._-]+)\"?", m.group(1))
    if not v:
        die(f"{key}.{field} not found in {LOCK.relative_to(ROOT)}")
    return v.group(1)


def norm(text: str) -> str:
    """Compare meaning, not trailing bytes: LF endings, no trailing blank lines."""
    return "\n".join(line.rstrip() for line in text.replace("\r\n", "\n").split("\n")).rstrip("\n") + "\n"


def pairs(design: Path, icon_set: str) -> list[tuple[Path, Path]]:
    """The exact (design source, app copy) pairs this app must hold."""
    spec = json.loads(MAP.read_text())
    out = [(design / s, ROOT / d) for s, d in spec["files"]]
    for s, d in spec["icon"]:
        out.append((design / "icons" / icon_set / s, ROOT / d))
    return out


def string_keys(path: Path) -> dict[str, str]:
    """Every translatable entry, keyed so strings and plurals cannot collide.

    nijatva-design ships 40 <string> keys and one <plurals> (nj_items_selected);
    a plurals entry is compared by its per-quantity text, not just by its name.
    """
    out: dict[str, str] = {}
    for el in ET.parse(path).getroot():
        name = el.get("name")
        if el.tag == "string":
            out[f"string:{name}"] = (el.text or "")
        elif el.tag == "plurals":
            out[f"plurals:{name}"] = ";".join(
                f"{i.get('quantity')}={i.text or ''}" for i in el.findall("item"))
    return out


def compare_strings(src: Path, dst: Path) -> list[str]:
    """Keys must match exactly. A missing key is drift; an extra key is drift,
    because a design string removed upstream is a string the app should lose too."""
    want, have = string_keys(src), string_keys(dst)
    problems = []
    for key in sorted(set(want) - set(have)):
        problems.append(f"missing {key.split(':', 1)[0]} {key.split(':', 1)[1]}")
    for key in sorted(set(have) - set(want)):
        problems.append(f"{key.split(':', 1)[0]} {key.split(':', 1)[1]} is not in nijatva-design")
    for key in sorted(set(want) & set(have)):
        if want[key] != have[key]:
            problems.append(f"{key.split(':', 1)[0]} {key.split(':', 1)[1]} differs: "
                            f"design {want[key]!r} vs app {have[key]!r}")
    return problems


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--design-dir", type=Path, required=True, help="checkout of nijatva-design at the pinned ref")
    ap.add_argument("--write", action="store_true", help="copy design files over the app's copies")
    ap.add_argument("--quiet", action="store_true")
    args = ap.parse_args()

    design: Path = args.design_dir.resolve()
    if not (design / "tokens" / "tokens.json").is_file():
        die(f"{design} does not look like nijatva-design (no tokens/tokens.json)")

    ref = lock_value("nijatva-design", "ref")
    if ref == "main" or not re.fullmatch(r"[0-9a-f]{40}", ref):
        die(f"nijatva-design ref in the lock file is {ref!r}; pin a 40-character commit, not a branch")
    icon_set = lock_value("nijatva-design", "icon-set")

    drifted: list[tuple[Path, str, str]] = []
    missing = 0

    for src, dst in pairs(design, icon_set):
        rel = dst.relative_to(ROOT)
        if not src.is_file():
            drifted.append((rel, "source missing in nijatva-design",
                            f"nijatva-design@{ref[:8]} has no {src.relative_to(design)}"))
            missing += 1
            continue
        if not dst.is_file():
            if args.write:
                dst.parent.mkdir(parents=True, exist_ok=True)
                dst.write_text(norm(src.read_text()))
                continue
            drifted.append((rel, "missing in the app",
                            f"design has {src.relative_to(design)}; the app has no {rel}"))
            missing += 1
            continue
        if src.suffix == ".xml" and dst.name.startswith("nj_strings"):
            if args.write:
                dst.write_text(norm(src.read_text()))
                continue
            problems = compare_strings(src, dst)
            if problems:
                head = problems[0]
                more = f" (+{len(problems) - 1} more key problem(s))" if len(problems) > 1 else ""
                drifted.append((rel, head + more, "\n".join(problems)))
            continue
        want, have = norm(src.read_text()), norm(dst.read_text())
        if want == have:
            continue
        if args.write:
            dst.write_text(want)
            continue
        diff = list(difflib.unified_diff(have.splitlines(), want.splitlines(),
                                         fromfile=str(rel),
                                         tofile=f"nijatva-design@{ref[:8]}/{src.relative_to(design)}", n=1))
        drifted.append((rel, "content differs", "\n".join(diff[:20])))

    if args.write:
        print(f"check-design-sync: repaired {len(drifted)} file(s) from nijatva-design@{ref[:8]}")
        return 0

    if not drifted:
        if not args.quiet:
            print(f"design in sync with nijatva-design@{ref[:8]} "
                  f"(icon set: {icon_set}, {len(pairs(design, icon_set))} files)")
        return 0

    for rel, headline, detail in drifted:
        # A GitHub annotation, so the failure lands on the file in the PR view.
        print(f"::error file={rel},line=1::design drift in {rel}: {headline}")
        print(f"\n--- {rel}\n{detail}\n")

    print(f"check-design-sync: {len(drifted)} file(s) differ from nijatva-design@{ref[:8]}; "
          f"{missing} missing. Run: python3 tools/check-design-sync.py --design-dir .design --write",
          file=sys.stderr)
    return 1


if __name__ == "__main__":
    sys.exit(main())
