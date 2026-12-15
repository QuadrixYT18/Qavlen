#!/usr/bin/env python3
"""Check the physical layout against the published library manifest."""

from pathlib import Path, PurePosixPath
import os
import re
import sys

ROOT = Path(__file__).resolve().parents[1]
EXPECTED_LIBRARY_COUNT = 20


def check(root: Path = ROOT) -> int:
    modules = root / "modules"
    rows = (root / "gradle/library-modules.txt").read_text(encoding="utf-8").splitlines()
    projects, artifacts, directories = set(), set(), set()
    for number, row in enumerate(rows, 1):
        fields = row.split()
        if len(fields) != 3:
            raise ValueError("Manifest line {}: expected project, artifact and directory".format(number))
        project, artifact, directory = fields
        path = PurePosixPath(directory)
        if not re.fullmatch(r"[a-z0-9-]+(?::[a-z0-9-]+)*", project):
            raise ValueError("Invalid project path: {}".format(project))
        if not re.fullmatch(r"qavlen-[a-z0-9-]+", artifact):
            raise ValueError("Invalid artifact: {}".format(artifact))
        if path.is_absolute() or ".." in path.parts or str(path) != directory:
            raise ValueError("Invalid directory: {}".format(directory))
        if project in projects or artifact in artifacts or directory in directories:
            raise ValueError("Duplicate manifest entry on line {}".format(number))
        projects.add(project)
        artifacts.add(artifact)
        directories.add(directory)
        if not (modules / directory / "build.gradle.kts").is_file():
            raise ValueError("Missing build script for {}: {}".format(project, directory))
    actual = set()
    for current, children, files in os.walk(str(modules)):
        children[:] = [name for name in children if name not in {"build", ".gradle", ".kotlin"}]
        if "build.gradle.kts" in files:
            actual.add(Path(current).relative_to(modules).as_posix())
    if actual != directories:
        raise ValueError("Unexpected module directories: {}".format(sorted(actual - directories)))
    if len(projects) != EXPECTED_LIBRARY_COUNT:
        raise ValueError("Expected {} library projects, found {}".format(EXPECTED_LIBRARY_COUNT, len(projects)))
    return len(projects)


if __name__ == "__main__":
    try:
        print("Verified layout for {} Qavlen libraries.".format(check()))
    except (OSError, ValueError) as error:
        print(error, file=sys.stderr)
        sys.exit(1)
