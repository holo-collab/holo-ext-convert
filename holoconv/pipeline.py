"""Converts one extension: download, (dex -> jar), prepare, TeaVM, clang, load check."""
import functools
import hashlib
import json
import os
import shutil
import subprocess
import time
from pathlib import Path

from . import steps
from .repos import REPOS, Ext
from .settings import ROOT
from .util import StepFailed, download, rmtree, run, sha256_file

RUNTIME = 4          # optional script evaluation through the app host
BUILD = "exnref"     # exception encoding (the app's interpreter runs this one)


def _uleb128(data, pos):
    val = shift = 0
    while pos < len(data):
        b = data[pos]
        pos += 1
        val |= (b & 0x7F) << shift
        if not (b & 0x80):
            return val, pos
        shift += 7
    raise ValueError("truncated uleb128")


def wasm_imports(data: bytes):
    """Yields (module, name) pairs from a WebAssembly binary's import section (id 2)."""
    if data[:8] != b"\x00asm\x01\x00\x00\x00":
        return
    pos = 8
    while pos < len(data):
        sec_id = data[pos]
        pos += 1
        sec_len, pos = _uleb128(data, pos)
        sec_end = pos + sec_len
        if sec_id == 2:
            count, p = _uleb128(data, pos)
            for _ in range(count):
                mlen, p = _uleb128(data, p)
                mod = data[p:p + mlen].decode("utf-8", "replace")
                p += mlen
                nlen, p = _uleb128(data, p)
                name = data[p:p + nlen].decode("utf-8", "replace")
                p += nlen
                kind = data[p]
                p += 1
                if kind == 0:
                    _, p = _uleb128(data, p)
                elif kind == 1:
                    p += 1
                    has_max = data[p]
                    p += 1
                    _, p = _uleb128(data, p)
                    if has_max:
                        _, p = _uleb128(data, p)
                elif kind == 2:
                    has_max = data[p]
                    p += 1
                    _, p = _uleb128(data, p)
                    if has_max:
                        _, p = _uleb128(data, p)
                elif kind == 3:
                    p += 2
                elif kind == 4:
                    p += 1
                    _, p = _uleb128(data, p)
                yield mod, name
            return
        pos = sec_end


def runtime_for_wasm(data: bytes) -> int:
    """Marks modules importing host image buffers (`holo.img`) as runtime 5; leaves others at 4."""
    return 5 if any(m == "holo" and n == "img" for m, n in wasm_imports(data)) else RUNTIME


@functools.lru_cache(maxsize=None)
def converter_id():
    """Identifies what decides the module's content: the stand-ins and glue (shim/) and the rewriter (tools/).
    A change here makes --only-changed convert everything again."""
    h = hashlib.sha256()
    files = [p for d in ("shim", "tools") for p in sorted((ROOT / d).rglob("*"))
             if p.is_file() and "__pycache__" not in p.parts and p.suffix not in (".pyc",)]
    for p in files:
        h.update(str(p.relative_to(ROOT)).encode())
        h.update(p.read_bytes())
    return h.hexdigest()[:12]


def tool_versions(S):
    def first(cmd):
        try:
            return subprocess.run(cmd, capture_output=True, text=True, timeout=20).stdout.strip().splitlines()[0]
        except Exception:
            return "unknown"
    sdk = S.wasi_sdk_dir()
    return {
        "teavm": "0.17.1", "kotlin": "2.4.10", "okhttp": "5.4.0",
        "wasi_sdk": (sdk / "VERSION").read_text().splitlines()[0] if sdk and (sdk / "VERSION").exists() else "unknown",
        "java": first(["java", "-version"]) if False else "21",
    }


def check_module(S, wasm, live=False, lang=None, log=None):
    """Runs the check runner on a module. Returns its JSON answer (a dict)."""
    exe = S.runner_bin()
    if not exe.exists():
        raise StepFailed("module_load", "the check runner is not built (run setup)")
    cmd = [exe, wasm] + (["--live-popular"] if live else []) + (["--lang", lang] if lang else [])
    rc, out = run(cmd, S.t_live + S.t_check if live else S.t_check, log=log, nice=S.nice)
    if rc is None:
        return {"stage": "timeout", "error": f"the check took more than {S.t_check} s"}
    try:
        return json.loads(out.strip().splitlines()[-1])
    except Exception:
        return {"stage": "crash", "error": f"the check runner ended with {rc}: {out[-300:]}"}


def classify_check(res):
    """Failure (category, detail) of a check result, or None when the module answered version and sources."""
    st = res.get("stage")
    if st == "ok":
        return None
    if st in ("load",):
        return "module_load", res.get("error", "")
    if st in ("version", "sources", "timeout", "crash"):
        return "module_trap", f"{st}: {res.get('error', '')}"
    return "module_trap", str(res)


