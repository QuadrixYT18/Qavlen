#!/usr/bin/env python3
"""Prepare repository Markdown links for GitHub's extensionless wiki routes."""

from pathlib import Path
import re
import shutil
import sys

ROOT = Path(__file__).resolve().parents[1]
LINK = re.compile(r"(?<!!)\[([^\]]*)\]\(([^\s)]+)\)")


def wiki_links(content: str, pages: set[str]) -> str:
    def replace(match: re.Match[str]) -> str:
        target = match.group(2)
        page, separator, fragment = target.partition("#")
        if page.endswith(".md") and page[:-3] in pages:
            return f"[{match.group(1)}]({page[:-3]}{separator}{fragment})"
        return match.group(0)

    return LINK.sub(replace, content)


def prepare(destination: Path, source: Path = ROOT / "docs/wiki") -> None:
    if destination.resolve() == source.resolve() or source.resolve() in destination.resolve().parents:
        raise ValueError("The wiki output must be outside the source directory")
    pages = {file.stem for file in source.glob("*.md")}
    shutil.copytree(source, destination, dirs_exist_ok=True)
    for file in destination.glob("*.md"):
        content = file.read_text(encoding="utf-8")
        file.write_text(wiki_links(content, pages), encoding="utf-8", newline="\n")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit("Usage: python3 scripts/prepare_wiki.py OUTPUT_DIRECTORY")
    prepare(Path(sys.argv[1]))
