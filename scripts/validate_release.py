#!/usr/bin/env python3
"""Validate the release commit metadata and extract its changelog notes."""

from __future__ import annotations

import argparse
import re
from pathlib import Path

STABLE_VERSION = re.compile(r"(?:0|[1-9]\d*)\.(?:0|[1-9]\d*)\.(?:0|[1-9]\d*)\Z")
VERSION_SECTION = re.compile(r"## (?P<version>\d+\.\d+\.\d+) - (?P<date>.+)\Z")
TITLE_HEADING = re.compile(r"# Qavlen (?P<version>\d+\.\d+\.\d+) [\u2013-] .+\Z")


def extract_release_notes(version: str, commit_message: str, properties: Path, changelog: Path) -> tuple[str, str]:
    if not STABLE_VERSION.fullmatch(version):
        raise ValueError(f"Not a stable release version: {version}")
    expected_message = f"chore: release {version}"
    if commit_message != expected_message:
        raise ValueError(f"Release commit message must be exactly: {expected_message}")

    property_version = None
    for line in properties.read_text(encoding="utf-8").splitlines():
        if line.startswith("qavlenVersion="):
            property_version = line.partition("=")[2].strip()
            break
    if property_version != version:
        raise ValueError(f"gradle.properties has qavlenVersion={property_version!r}, expected {version}")

    lines = changelog.read_text(encoding="utf-8").splitlines()
    title_match = TITLE_HEADING.fullmatch(lines[0]) if lines else None
    if title_match is None or title_match.group("version") != version:
        raise ValueError(f"CHANGELOG.md must start with a title for Qavlen {version}")
    title = lines[0][2:].strip()

    section_start = None
    for index, line in enumerate(lines):
        match = VERSION_SECTION.fullmatch(line)
        if match and match.group("version") == version:
            if match.group("date").lower() == "unreleased":
                raise ValueError(f"CHANGELOG.md still marks {version} as Unreleased")
            section_start = index + 1
            break
    if section_start is None:
        section_start = 1

    end = next(
        (
            index
            for index in range(section_start, len(lines))
            if (match := VERSION_SECTION.fullmatch(lines[index])) is not None
            and match.group("version") != version
        ),
        len(lines),
    )
    notes = "\n".join(lines[section_start:end]).strip()
    if not notes:
        raise ValueError(f"CHANGELOG.md release section for {version} is empty")
    return title, notes


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--version", required=True)
    parser.add_argument("--commit-message", required=True)
    parser.add_argument("--properties", type=Path, required=True)
    parser.add_argument("--changelog", type=Path, required=True)
    parser.add_argument("--notes-file", type=Path, required=True)
    arguments = parser.parse_args()

    try:
        title, notes = extract_release_notes(
            arguments.version,
            arguments.commit_message,
            arguments.properties,
            arguments.changelog,
        )
    except (OSError, ValueError) as error:
        parser.error(str(error))

    arguments.notes_file.write_text(f"# {title}\n\n{notes}\n", encoding="utf-8")
    print(f"Validated stable release {arguments.version}: {title}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
