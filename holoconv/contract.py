"""Format checks for the runtime-3 command answers (the contract in the app's STEP7/STEP9 notes), and a driver
that runs them against a module through the check runner (the app's own interpreter).

Every validator takes the text a module answered (the body after the first OK line) and returns a list of
problems; an empty list means the answer has the agreed shape."""
import json
import subprocess
from pathlib import Path

FILTER_TYPES = ("header", "separator", "text", "checkbox", "tristate", "select", "sort", "group")
SETTING_KINDS = ("group", "info", "switch", "list", "multi", "text")


def _is_int(v):
    return isinstance(v, int) and not isinstance(v, bool)


def _strs(v):
    return isinstance(v, list) and all(isinstance(x, str) for x in v)


def validate_filter(f, path="filter"):
    if not isinstance(f, dict):
        return [f"{path}: not an object"]
    t = f.get("type")
    if t not in FILTER_TYPES:
        return [f"{path}: unknown type {t!r}"]
    p = []

    def need(key, ok, what):
        if key not in f:
            p.append(f"{path} ({t}): field {key!r} missing")
        elif not ok(f[key]):
            p.append(f"{path} ({t}): field {key!r} is not {what}: {f[key]!r}")
    if t != "separator":
        need("name", lambda v: isinstance(v, str), "a string")
    if t == "text":
        need("state", lambda v: isinstance(v, str), "a string")
    elif t == "checkbox":
        need("state", lambda v: isinstance(v, bool), "true or false")
    elif t == "tristate":
        need("state", lambda v: _is_int(v) and v in (0, 1, 2), "0, 1 or 2")
    elif t == "select":
        need("values", _strs, "a list of strings")
        need("state", _is_int, "an index")
        if _strs(f.get("values")) and _is_int(f.get("state")) and f["values"] and not 0 <= f["state"] < len(f["values"]):
            p.append(f"{path} (select): state {f['state']} outside the {len(f['values'])} values")
    elif t == "sort":
        need("values", _strs, "a list of strings")
        need("index", lambda v: v is None or _is_int(v), "an index or null")
        need("ascending", lambda v: isinstance(v, bool), "true or false")
        if _strs(f.get("values")) and _is_int(f.get("index")) and not 0 <= f["index"] < len(f["values"]):
            p.append(f"{path} (sort): index {f['index']} outside the {len(f['values'])} values")
    elif t == "group":
        need("filters", lambda v: isinstance(v, list), "a list")
        if isinstance(f.get("filters"), list):
            for i, c in enumerate(f["filters"]):
                p += validate_filter(c, f"{path}.filters[{i}]")
    return p


def validate_filters(text):
    """`filters <lang>` answer: ONE line holding a JSON array of filter objects."""
    body = text.strip("\n")
    if "\n" in body:
        return ["the answer is more than one line"]
    try:
        arr = json.loads(body)
    except Exception as e:
        return [f"not JSON: {e}"]
    if not isinstance(arr, list):
        return ["not a JSON array"]
    p = []
    for i, f in enumerate(arr):
        p += validate_filter(f, f"filters[{i}]")
    return p


def validate_setting(r, path="row"):
    if not isinstance(r, dict):
        return [f"{path}: not an object"]
    k = r.get("kind")
    if k not in SETTING_KINDS:
        return [f"{path}: unknown kind {k!r}"]
    p = []
    for key, ok, what in (("key", lambda v: isinstance(v, str), "a string"), ("title", lambda v: isinstance(v, str), "a string"),
                          ("summary", lambda v: isinstance(v, str), "a string"), ("enabled", lambda v: isinstance(v, bool), "true or false")):
        if key not in r:
            p.append(f"{path} ({k}): field {key!r} missing")
        elif not ok(r[key]):
            p.append(f"{path} ({k}): field {key!r} is not {what}: {r[key]!r}")
    v = r.get("value")
    if k == "switch" and not isinstance(v, bool):
        p.append(f"{path} (switch): value must be true or false: {v!r}")
    if k == "text" and not isinstance(v, str):
        p.append(f"{path} (text): value must be a string: {v!r}")
    if k == "multi" and not _strs(v):
        p.append(f"{path} (multi): value must be a list of strings: {v!r}")
    if k == "list" and not isinstance(v, str):
        p.append(f"{path} (list): value must be a string: {v!r}")
    if k in ("list", "multi"):
        e, vals = r.get("entries"), r.get("values")
        if not _strs(e) or not _strs(vals):
            p.append(f"{path} ({k}): entries and values must be lists of strings")
        elif len(e) != len(vals):
            p.append(f"{path} ({k}): {len(e)} entries but {len(vals)} values")
        else:
            if k == "list" and isinstance(v, str) and v != "" and v not in vals:
                p.append(f"{path} (list): value {v!r} is not one of the values")
            if k == "multi" and _strs(v):
                p += [f"{path} (multi): value {x!r} is not one of the values" for x in v if x not in vals]
    if k in ("group", "info") and v is not None:
        p.append(f"{path} ({k}): value must be null")
    return p


