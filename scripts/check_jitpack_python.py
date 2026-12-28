#!/usr/bin/env python3
"""Keep scripts that JitPack runs compatible with its old Python.

JitPack's build image ships a Python without f-strings (3.5 or older). A script that
uses newer syntax fails there with a SyntaxError, which broke the build of v0.6.4.
This check inspects every Python script that jitpack.yml invokes, and always
scripts/check_module_layout.py, for syntax newer than Python 3.5.
"""

import ast
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ALWAYS_CHECKED = ("scripts/check_module_layout.py",)

# AST node name -> why it is rejected (all of them need Python 3.6 or newer).
FORBIDDEN = {
    "JoinedStr": "f-string",
    "FormattedValue": "f-string",
    "AnnAssign": "variable annotation",
    "NamedExpr": "assignment expression",
}


def invoked_scripts(jitpack: Path) -> list:
    if not jitpack.is_file():
        return []
    found = re.findall(r"\bpython[0-9.]*\s+((?:[\w./-]+/)?[\w.-]+\.py)\b", jitpack.read_text(encoding="utf-8"))
    return sorted(set(found))


def violations(source: str, name: str) -> list:
    tree = ast.parse(source, filename=name)
    problems = []
    for node in ast.walk(tree):
        reason = FORBIDDEN.get(type(node).__name__)
        if reason:
            problems.append("{}:{}: {} needs Python 3.6 or newer".format(name, getattr(node, "lineno", 0), reason))
        if isinstance(node, ast.arguments) and getattr(node, "posonlyargs", None):
            problems.append("{}: positional-only parameters need Python 3.8 or newer".format(name))
    return problems


def check(root: Path = ROOT) -> list:
    scripts = list(ALWAYS_CHECKED) + invoked_scripts(root / "jitpack.yml")
    problems = []
    for relative in sorted(set(scripts)):
        path = root / relative
        if not path.is_file():
            problems.append("jitpack.yml or the guard refers to a missing script: {}".format(relative))
            continue
        problems.extend(violations(path.read_text(encoding="utf-8"), relative))
    return problems


if __name__ == "__main__":
    result = check()
    for line in result:
        print(line, file=sys.stderr)
    if result:
        sys.exit(1)
    print("JitPack-compatible Python scripts verified.")
