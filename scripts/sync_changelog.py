#!/usr/bin/env python3
"""Generate the GitBook changelog pages from CHANGELOG.md.

CHANGELOG.md stays the single source. The English and German GitBook pages show the
same entries below a short introduction. `--check` fails when the pages are out of date,
which is how CI and the release verification keep them in sync.
"""

from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[1]

PAGES = {
    "docs/gitbook/en/introduction/changelog.md": (
        "Every release of Qavlen, newest first. This page is generated from `CHANGELOG.md` in the repository.\n"
    ),
    "docs/gitbook/de/einfuhrung/changelog.md": (
        "Alle Releases von Qavlen, das neueste zuerst. Diese Seite wird aus der Datei `CHANGELOG.md` im Repository "
        "erzeugt. Die Einträge sind auf Englisch.\n"
    ),
}

HEADER = "---\nicon: clock-rotate-left\n---\n\n# Changelog\n\n"


def render(changelog: str, introduction: str) -> str:
    lines = changelog.splitlines()
    if not lines or not lines[0].startswith("# Qavlen "):
        raise ValueError("CHANGELOG.md must start with '# Qavlen <version> - <title>'")
    body = "\n".join(lines[1:]).strip("\n")
    if not body.startswith("## "):
        raise ValueError("CHANGELOG.md must continue with a '## <version> - <date>' section")
    return HEADER + introduction + "\n" + body + "\n"


def generate(root: Path = ROOT) -> dict:
    changelog = (root / "CHANGELOG.md").read_text(encoding="utf-8")
    return {name: render(changelog, intro) for name, intro in PAGES.items()}


def main(arguments: list, root: Path = ROOT) -> int:
    expected = generate(root)
    if "--check" in arguments:
        stale = [name for name, text in expected.items()
                 if not (root / name).is_file() or (root / name).read_text(encoding="utf-8") != text]
        for name in stale:
            print("{} is out of date. Run: python3 scripts/sync_changelog.py".format(name), file=sys.stderr)
        return 1 if stale else 0
    for name, text in expected.items():
        (root / name).write_text(text, encoding="utf-8", newline="\n")
        print("Wrote {}".format(name))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
