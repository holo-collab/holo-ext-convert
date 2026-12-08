"""Builds the stand-in self-test module and runs it offline through the check runner.

The test source (tests/selftest/*.kt) is a tiny fake extension whose "popular" answer is the list of
checks, one title per check: "PASS name" or "FAIL name: reason". The same source also runs on a normal
JVM (gradle jvmRun) where the real JDK classes answer, which checks the expected values themselves."""
import json
import shutil
import subprocess

from . import steps
from .settings import ROOT
from .util import StepFailed, rmtree
from .util import run as run_cmd


def prepare(S, as_jar):
    """Copies the shim and the test source into work/selftest. as_jar: the tests are a source set of their own
    (built into a jar, rewritten by the call-site rewriter like a real extension); otherwise part of the module."""
    bdir = S.work_dir / "selftest"
    rmtree(bdir)
    conv = bdir / "conv"
    shutil.copytree(ROOT / "shim" / "conv", conv, ignore=shutil.ignore_patterns("build", ".gradle", ".kotlin"))
    (bdir / "jar-patched").mkdir(parents=True)
    (conv / "src/main/kotlin/probe/TypeTable.kt").write_text(
        "package probe\n\nobject TypeTable {\n    @JvmStatic fun superTypeArgument(c: Class<*>): java.lang.reflect.Type? = null\n}\n")
    (conv / "src/main/resources/probe-resources.txt").write_text("\n")
    set_entry(conv, as_jar is False)
    dst = conv / ("src/selftest/kotlin/selftest" if as_jar else "src/main/kotlin/selftest")
    dst.mkdir(parents=True)
    for f in (ROOT / "tests" / "selftest").glob("*.kt"):
        shutil.copy(f, dst / f.name)
    return bdir


def set_entry(conv, real):
    body = "new selftest.SelfTestSource()" if real else "null"
    (conv / "src/main/java/probe/EntryClass.java").write_text(
        f"package probe;\n\npublic final class EntryClass {{\n    public static Object create() {{ return {body}; }}\n}}\n")


def jvm(S, log):
    """Runs the same checks on a normal JVM, where the real JDK classes answer (checks the expected values)."""
    from .setup import gradle
    bdir = prepare(S, as_jar=False)
    rc, out = gradle(["jvmRun", "-Pcmds=popular en 1"], bdir / "conv", 900, log, S)
    if rc is None:
        raise StepFailed("timeout", "the JVM run took more than 900 s")
    rows = [l.split("\t")[1].replace("\\n", " ") for l in out.splitlines() if l.startswith("/\t")]
    return rows, out


def build(S, log):
    from .setup import gradle
    bdir = prepare(S, as_jar=True)
    conv = bdir / "conv"
    t = S.tools
    # 1. the tests as a jar (the entry class is a placeholder while compiling it)
    set_entry(conv, False)
    raw = bdir / "jar-raw"
    rc, out = gradle(["-PjarOut=" + str(raw), "selftestJar"], conv, 600, log, S)
    if rc != 0:
        raise StepFailed("prepare", "the self-test did not compile: " + out[-800:])
    # 2. the same rewriter as for extensions
    rc, out = run_cmd(["java", "-cp", f"{t / 'asm.jar'}:{t / 'asm-commons.jar'}:{t / 'patcher'}", "Patcher", raw, bdir / "jar-patched"], 120, log=log, nice=S.nice)
    if rc != 0:
        raise StepFailed("prepare", "call rewriter failed: " + out[-400:])
    # 3. the module
    set_entry(conv, True)
    csrc, _ = steps.teavm(S, bdir, "selftest", log)
    wasm = bdir / "selftest.wasm"
    steps.wasm(S, csrc, wasm, log)
    return wasm


def run(S, log, wasm=None):
    """Returns (list of result lines, wasm path). A result line is 'PASS name' or 'FAIL name: reason'."""
    wasm = wasm or build(S, log)
    p = subprocess.run([str(S.runner_bin()), str(wasm), "--lang", "en", "--cmd", "popular en 1"],
                       capture_output=True, text=True, timeout=600)
    res = json.loads(p.stdout.strip().splitlines()[-1])
    if res.get("stage") != "ok":
        raise StepFailed("module_load", str(res)[:400])
    c = res["commands"][0]
    if c.get("error"):
        raise StepFailed("module_trap", c["error"][:600])
    rows = []
    for line in c["answer"].splitlines()[1:]:       # first line is hasNextPage
        parts = line.split("\t")
        rows.append(parts[1].replace("\\n", " ") if len(parts) > 1 else line)
    return rows, wasm
