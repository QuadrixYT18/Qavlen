from pathlib import Path
import tempfile
import unittest
from check_module_layout import check


class ModuleLayoutTest(unittest.TestCase):
    def test_repository_layout(self):
        self.assertEqual(check(), 20)

    def test_missing_and_duplicate_entries_are_rejected(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            (root / "gradle").mkdir()
            (root / "modules/core").mkdir(parents=True)
            (root / "modules/core/build.gradle.kts").touch()
            manifest = root / "gradle/library-modules.txt"
            manifest.write_text("core qavlen-core missing\n", encoding="utf-8")
            with self.assertRaisesRegex(ValueError, "Missing build script"):
                check(root)
            manifest.write_text("core qavlen-core core\ncore qavlen-core core\n", encoding="utf-8")
            with self.assertRaisesRegex(ValueError, "Duplicate"):
                check(root)
