"""The publish tool: the default list holds only general-audience entries, the adult ones are a separate list,
and every checksum in both lists matches the staged file (packed and unpacked)."""
import gzip, hashlib, json, os, subprocess, sys, tempfile, unittest

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))


def sha(b):
    return hashlib.sha256(b).hexdigest()


class Publish(unittest.TestCase):
    def stage(self, compress):
        tmp = tempfile.mkdtemp()
        src = os.path.join(tmp, "keiyoushi")
        os.makedirs(src)
        exts = []
        for pkg, nsfw in (("a.one", 0), ("a.two", 1), ("a.three", 0)):
            body = b"\0asm\x01\0\0\0" + pkg.encode() * 50
            open(os.path.join(src, pkg + "-1.wasm"), "wb").write(body)
            exts.append({"name": pkg, "pkg": pkg, "version": "1", "lang": "en", "nsfw": nsfw, "module": pkg + "-1.wasm",
                         "sha256": sha(body), "size": len(body), "runtime": 3})
        json.dump({"format": "holo-wasm-extensions", "version": 1, "extensions": exts}, open(os.path.join(src, "index.json"), "w"))
        stage = os.path.join(tmp, "stage")
        r = subprocess.run([sys.executable, "-I", os.path.join(ROOT, "tools", "publish.py"), "--src", src, "--staging", stage,
                            "--compress", compress, "--exclude-file", os.devnull], capture_output=True, text=True)
        self.assertEqual(r.returncode, 0, r.stderr + r.stdout)
        load = lambda fn: json.load(open(os.path.join(stage, "repo", fn)))["extensions"]
        return stage, load("index.json"), load("index-adult.json")

    def test_adult_entries_are_a_separate_list(self):
        for compress in ("gzip", "none"):
            stage, general, adult = self.stage(compress)
            self.assertEqual(sorted(e["pkg"] for e in general), ["a.one", "a.three"])
            self.assertEqual([e["pkg"] for e in adult], ["a.two"])

    def test_gzip_lists_say_what_the_checksums_cover(self):
        stage, general, adult = self.stage("gzip")
        for e in general + adult:
            packed = open(os.path.join(stage, "assets", os.path.basename(e["module"])), "rb").read()
            self.assertEqual((e["sha256"], e["size"]), (sha(packed), len(packed)), "sha256/size: the file as served")
            self.assertEqual(packed[:2], b"\x1f\x8b")
            unpacked = gzip.decompress(packed)
            self.assertEqual((e["unpacked_sha256"], e["unpacked_size"]), (sha(unpacked), len(unpacked)))
            self.assertEqual(e["encoding"], "gzip")


if __name__ == "__main__":
    unittest.main()