def validate_settings(text):
    """`settings <lang>` answer: ONE line holding a JSON array of rows."""
    body = text.strip("\n")
    if "\n" in body:
        return ["the answer is more than one line"]
    try:
        arr = json.loads(body)
    except Exception as e:
        return [f"not JSON: {e}"]
    if not isinstance(arr, list):
        return ["not a JSON array"]
    p = []
    keys = set()
    for i, r in enumerate(arr):
        p += validate_setting(r, f"settings[{i}]")
        if isinstance(r, dict) and r.get("kind") not in ("group", "info") and r.get("key") in keys:
            p.append(f"settings[{i}]: key {r.get('key')!r} appears twice")
        if isinstance(r, dict):
            keys.add(r.get("key"))
    return p


def validate_feed(text):
    """`popular`, `latest`, `search`: hasNextPage line, then url<TAB>title<TAB>thumbnail lines."""
    lines = text.split("\n")
    if lines and lines[-1] == "":
        lines.pop()
    if not lines or lines[0] not in ("hasNextPage\ttrue", "hasNextPage\tfalse"):
        return [f"first line is not hasNextPage<TAB>true|false: {lines[0][:60] if lines else ''!r}"]
    return [f"line {i + 2}: {len(l.split(chr(9)))} fields, want 3" for i, l in enumerate(lines[1:]) if len(l.split("\t")) != 3]


def validate_sources(text):
    """`sources`: id<TAB>lang<TAB>name<TAB>latest<TAB>site[<TAB>settings[<TAB>anime]]."""
    lines = [l for l in text.split("\n") if l]
    if not lines:
        return ["no sources"]
    p = []
    for i, l in enumerate(lines):
        f = l.split("\t")
        if not 5 <= len(f) <= 7:
            p.append(f"line {i + 1}: {len(f)} fields, want 5 to 7")
            continue
        if not f[0].lstrip("-").isdigit():
            p.append(f"line {i + 1}: id is not a number")
        if f[3] not in ("true", "false"):
            p.append(f"line {i + 1}: latest is not true|false")
        if len(f) > 5 and f[5] not in ("true", "false", ""):
            p.append(f"line {i + 1}: settings flag is not true|false")
        if len(f) > 6 and f[6] not in ("anime", ""):
            p.append(f"line {i + 1}: seventh field is not 'anime'")
    return p


def validate_setsetting(text):
    """`setsetting` answer: OK, nothing more needed (the body may be empty)."""
    return [] if text.strip() == "" else [f"unexpected body: {text[:80]!r}"]


# ---------------------------------------------------------------------------------------------- driver

class Session:
    """One module, one interpreter instance, commands one after the other (the check runner's --stdin mode)."""

    def __init__(self, runner, module, live=False, timeout=90):
        args = [str(runner), str(module), "--stdin"] + (["--live"] if live else [])
        self.p = subprocess.Popen(args, stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, text=True)
        self.timeout = timeout
        self.head = json.loads(self.p.stdout.readline())
        self.log = []

    def ask(self, cmd):
        """Returns (answer text or None, error text or None)."""
        assert "\n" not in cmd
        self.p.stdin.write(cmd + "\n")
        self.p.stdin.flush()
        rec = json.loads(self.p.stdout.readline())
        self.log.append(rec)
        return rec.get("answer"), rec.get("error")

    def close(self):
        try:
            self.p.stdin.close()
            self.p.wait(timeout=10)
        except Exception:
            self.p.kill()


def mutate_filters(filters, limit=2):
    """A copy of the filter array with up to [limit] filters (searching groups too) set to a non-default state:
    first a tri-state to include, a select to its last value, a sort to its last value, a check box flipped; a
    text box only when nothing else can change. Returns (copy, description or None)."""
    import copy
    arr = copy.deepcopy(filters)
    flat = []

    def walk(items):
        for f in items:
            if f.get("type") == "group":
                walk(f["filters"])
            else:
                flat.append(f)
    walk(arr)
    done = []
    for kind in ("tristate", "select", "sort", "checkbox", "text"):
        if len(done) >= limit or (kind == "text" and done):
            break
        for f in flat:
            if f.get("type") != kind:
                continue
            if kind == "tristate":
                f["state"] = 1
                done.append(f"tristate {f['name']} -> include")
            elif kind == "select" and len(f["values"]) > 1:
                f["state"] = len(f["values"]) - 1 if f["state"] != len(f["values"]) - 1 else 0
                done.append(f"select {f['name']} -> {f['values'][f['state']]}")
            elif kind == "sort" and f["values"]:
                f["index"], f["ascending"] = len(f["values"]) - 1, True
                done.append(f"sort {f['name']} -> {f['values'][-1]}")
            elif kind == "checkbox":
                f["state"] = not f["state"]
                done.append(f"checkbox {f['name']} -> {f['state']}")
            elif kind == "text":
                f["state"] = "holo"
                done.append(f"text {f['name']} -> holo")
            else:
                continue
            break
    return arr, "; ".join(done) or None


