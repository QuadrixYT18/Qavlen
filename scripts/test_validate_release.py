import tempfile
import unittest
from pathlib import Path

from validate_release import extract_release_notes


class ReleaseValidationTest(unittest.TestCase):
    def setUp(self) -> None:
        self.directory = tempfile.TemporaryDirectory()
        root = Path(self.directory.name)
        self.properties = root / "gradle.properties"
        self.changelog = root / "CHANGELOG.md"
        self.properties.write_text("qavlenVersion=0.5.7\n", encoding="utf-8")
        self.changelog.write_text(
            "# Qavlen 0.5.7 - Configuration & Internal Improvements\n\n"
            "## 0.5.7 - 2026-12-13\n\n"
            "- Simplified configuration loading.\n\n"
            "## 0.5.6 - 2026-12-12\n\n"
            "- Added menus.\n",
            encoding="utf-8",
        )

    def tearDown(self) -> None:
        self.directory.cleanup()

    def test_extracts_the_matching_release_section(self) -> None:
        title, notes = extract_release_notes(
            "0.5.7", "chore: release 0.5.7", self.properties, self.changelog
        )
        self.assertEqual("Qavlen 0.5.7 - Configuration & Internal Improvements", title)
        self.assertEqual("- Simplified configuration loading.", notes)

    def test_extracts_top_level_release_notes_before_the_previous_version(self) -> None:
        self.changelog.write_text(
            "# Qavlen 0.5.7 " + chr(0x2013) + " Configuration & Internal Improvements\n\n"
            "Release introduction.\n\n## Changes\n\n- Simplified configuration loading.\n\n"
            "## 0.5.6 - 2026-12-12\n\n- Added menus.\n",
            encoding="utf-8",
        )
        title, notes = extract_release_notes(
            "0.5.7", "chore: release 0.5.7", self.properties, self.changelog
        )
        self.assertIn("Configuration & Internal Improvements", title)
        self.assertIn("- Simplified configuration loading.", notes)
        self.assertNotIn("Added menus", notes)

    def test_rejects_snapshot_versions(self) -> None:
        with self.assertRaisesRegex(ValueError, "stable release version"):
            extract_release_notes(
                "0.5.7-SNAPSHOT", "chore: release 0.5.7-SNAPSHOT", self.properties, self.changelog
            )

    def test_rejects_a_noncanonical_release_commit_message(self) -> None:
        with self.assertRaisesRegex(ValueError, "exactly"):
            extract_release_notes("0.5.7", "chore(release): 0.5.7", self.properties, self.changelog)

    def test_rejects_a_version_mismatch(self) -> None:
        with self.assertRaisesRegex(ValueError, "qavlenVersion"):
            extract_release_notes("0.5.8", "chore: release 0.5.8", self.properties, self.changelog)

    def test_rejects_an_undated_or_unreleased_section(self) -> None:
        self.changelog.write_text(
            "# Qavlen 0.5.7 - Configuration & Internal Improvements\n\n"
            "## 0.5.7 - Unreleased\n\n- Work in progress.\n",
            encoding="utf-8",
        )
        with self.assertRaisesRegex(ValueError, "Unreleased"):
            extract_release_notes("0.5.7", "chore: release 0.5.7", self.properties, self.changelog)


if __name__ == "__main__":
    unittest.main()
