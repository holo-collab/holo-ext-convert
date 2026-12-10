"""Tests for holoconv.steps APK entry preservation (AndroidManifest.xml and assets/)."""
import sys
import tempfile
import unittest
import zipfile
from pathlib import Path
from unittest import mock

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT))

from holoconv import settings, steps


class DexToJarAssetsTest(unittest.TestCase):
    def test_dex_to_jar_copies_assets_and_manifest(self):
        with tempfile.TemporaryDirectory() as tmp:
            t = Path(tmp)
            apk = t / "ext.apk"
            jar = t / "ext.jar"
            log = t / "build.log"
            with zipfile.ZipFile(apk, "w") as za:
                za.writestr("AndroidManifest.xml", b"manifest-bytes")
                za.writestr("assets/", b"")
                za.writestr("assets/i18n/messages_en.properties", b"hello=world\n")
                za.writestr("assets/synchrony.js", b"console.log(1);")
                za.writestr("res/layout/main.xml", b"<xml/>")

            def fake_run(cmd, timeout, log=None, nice=None):
                with zipfile.ZipFile(jar, "w") as zj:
                    zj.writestr("com/example/Main.class", b"class-bytes")
                return 0, "ok"

            S = settings.load()
            with mock.patch.object(steps, "run", side_effect=fake_run):
                steps.dex_to_jar(S, apk, jar, log)

            with zipfile.ZipFile(jar, "r") as zj:
                names = set(zj.namelist())
                self.assertIn("AndroidManifest.xml", names)
                self.assertIn("assets/i18n/messages_en.properties", names)
                self.assertIn("assets/synchrony.js", names)
                self.assertNotIn("res/layout/main.xml", names)
                self.assertEqual(zj.read("assets/i18n/messages_en.properties"), b"hello=world\n")


if __name__ == "__main__":
    unittest.main()
