"""The call-site rewriter: a class compiled against a stand-in that has the dex-style name maxAge_LRDsOJo ends up calling
the real library's maxAge-LRDsOJo (D8 and dex2jar turn '-' in Kotlin's inline-class names into '_').
Run: python3 -m unittest discover -s tests/patcher   (needs the tools folder from `holo-convert setup`)"""
import os
import shutil
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT))


def tools_dir():
    import json
    s = json.loads((ROOT / "settings.json").read_text()) if (ROOT / "settings.json").exists() else {}
    return Path(s.get("work", ROOT / "work")) / "tools"


class Rewrite(unittest.TestCase):
    def test_dex_style_duration_name(self):
        t = tools_dir()
        if not (t / "asm.jar").exists():
            self.skipTest("run holo-convert setup first")
        base = ROOT / "work" / "patcher-test"
        shutil.rmtree(base, ignore_errors=True)
        (base / "src/okhttp3").mkdir(parents=True)
        (base / "src/x").mkdir(parents=True)
        (base / "src/okhttp3/CacheControl.java").write_text(
            "package okhttp3; public class CacheControl { public static class Builder { public Builder maxAge_LRDsOJo(long d) { return this; } "
            "public Builder keepMe_other(long d) { return this; } } }")
        (base / "src/kotlin").mkdir(parents=True)
        (base / "src/kotlin/Result.java").write_text(
            "package kotlin; public class Result { public static Object constructor_impl(Object o) { return o; } "
            "public static Result box_impl(Object o) { return null; } public static boolean other_impl_not(Object o) { return true; } }")
        (base / "src/kotlin/time").mkdir(parents=True)
        (base / "src/kotlin/time/Duration.java").write_text(
            "package kotlin.time; public class Duration { public static long minus_LRDsOJo(long a, long b) { return a - b; } "
            "public static boolean equals_impl0(long a, long b) { return a == b; } public static long plus_with_underscores(long a, long b) { return a + b; } "
            "public static class Companion { public long getZERO_UwyO8pc() { return 0; } } }")
        (base / "src/x/Caller.java").write_text(
            "package x; public class Caller { public Object go() { okhttp3.CacheControl.Builder b = new okhttp3.CacheControl.Builder(); "
            "kotlin.Result.constructor_impl(b); kotlin.Result.box_impl(b); kotlin.Result.other_impl_not(b); "
            "kotlin.time.Duration.minus_LRDsOJo(1, 2); kotlin.time.Duration.plus_with_underscores(1, 2); kotlin.time.Duration.equals_impl0(1, 2); new kotlin.time.Duration.Companion().getZERO_UwyO8pc(); "
            "return b.maxAge_LRDsOJo(5).keepMe_other(1); } }")
        (base / "classes").mkdir()
        subprocess.run(["javac", "-d", str(base / "classes")] + [str(p) for p in (base / "src").rglob("*.java")], check=True)
        (base / "in").mkdir()
        subprocess.run(["jar", "cf", str(base / "in/t.jar"), "-C", str(base / "classes"), "."], check=True)
        out = base / "out"
        subprocess.run(["java", "-cp", f"{t / 'asm.jar'}:{t / 'asm-commons.jar'}:{t / 'patcher'}", "Patcher", str(base / "in"), str(out)],
                       check=True, capture_output=True)
        p = subprocess.run(["javap", "-c", "-p", "-cp", str(out / "t.jar"), "x.Caller"], capture_output=True, text=True, check=True).stdout
        self.assertIn("maxAge-LRDsOJo", p)
        self.assertNotIn("maxAge_LRDsOJo", p)
        self.assertIn("keepMe_other", p)           # other names with an underscore are left alone
        self.assertIn("kotlin/Result.\"constructor-impl\"", p)     # the same dex rename for kotlin.Result's functions
        self.assertIn("kotlin/Result.\"box-impl\"", p)
        self.assertNotIn("constructor_impl", p)
        self.assertIn("kotlin/time/Duration.\"minus-LRDsOJo\"", p)       # and for kotlin.time.Duration (name + 7 characters)
        self.assertIn("\"getZERO-UwyO8pc\"", p)
        self.assertIn("plus_with_underscores", p)
        self.assertIn("\"equals-impl0\"", p)                              # the "-impl0" form (equals of an inline class)
        self.assertIn("other_impl_not", p)
        shutil.rmtree(base, ignore_errors=True)


if __name__ == "__main__":
    unittest.main()
