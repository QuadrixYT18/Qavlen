from pathlib import Path
import tempfile
import unittest
from check_jitpack_python import check, invoked_scripts, violations


class JitpackPythonTest(unittest.TestCase):
    def test_repository_scripts_are_compatible(self):
        self.assertEqual(check(), [])

    def test_f_strings_are_rejected(self):
        self.assertTrue(violations('name = "a"\nprint(f"hello {name}")\n', "x.py"))

    def test_assignment_expressions_and_annotations_are_rejected(self):
        self.assertTrue(violations("if (n := 3):\n    pass\n", "x.py"))
        self.assertTrue(violations("value: int = 3\n", "x.py"))

    def test_old_syntax_passes(self):
        self.assertEqual(violations('print("{}".format(3))\n', "x.py"), [])

    def test_scripts_called_from_jitpack_yml_are_found_and_checked(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            (root / "scripts").mkdir()
            (root / "scripts/check_module_layout.py").write_text("print(1)\n", encoding="utf-8")
            (root / "scripts/other.py").write_text('print(f"{1}")\n', encoding="utf-8")
            (root / "jitpack.yml").write_text("install:\n  - python3 scripts/other.py && ./gradlew build\n", encoding="utf-8")
            self.assertEqual(invoked_scripts(root / "jitpack.yml"), ["scripts/other.py"])
            self.assertTrue(any("other.py" in problem for problem in check(root)))


if __name__ == "__main__":
    unittest.main()
