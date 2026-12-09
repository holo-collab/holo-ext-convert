"""Where things are and how long steps may take. Paths come from settings.json (next to this
folder's parent), then environment variables; nothing is hard-wired."""
import json
import os
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

DEFAULTS = {
    "work": str(ROOT / "work"),
    "out": str(ROOT / "out"),
    "wasi_sdk": "",          # folder of wasi-sdk (has bin/clang); empty = work/tools/wasi-sdk*
    "app_crate": "",         # crates/ext-wasm of the app's source (for the check runner)
    "jobs": 6,
    "max_heap": 32,         # the module's Java heap limit in MB (TeaVM maxHeapSize)
    "nice": 10,
    "gradle_offline": True,
    # time limits in seconds
    "t_download": 180,
    "t_dex2jar": 120,
    "t_prepare": 180,
    "t_teavm": 900,
    "t_clang": 900,
    "t_check": 90,
    "t_live": 60,
    "min_free_gb": 60,
}
ENV = {
    "work": "HOLO_WORK", "out": "HOLO_OUT", "wasi_sdk": "HOLO_WASI_SDK",
    "app_crate": "HOLO_APP_CRATE", "jobs": "HOLO_JOBS", "max_heap": "HOLO_MAX_HEAP",
}


class Settings(dict):
    def __getattr__(self, k):
        try:
            return self[k]
        except KeyError:
            raise AttributeError(k)

    @property
    def work_dir(self):
        return Path(self["work"])

    @property
    def out_dir(self):
        return Path(self["out"])

    @property
    def tools(self):
        return self.work_dir / "tools"

    def wasi_sdk_dir(self):
        if self["wasi_sdk"]:
            return Path(self["wasi_sdk"])
        found = sorted(self.tools.glob("wasi-sdk*"))
        return found[-1] if found else None

    def runner_bin(self):
        return ROOT / "runner" / "target" / "release" / "holo-check"


def load():
    s = Settings(DEFAULTS)
    f = ROOT / "settings.json"
    if f.exists():
        s.update(json.loads(f.read_text()))
    for k, e in ENV.items():
        if os.environ.get(e):
            s[k] = int(os.environ[e]) if k in ("jobs", "max_heap") else os.environ[e]
    return s
