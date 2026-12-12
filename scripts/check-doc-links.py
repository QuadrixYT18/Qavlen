#!/usr/bin/env python3
"""Check local Markdown links without depending on external network services."""

from __future__ import annotations

import re
import sys
from pathlib import Path
from urllib.parse import unquote, urlsplit


ROOT = Path(__file__).resolve().parents[1]
LINK = re.compile(r"(?<!!)\[[^\]]*\]\((?:<([^>]+)>|([^\s)]+))(?:\s+[^)]*)?\)")
MARKDOWN = tuple(
    path
    for path in ROOT.rglob("*.md")
    if not {".git", "build"}.intersection(path.relative_to(ROOT).parts)
)


def resolve_link(source: Path, raw_target: str) -> Path | None:
    target = unquote(raw_target.strip())
    parsed = urlsplit(target)
    if parsed.scheme or parsed.netloc or not parsed.path:
        return None

    path = (source.parent / parsed.path).resolve()
    if path.suffix == "" and not path.exists():
        wiki_page = path.with_suffix(".md")
        if wiki_page.exists():
            path = wiki_page
    return path


broken: list[str] = []
for source in MARKDOWN:
    content = source.read_text(encoding="utf-8")
    for match in LINK.finditer(content):
        raw_target = match.group(1) or match.group(2)
        target = resolve_link(source, raw_target)
        if target is not None and not target.exists():
            line = content.count("\n", 0, match.start()) + 1
            broken.append(f"{source.relative_to(ROOT)}:{line}: {raw_target}")

if broken:
    print("Broken local Markdown links:", file=sys.stderr)
    print("\n".join(broken), file=sys.stderr)
    raise SystemExit(1)

print(f"Checked local Markdown links in {len(MARKDOWN)} files.")
