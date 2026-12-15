#!/usr/bin/env python3
"""Verify that both published BOM formats constrain exactly the Qavlen libraries."""

import json
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

GROUP = "com.github.QuadrixYT18.Qavlen"
MAVEN = {"m": "http://maven.apache.org/POM/4.0.0"}


def verify(version: str, pom_file: Path, module_file: Path) -> None:
    manifest = Path(__file__).resolve().parents[1] / "gradle/library-modules.txt"
    expected = {(GROUP, row.split()[1], version) for row in manifest.read_text(encoding="utf-8").splitlines()}
    pom = ET.parse(pom_file)
    dependencies = pom.findall("m:dependencyManagement/m:dependencies/m:dependency", MAVEN)
    pom_constraints = {
        tuple(dep.findtext("m:" + field, namespaces=MAVEN) for field in ("groupId", "artifactId", "version"))
        for dep in dependencies
    }
    if pom_constraints != expected or len(dependencies) != len(expected):
        raise ValueError(f"BOM POM missing {expected - pom_constraints}; unexpected {pom_constraints - expected}")

    module = json.loads(module_file.read_text(encoding="utf-8"))
    variants = [variant for variant in module["variants"] if "dependencyConstraints" in variant]
    if not variants:
        raise ValueError("BOM module metadata contains no dependency constraints")
    for variant in variants:
        dependencies = variant["dependencyConstraints"]
        constraints = {(dep["group"], dep["module"], dep["version"]["requires"]) for dep in dependencies}
        if constraints != expected or len(dependencies) != len(expected):
            raise ValueError(
                f"BOM {variant['name']} missing {expected - constraints}; unexpected {constraints - expected}"
            )
    print(f"Verified {len(expected)} Qavlen library constraints for {version}.")


if __name__ == "__main__":
    verify(sys.argv[1], Path(sys.argv[2]), Path(sys.argv[3]))
