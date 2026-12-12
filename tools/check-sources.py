#!/usr/bin/env python3
"""
Checks the Kotlin sources for the mistakes this project keeps repeating.

Every rule here exists because the same error shipped more than once:

  * a property and a function with the same JVM signature (11 times)
  * a string resource used in code but never declared (twice)
  * braces that do not balance after a scripted edit (three times)
  * a preference that is declared and written but never read (a dead setting)

Exit code 1 on any finding, so CI stops before Gradle wastes two minutes.
"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
KT = sorted(ROOT.glob("app/src/main/kotlin/**/*.kt"))
RES_DIR = ROOT / "app/src/main/res/values"


def fail(title, lines):
    print(f"\n{title}")
    for line in lines:
        print(f"  {line}")
    return 1


def main():
    problems = 0

    # ---------------------------------------------------------------- brace balance
    unbalanced = []
    for path in KT:
        text = path.read_text()
        opens, closes = text.count("{"), text.count("}")
        if opens != closes:
            unbalanced.append(f"{path.relative_to(ROOT)}: {opens} open, {closes} close")
    if unbalanced:
        problems += fail("Braces do not balance:", unbalanced)

    # ---------------------------------------------------------------- setter clashes
    clashes = []
    for path in KT:
        text = path.read_text()
        props = re.findall(r'\bvar (\w+) by mutable', text)
        generated = {"set" + p[0].upper() + p[1:]: p for p in props}
        for fun, params in re.findall(r'fun (\w+)\(([^)]*)\)', text):
            if fun in generated and not params.strip().endswith("?"):
                clashes.append(
                    f"{path.relative_to(ROOT)}: fun {fun}() collides with var {generated[fun]}"
                )
    if clashes:
        problems += fail("Property and function share a JVM signature:", clashes)

    # ---------------------------------------------------------------- missing strings
    declared = set()
    for res_file in RES_DIR.glob("*.xml"):
        declared |= set(re.findall(r'<string name="([^"]+)"', res_file.read_text()))
    missing = []
    for path in KT:
        for name in re.findall(r'R\.string\.(\w+)', path.read_text()):
            if name not in declared:
                missing.append(f"{path.relative_to(ROOT)}: R.string.{name} is not declared")
    if missing:
        problems += fail("String resources used but not declared:", missing)

    # ---------------------------------------------------------------- dead preferences
    prefs_file = ROOT / "app/src/main/kotlin/com/nijatva/launcher/data/LauncherPrefs.kt"
    if prefs_file.exists():
        text = prefs_file.read_text()
        declared_props = re.findall(r'\bvar (\w+) by mutable', text)
        ui_text = "\n".join(
            p.read_text() for p in KT if p != prefs_file
        )
        dead = [
            f"var {prop} is declared but never read outside LauncherPrefs"
            for prop in declared_props
            if prop not in ui_text
        ]
        if dead:
            problems += fail("Preferences nothing reads:", dead)

    if problems == 0:
        print("check-sources: clean")
        return 0
    print(f"\ncheck-sources: {problems} problem group(s)")
    return 1


if __name__ == "__main__":
    sys.exit(main())
