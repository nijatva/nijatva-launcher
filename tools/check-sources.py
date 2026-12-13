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

    # ---------------------------------------------------------------- stray top-level code
    # A function that closes too early leaves its remaining statements at file level. Kotlin
    # then reports "unresolved reference" for every local they used, which is how the drawer
    # broke: the CompositionLocalProvider closed one level too high.
    stray = []
    for path in KT:
        depth = 0
        in_signature = False
        previous = ""
        for number, line in enumerate(path.read_text().splitlines(), start=1):
            stripped = line.strip()
            if depth == 0 and stripped:
                # A declaration's parameters run over several lines; those continue it.
                continuation = (
                    in_signature
                    or stripped.startswith(")")
                    or previous.endswith(("=", "->", "+", "&&", "||"))
                )
                allowed = continuation or stripped.startswith((
                    "fun ", "private ", "internal ", "public ", "protected ",
                    "object ", "class ", "interface ", "enum ", "val ", "const ",
                    "typealias ", "@", "//", "/*", "*", "}", "package ", "import ",
                    "sealed ", "abstract ", "data ", "open ",
                ))
                if not allowed:
                    stray.append(f"{path.relative_to(ROOT)}:{number}: {stripped[:60]}")
                if stripped.endswith("(") or (stripped.endswith(",") and "(" in previous):
                    in_signature = True
                if stripped.startswith(")") or stripped.endswith("{"):
                    in_signature = False
            depth += line.count("{") - line.count("}")
            if depth < 0:
                stray.append(f"{path.relative_to(ROOT)}:{number}: closes more than it opens")
                depth = 0
            previous = stripped
    if stray:
        problems += fail("Statements outside any declaration:", stray)

    # ---------------------------------------------------------------- duplicate declarations
    # A scripted edit that appends instead of replacing leaves the file with two copies of
    # itself. Kotlin then reports "conflicting overloads" for every function in it.
    duplicated = []
    for path in KT:
        seen = {}
        scope = ""
        depth = 0
        for number, line in enumerate(path.read_text().splitlines(), start=1):
            stripped = line.strip()
            if depth == 0:
                container = re.match(
                    r'(?:private |internal |public )?(?:open |abstract |sealed |data )?'
                    r'(?:object|class|interface) (\w+)', stripped
                )
                if container:
                    scope = container.group(1)
            # Only a declaration at column 0 is top level; anything indented belongs to a
            # scope, and two objects may each define the same member.
            if not line.startswith((" ", "\t", "}")):
                match = re.match(
                    r'(?:private |internal |public )?(?:suspend )?fun (\w+)\(([^)]*)\)',
                    stripped,
                )
                if match:
                    name = match.group(1)
                    params = " ".join(match.group(2).split())
                    key = f"{scope}.{name}({params})"
                    if key in seen:
                        duplicated.append(
                            f"{path.relative_to(ROOT)}:{number}: {scope + '.' if scope else ''}"
                            f"{name} is defined again (first at line {seen[key]})"
                        )
                    else:
                        seen[key] = number
            depth += line.count("{") - line.count("}")
    if duplicated:
        problems += fail("Duplicate top-level declarations:", duplicated)

    # ---------------------------------------------------------------- experimental APIs
    # combinedClickable is experimental in this Compose version and fails the build without
    # an opt-in somewhere in the file.
    experimental = []
    for path in KT:
        text = path.read_text()
        if "combinedClickable" in text and "ExperimentalFoundationApi" not in text:
            experimental.append(
                f"{path.relative_to(ROOT)}: uses combinedClickable without an opt-in"
            )
    if experimental:
        problems += fail("Experimental API used without an opt-in:", experimental)

    # ---------------------------------------------------------------- cross-package use
    # A symbol declared in one package and used in another needs an import. Without it the
    # compiler reports the use as "unresolved reference" and, worse, every expression built
    # on it as "cannot infer type" — which reads like a dozen errors in a file that has one.
    declared = {}
    for path in KT:
        package = ""
        for line in path.read_text().splitlines():
            if line.startswith("package "):
                package = line.removeprefix("package ").strip()
                break
        for name in re.findall(r'^(?:private |internal |public )?(?:object|class|enum class|sealed class) (\w+)',
                               path.read_text(), re.M):
            declared.setdefault(name, package)

    unimported = []
    for path in KT:
        text = path.read_text()
        package = ""
        for line in text.splitlines():
            if line.startswith("package "):
                package = line.removeprefix("package ").strip()
                break
        imports = {l.removeprefix("import ").strip() for l in text.splitlines() if l.startswith("import ")}
        # Comments are not uses: a name mentioned in a doc line needs no import.
        body = "\n".join(
            line for line in text.splitlines()
            if not line.startswith("import ")
            and not line.strip().startswith(("//", "/*", "*", "/**"))
        )
        for name, home in declared.items():
            if home == package:
                continue
            if not re.search(rf'\b{re.escape(name)}\b', body):
                continue
            # A fully-qualified use, or an import of that exact type, is fine.
            if f"{home}.{name}" in imports or f"{home}.{name}" in body:
                continue
            # A wildcard import of the package covers it too.
            if home in imports or f"{home}.*" in imports:
                continue
            unimported.append(f"{path.relative_to(ROOT)}: uses {name} from {home} without importing it")
    if unimported:
        problems += fail("Symbols used across packages without an import:", unimported)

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

    # ---------------------------------------------------------------- translation parity
    # A string added to values but not to values-hi shows English inside a Hindi screen.
    # Both sides are directories: a language may split its strings over several files, and
    # a check that reads only one of them reports gaps that do not exist.
    base_dir = ROOT / "app/src/main/res/values"
    hi_dir = ROOT / "app/src/main/res/values-hi"
    if base_dir.exists() and hi_dir.exists():
        def names_in(directory):
            found = set()
            for res_file in directory.glob("*.xml"):
                found |= set(re.findall(r'<string name="([^"]+)"', res_file.read_text()))
            return found

        declared_base = names_in(base_dir)
        declared_hi = names_in(hi_dir)

        absent = sorted(declared_base - declared_hi)
        if absent:
            problems += fail(
                "Strings with no Hindi translation:",
                [f"{name} is missing from values-hi/" for name in absent],
            )

        # The same name in two files of one language is a build failure, not a warning.
        doubled = []
        for language_dir in (base_dir, hi_dir):
            seen = {}
            for res_file in sorted(language_dir.glob("*.xml")):
                for name in re.findall(r'<string name="([^"]+)"', res_file.read_text()):
                    if name in seen:
                        doubled.append(
                            f"{language_dir.name}/{res_file.name}: {name} is also in "
                            f"{seen[name]}"
                        )
                    else:
                        seen[name] = res_file.name
        if doubled:
            problems += fail("The same string is declared twice:", doubled)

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
