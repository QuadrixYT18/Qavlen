from pathlib import Path
import tempfile
import unittest
from sync_changelog import PAGES, main, render


class SyncChangelogTest(unittest.TestCase):
    def test_repository_pages_are_current(self):
        self.assertEqual(main(["--check"]), 0)

    def test_title_line_is_dropped_and_entries_are_kept(self):
        page = render("# Qavlen 1.2.3 - Title\n\n## 1.2.3 - 2026-01-01\n\n- A change\n", "Intro\n")
        self.assertIn("# Changelog\n\nIntro\n\n## 1.2.3 - 2026-01-01\n\n- A change\n", page)
        self.assertNotIn("Title", page)

    def test_invalid_changelogs_are_rejected(self):
        with self.assertRaises(ValueError):
            render("Nothing\n", "Intro\n")
        with self.assertRaises(ValueError):
            render("# Qavlen 1.0.0 - T\n\nno section\n", "Intro\n")

    def test_check_detects_drift_and_write_fixes_it(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            (root / "CHANGELOG.md").write_text("# Qavlen 1.0.0 - T\n\n## 1.0.0 - 2026-01-01\n\n- First\n", encoding="utf-8")
            for name in PAGES:
                (root / name).parent.mkdir(parents=True)
            self.assertEqual(main(["--check"], root), 1)
            self.assertEqual(main([], root), 0)
            self.assertEqual(main(["--check"], root), 0)
            (root / "CHANGELOG.md").write_text("# Qavlen 1.0.1 - T\n\n## 1.0.1 - 2026-01-02\n\n- Second\n", encoding="utf-8")
            self.assertEqual(main(["--check"], root), 1)


if __name__ == "__main__":
    unittest.main()