def input_files(S, ext, ddir, timings, log):
    """Downloads the extension's files; returns (apk path, jar path or None)."""
    ddir.mkdir(parents=True, exist_ok=True)
    t = time.time()
    apk = ddir / f"{ext.pkg}-{ext.version}.apk"
    jar = ddir / f"{ext.pkg}-{ext.version}.jar"
    repo = REPOS[ext.repo]
    if not ext.apk_url:
        raise StepFailed("download", "the index gives no package address")
    if not apk.exists():
        download(ext.apk_url, apk, S.t_download)
    if repo.has_jar and ext.jar_url and not jar.exists():
        download(ext.jar_url, jar, S.t_download)
    timings["download"] = round(time.time() - t, 1)
    return apk, (jar if repo.has_jar and ext.jar_url else None)


def convert_ext(S, ext: Ext, out_repo: Path, keep_build=False):
    """Converts [ext]; writes the module into [out_repo]. Returns the record (a dict)."""
    t_all = time.time()
    rec = {"pkg": ext.pkg, "name": ext.name, "version": ext.version, "code": ext.code, "repo": ext.repo,
           "status": "failed", "category": None, "detail": None, "seconds": {}, "converter": converter_id()}
    bdir = S.work_dir / "build" / ext.repo / ext.pkg
    log = S.work_dir / "logs" / ext.repo / f"{ext.pkg}.log"
    log.parent.mkdir(parents=True, exist_ok=True)
    log.write_text("")
    timings = rec["seconds"]
    try:
        rmtree(bdir)
        bdir.mkdir(parents=True)
        apk, jar = input_files(S, ext, S.work_dir / "downloads" / ext.repo, timings, log)
        rec["input_sha256"] = sha256_file(apk)
        rec["apk_bytes"] = apk.stat().st_size
        if jar is None:
            t = time.time()
            jar = apk.with_suffix(".jar")     # kept next to the package: small, and the scan reads it
            steps.dex_to_jar(S, apk, jar, log)
            timings["dex2jar"] = round(time.time() - t, 1)
            rec["jar_from"] = "dex2jar"
        else:
            rec["jar_from"] = "repository"
        rec["jar_bytes"] = jar.stat().st_size
        t = time.time()
        info = steps.prepare(S, jar, bdir, log, anime=REPOS[ext.repo].kind == "anime")
        timings["prepare"] = round(time.time() - t, 1)
        rec.update(info)
        t = time.time()
        csrc, pruned = steps.teavm(S, bdir, ext.pkg.rsplit(".", 1)[-1], log)
        rec["type_table_rows_dropped"] = pruned
        timings["teavm"] = round(time.time() - t, 1)
        rec["c_bytes"] = sum(p.stat().st_size for p in csrc.rglob("*") if p.is_file())
        t = time.time()
        tmp = bdir / "module.wasm"
        steps.wasm(S, csrc, tmp, log)
        timings["clang"] = round(time.time() - t, 1)
        t = time.time()
        res = check_module(S, tmp, log=log)
        timings["check"] = round(time.time() - t, 1)
        bad = classify_check(res)
        if bad:
            raise StepFailed(*bad)
        # Good: keep the module under its list name.
        out_repo.mkdir(parents=True, exist_ok=True)
        name = f"{ext.pkg}-{ext.version}.wasm"
        part = out_repo / (name + ".part")
        shutil.copyfile(tmp, part)
        os.replace(part, out_repo / name)
        data = (out_repo / name).read_bytes()
        srcs = [{"id": s["id"], "name": s["name"], "lang": s["lang"]} for s in res["sources"]]
        rec["module"] = name
        rec["module_bytes"] = len(data)
        rec["load_ms"] = res.get("ms_since_start")
        rec["sources_match_repository"] = sorted(s["id"] for s in srcs) == sorted(str(s["id"]) for s in ext.sources)
        rec["entry"] = {
            "name": ext.name, "pkg": ext.pkg, "version": ext.version, "code": ext.code, "lang": ext.lang,
            "nsfw": ext.nsfw, "module": name, "sha256": hashlib.sha256(data).hexdigest(), "size": len(data),
            "icon": ext.icon, "runtime": runtime_for_wasm(data), "build": BUILD, "sources": srcs,
        }
        if REPOS[ext.repo].kind == "anime":
            rec["entry"]["kind"] = "anime"
        rec["status"] = "ok"
    except StepFailed as e:
        rec["category"], rec["detail"] = e.category, e.detail
        if hasattr(e, "missing"):
            rec["missing"] = e.missing
    except Exception as e:  # a bug in the converter must not stop a run
        rec["category"], rec["detail"] = "prepare", f"converter error: {type(e).__name__}: {e}"
    rec["seconds"]["total"] = round(time.time() - t_all, 1)
    if not keep_build:
        rmtree(bdir)
    return rec
