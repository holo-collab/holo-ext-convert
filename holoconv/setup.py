"""One-time preparation of the tools the converter needs, under the work folder."""
import os
import shutil
import tarfile
from pathlib import Path

from .settings import ROOT
from .util import StepFailed, download, run, sha256_file

ASM_URL = "https://repo.maven.apache.org/maven2/org/ow2/asm/asm/9.8/asm-9.8.jar"
ASM_COMMONS_URL = "https://repo.maven.apache.org/maven2/org/ow2/asm/asm-commons/9.8/asm-commons-9.8.jar"
WASI_URL = "https://github.com/WebAssembly/wasi-sdk/releases/download/wasi-sdk-34/wasi-sdk-34.0-x86_64-linux.tar.gz"


def gradle(args, cwd, timeout, log, S, extra_env=None, online=False):
    cmd = ["./gradlew", "--no-daemon", "-q"] + (["--offline"] if S.gradle_offline and not online else []) + args
    return run(cmd, timeout, cwd=cwd, log=log, nice=S.nice, env=extra_env)


def setup(S, log=print):
    t = S.tools
    t.mkdir(parents=True, exist_ok=True)
    logf = S.work_dir / "logs" / "setup.log"
    # wasi-sdk
    if S.wasi_sdk_dir() is None:
        log("downloading wasi-sdk")
        tgz = t / "wasi-sdk.tar.gz"
        download(WASI_URL, tgz, 900)
        with tarfile.open(tgz) as tf:
            tf.extractall(t, filter="data")
        tgz.unlink()
    log(f"wasi-sdk: {S.wasi_sdk_dir()}")
    # ASM + the call-site rewriter
    asm = t / "asm.jar"
    if not asm.exists():
        download(ASM_URL, asm, 120)
    asm_commons = t / "asm-commons.jar"        # class renaming (ClassRemapper) for the rewriter
    if not asm_commons.exists():
        download(ASM_COMMONS_URL, asm_commons, 120)
    pdir = t / "patcher"
    pdir.mkdir(exist_ok=True)
    rc, out = run(["javac", "-cp", f"{asm}:{asm_commons}", "-d", pdir, ROOT / "tools" / "Patcher.java"], 120, log=logf)
    if rc != 0:
        raise StepFailed("setup", "Patcher did not compile: " + out[-300:])
    # libraries shared by every extension (Maven jars, then rewritten once; again when the rewriter changes)
    shared = t / "libs-patched"
    raw = t / "libs-raw"
    stamp = shared / ".patcher-sha256"
    want = sha256_file(ROOT / "tools" / "Patcher.java")
    if not list(raw.glob("*.jar")):
        work = S.work_dir / "setup-conv"
        shutil.rmtree(work, ignore_errors=True)
        shutil.copytree(ROOT / "shim" / "conv", work)
        shutil.rmtree(raw, ignore_errors=True)
        rc, out = gradle(["-PrawLibs=" + str(raw), "exportLibs"], work, 900, logf, S, online=True)
        shutil.rmtree(work, ignore_errors=True)
        if rc != 0:
            raise StepFailed("setup", "could not fetch the library jars: " + out[-400:])
    if not list(shared.glob("*.jar")) or not stamp.exists() or stamp.read_text() != want:
        shutil.rmtree(shared, ignore_errors=True)
        rc, out = run(["java", "-cp", f"{asm}:{asm_commons}:{pdir}", "Patcher", raw, shared], 300, log=logf)
        if rc != 0:
            raise StepFailed("setup", "Patcher failed on the libraries: " + out[-300:])
        stamp.write_text(want)
    log(f"library jars: {len(list(shared.glob('*.jar')))}")
    # dex2jar
    d2j = t / "dex2jar"
    if not list(d2j.glob("dex-tools*.jar")):
        work = S.work_dir / "setup-d2j"
        shutil.rmtree(work, ignore_errors=True)
        shutil.copytree(ROOT / "shim" / "dex2jar", work)
        rc, out = gradle(["-PoutDir=" + str(d2j), "export"], work, 600, logf, S, online=True)
        shutil.rmtree(work, ignore_errors=True)
        if rc != 0:
            raise StepFailed("setup", "could not fetch dex2jar: " + out[-400:])
    log(f"dex2jar: {[p.name for p in d2j.glob('dex-tools*.jar')]}")