def new_value(row):
    """A value different from the row's, in the shape `setsetting` takes; None when the row cannot be set."""
    k, v = row["kind"], row.get("value")
    if k == "switch":
        return not v
    if k == "text":
        return (v or "") + "x"
    if k == "list":
        other = [x for x in row["values"] if x != v]
        return other[0] if other else None
    if k == "multi":
        if not row["values"]:
            return None
        first = row["values"][0]
        return [x for x in v if x != first] if first in v else list(v) + [first]
    return None


def _reached_network(error):
    """In the offline run a search stops at its first network call; that call (and its address, which shows what
    the module made of the filters) is as far as the module can be checked without the network."""
    return bool(error) and ("offline check: refused" in error or "network error" in error)


def contract_run(runner, module, lang, live=False, search_query="a"):
    """Runs every runtime-3 command once against a module and checks the shapes. Returns a dict:
    results (name -> {ok, problems, note}), plus raw details. Settings are applied to a fresh interpreter
    instance, whose preferences are thrown away afterwards."""
    s = Session(runner, module, live=live)
    res = {}

    def rec(name, problems, note=""):
        res[name] = {"ok": not problems, "problems": problems, "note": note}

    try:
        a, e = s.ask("version")
        ver = int(a.strip()) if a and a.strip().isdigit() else None
        rec("version", [] if ver is not None and ver >= 3 else [f"version answer {a!r} {e or ''}"[:200]], f"version {ver}")
        a, e = s.ask("sources")
        rec("sources", validate_sources(a) if a is not None else [f"error: {e}"[:300]])
        has_settings_flag = None
        if a:
            for l in a.split("\n"):
                f = l.split("\t")
                if len(f) > 1 and f[1] == lang:
                    has_settings_flag = len(f) > 5 and f[5] == "true"
        a, e = s.ask(f"filters {lang}")
        fl = None
        if a is None:
            rec("filters", [f"error: {e}"[:300]])
        else:
            pr = validate_filters(a)
            rec("filters", pr)
            if not pr:
                fl = json.loads(a.strip())
                a2, _ = s.ask(f"filters {lang}")
                rec("filters_same_every_time", [] if a2 == a else ["a second ask gave a different list"])
        if fl is not None:
            a, e = s.ask(f"search {lang} 1\t{search_query}\t")
            if a is None and not live and _reached_network(e):
                rec("search_without_filters", [], "offline: reached the network call: " + e[:160])
            else:
                rec("search_without_filters", validate_feed(a) if a is not None else [f"error: {e}"[:300]],
                    f"{max(0, len((a or '').split(chr(10))) - 2)} titles" if a else "")
            mut, what = mutate_filters(fl)
            if what:
                a, e = s.ask(f"search {lang} 1\t{search_query}\t{json.dumps(mut, ensure_ascii=False, separators=(',', ':'))}")
                if a is None and not live and _reached_network(e):
                    rec("search_with_filters", [], f"{what}; offline: reached the network call: " + e[:200])
                else:
                    rec("search_with_filters", validate_feed(a) if a is not None else [f"error: {e}"[:300]],
                        f"{what}; {max(0, len((a or '').split(chr(10))) - 2)} titles" if a else what)
            else:
                res["search_with_filters"] = {"ok": True, "problems": [], "note": "no changeable filter to set"}
        a, e = s.ask(f"settings {lang}")
        rows = None
        if a is None:
            rec("settings", [f"error: {e}"[:300]])
        else:
            pr = validate_settings(a)
            rec("settings", pr, f"{len(json.loads(a)) if not pr else '?'} rows; sources flag {has_settings_flag}")
            if not pr:
                rows = json.loads(a.strip())
                if rows and has_settings_flag is False:
                    res["settings"]["ok"] = False
                    res["settings"]["problems"].append("rows exist but the sources line says settings=false")
        if rows is not None:
            applied, refused, errors = [], [], []
            for r in rows:
                nv = new_value(r) if r["kind"] in ("switch", "list", "multi", "text") else None
                if nv is None:
                    continue
                a, e = s.ask(f"setsetting {lang} {r['key']}\t{json.dumps(nv, ensure_ascii=False, separators=(',', ':'))}")
                if a is None:
                    errors.append(f"{r['key']}: {e}"[:200])
                    continue
                bad = validate_setsetting(a)
                if bad:
                    errors.append(f"{r['key']}: {bad[0]}")
                    continue
                a, e = s.ask(f"settings {lang}")
                again = {x["key"]: x for x in json.loads(a.strip())} if a else {}
                got = again.get(r["key"], {}).get("value")
                (applied if got == nv else refused).append(r["key"])
            rec("setsetting", errors, f"{len(applied)} applied, {len(refused)} not applied (the extension's own listener may say no): {refused[:5]}")
    finally:
        s.close()
    return res
