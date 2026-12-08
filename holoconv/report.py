"""Writes index.json, report.json and report.md of a repository run from its state."""
import json
import os
from collections import Counter, defaultdict
from pathlib import Path

INDEX_FORMAT = "holo-wasm-extensions"


def write_index(out_repo: Path, records, name):
    entries = [r["entry"] for r in records.values() if r["status"] == "ok" and (out_repo / r["module"]).exists()]
    entries.sort(key=lambda e: (e["name"].lower(), e["pkg"]))
    doc = {"format": INDEX_FORMAT, "version": 1, "name": name, "extensions": entries}
    tmp = out_repo / "index.json.tmp"
    tmp.write_text(json.dumps(doc, indent=1, ensure_ascii=False) + "\n")
    os.replace(tmp, out_repo / "index.json")
    # modules of older versions are no longer listed
    keep = {e["module"] for e in entries}
    for p in out_repo.glob("*.wasm"):
        if p.name not in keep:
            p.unlink()
    return entries


def missing_ranking(records):
    """Missing stand-ins ranked by how many extensions need them. Class level: a class counts
    once per extension even when several of its methods are missing. `only` = extensions where this
    class is the only thing missing (so adding it alone would unlock them)."""
    appears = defaultdict(set)
    only = defaultdict(set)
    for r in records.values():
        m = r.get("missing")
        if not m:
            continue
        classes = set(m.get("classes", []))
        for x in m.get("methods", []) + m.get("fields", []):
            classes.add(x.rsplit(".", 1)[0])
        for c in classes:
            appears[c].add(r["pkg"])
        if len(classes) == 1:
            only[next(iter(classes))].add(r["pkg"])
    rows = [(c, len(v), len(only.get(c, ()))) for c, v in appears.items()]
    rows.sort(key=lambda x: (-x[2], -x[1], x[0]))
    return rows


def write_reports(out_repo: Path, records, repo_key, total_listed=None):
    recs = sorted(records.values(), key=lambda r: r["pkg"])
    lines = []
    for r in recs:
        lines.append(json.dumps({k: r.get(k) for k in (
            "pkg", "name", "version", "status", "category", "detail", "module_bytes", "jar_bytes", "apk_bytes", "c_bytes",
            "jar_from", "load_ms", "sources_match_repository", "seconds", "missing", "live", "converter")
            if r.get(k) is not None}, ensure_ascii=False))
    (out_repo / "report.json").write_text("[\n" + ",\n".join(lines) + "\n]\n")
    st = Counter(r["status"] for r in recs)
    cat = Counter(r["category"] for r in recs if r["status"] != "ok")
    md = [f"# Conversion report: {repo_key}", "", f"Extensions tried: {len(recs)}" + (f" (of {total_listed} listed)" if total_listed else ""), "",
          "## By status", ""] + [f"- {k}: {v}" for k, v in sorted(st.items())] + ["", "## By failure category", ""]
    md += [f"- {k}: {v}" for k, v in cat.most_common()] or ["- none"]
    rank = missing_ranking(recs_dict(recs))
    md += ["", "## Missing stand-ins, most useful first", "",
           "Columns: class, extensions that need it, extensions where it is the only thing missing.", ""]
    md += [f"- {c}: {n}, {o}" for c, n, o in rank[:25]] or ["- none"]
    (out_repo / "report.md").write_text("\n".join(md) + "\n")


def recs_dict(recs):
    return {r["pkg"]: r for r in recs}
