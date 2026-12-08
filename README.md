# holo-ext-convert

Turns Mihon-style extensions (Keiyoushi for manga, Yuzono for anime) into single
WebAssembly module files that the Holo Manga iPhone app can run with its built-in
interpreter, and writes the one-file list (index) the app installs them from.

Everything runs on one Linux machine. The tool downloads extension packages from the
repositories' public addresses and writes files under `out/`. It does not upload,
host or publish anything.

## What it does

For one extension the steps are:

1. **download** the package from the repository (Keiyoushi also publishes ready-made
   `.jar` files; Yuzono publishes only `.apk`).
2. **dex2jar**: for an `.apk` without a jar, turn the Android bytecode into Java classes.
3. **prepare**: rewrite calls to a few JDK methods TeaVM does not have (the small call-site
   rewriter in `tools/Patcher.java`), find the extension's entry class in its manifest, and
   write the per-extension type table.
4. **teavm**: compile the extension, the Kotlin library, OkHttp, Jsoup and the stand-ins
   in `shim/conv` (the small replacements for the Android and extension-API pieces) to C
   with TeaVM.
5. **clang**: compile that C with the WASI SDK's clang (`-fwrapv`, exnref exceptions) into
   one `.wasm` file (`shim/build-wasm.sh`).
6. **check**: load the module with the app's own interpreter crate, offline, and run
   `version` and `sources`. The sources it reports go into the list entry.

Modules answer runtime 3: for manga `version`, `sources` (sixth field: the source has settings), `popular`, `latest`,
`search <lang> <page>\t<query>\t<filters json>`, `filters`, `settings`, `setsetting`, `details`, `chapters`, `pages`,
`image`, `cover`; for anime (list entries carry `"kind": "anime"`) `popular`, `latest`, `search`, `filters`, `settings`,
`setsetting`, `details`, `episodes`, `videos`, `hoster`, `resolve`. The formats are in `holoconv/contract.py`
(the checkers) and in the app's notes they follow. The command set an extension gets is chosen by which repository it
comes from (`REPOS[...].kind`).

Each step has a time limit. A failure is put in one category: `download`, `dex2jar`,
`prepare`, `missing_stand_in` (with the class or method TeaVM could not find),
`teavm_error`, `clang_error`, `module_load`, `module_trap` (`version` or `sources`
failed) or `timeout`.

## Tools needed

| Tool | Version used | What for |
| --- | --- | --- |
| Python | 3.11 or newer (standard library only) | the converter itself |
| JDK | 21 | Gradle, TeaVM, the call-site rewriter, `javap` |
| Gradle | wrapper in `shim/conv` (downloads 9.1.0 once) | runs the TeaVM build |
| TeaVM | 0.17.1 (Gradle plugin, fetched by Gradle) | Java to C |
| Kotlin | 2.4.10 (fetched by Gradle) | the stand-ins |
| ASM | 9.8 (fetched by `setup`) | call-site rewriter |
| dex2jar | 2.4.39 (fetched by `setup`) | `.apk` to classes (Yuzono) |
| WASI SDK | 34 (fetched by `setup` if not set) | clang for wasm32 |
| Rust + clang | stable Rust | builds the small check runner and the app's interpreter |
| The app's source | `crates/ext-wasm` of the Holo Manga repository | the check runner uses its interpreter crate by path |

Network access is needed for `setup` (Maven Central, GitHub release of the WASI SDK, the
Gradle distribution) and for `convert-one` / `convert-all` (the repository index and
packages). Later builds run Gradle offline from its cache.

## Settings

`settings.json` in this folder (not committed) or environment variables:

| Setting | Variable | Meaning |
| --- | --- | --- |
| `work` | `HOLO_WORK` | downloads, build folders, tools, logs (default `work/`) |
| `out` | `HOLO_OUT` | results (default `out/`) |
| `wasi_sdk` | `HOLO_WASI_SDK` | WASI SDK folder (default: downloaded into `work/tools`) |
| `app_crate` | `HOLO_APP_CRATE` | the app's `crates/ext-wasm` folder |
| `jobs` | `HOLO_JOBS` | conversions at once (default 6, never more than 6) |

Time limits (`t_download`, `t_teavm`, `t_clang`, ...) and `min_free_gb` can be set in
`settings.json` too.

## Running it

```
./holo-convert setup                 # once: tools, library jars, dex2jar, the check runner
./convert-one <extension>            # name, package or the end of the package; --repo yuzono for anime
./check-one <module.wasm>            # version + sources, offline
./holo-convert contract <module.wasm> --lang en [--live]   # filters, filtered search, settings, setsetting: format checked
./holo-convert anime-check <module.wasm> --lang en --live  # anime chain: list, details, episodes, video list (no video is fetched)
./holo-convert selftest [--anime]    # stand-in checks; --anime builds a fake anime extension and runs every anime command
./check-one <module.wasm> --live-popular --lang en   # also ONE real popular call (network!)
./convert-all keiyoushi --only-changed
./holo-convert sample keiyoushi --wellknown sample/keiyoushi-wellknown.txt --even 40
```

`./holo-convert scan <extension.jar>` lists the classes a jar refers to that the runtime lacks
(a quick static estimate that needs no build); `./holo-convert report <repo>` rewrites the
index and reports from the state file; `./holo-convert verify-index <index.json>` is described below.

Live calls are off unless `--live-popular` is given. `convert-all` never makes a site call.

Heavy runs should be capped by the caller, for example:

```
systemd-run --user --scope -p MemoryMax=24G -p CPUQuota=1200% nice -n 10 ./convert-all keiyoushi --only-changed
```

### convert-all

Reads the repository's index, converts every extension that is new, whose version changed,
or that was converted by a different converter build (hash of `shim/` and `tools/`),
at most 6 at once. `--retry-failed` also redoes failures of an unchanged
version. `--pkgs FILE|a,b` limits it to some packages, `--limit N` to the first N,
`--max-minutes M` stops starting new ones after M minutes. A failure of one extension never
stops the run. State is written after every extension (`out/<repo>/state.json`), so an
interrupted run is resumed by running the same command again with `--only-changed`.
Per-extension build folders are deleted when the extension is done; logs stay in
`work/logs/`. It stops starting work when free disk falls under `min_free_gb`.

Results in `out/<repo>/`:

- `index.json`: the list the app reads.
- `<package>-<version>.wasm`: the modules (older versions are removed).
- `report.json`: one line per extension (status, category, detail, sizes, seconds).
- `report.md`: counts by status and category, and the missing stand-ins ranked.
- `state.json`: what was done (needed to resume; not needed by the app).

## The list format

One JSON file, read by `crates/ext-wasm/src/index.rs` in the app:

```json
{"format": "holo-wasm-extensions", "version": 1, "name": "...",
 "extensions": [{"name": "MangaDex", "pkg": "eu.kanade.tachiyomi.extension.all.mangadex",
   "version": "1.6.7", "code": 106007, "lang": "all", "nsfw": 0,
   "module": "eu.kanade.tachiyomi.extension.all.mangadex-1.6.7.wasm",
   "sha256": "<64 hex>", "size": 9640968, "icon": "https://.../ic_launcher.png",
   "runtime": 2, "build": "exnref",
   "sources": [{"id": "6404943692147160087", "name": "MangaDex", "lang": "all"}]}]}
```

`module` and `icon` are addresses, or paths relative to the list file. `lang` is the
language, or `all` when the extension has several. `nsfw` is 1 only when the repository
marks the extension as adult (`CONTENT_WARNING_NSFW`). `sources` is what the module itself
reports. `./holo-convert verify-index out/<repo>/index.json` runs the app's own reader over the
list and checks every module's size and checksum.

## Same input, same output?

For the same package files and the same tool versions the module is meant to come out byte for
byte the same: TeaVM and clang are deterministic, the build path is mapped to a fixed name
(`-ffile-prefix-map`), and nothing in the converter writes a time stamp into a module. This was
checked by converting one extension three times, twice in the same folder and once in a different
work folder; the checksums were equal. Where it is not guaranteed:

- When the repository publishes a new package for the same version name, the input differs.
- Gradle fetches libraries pinned by version (see `shim/conv/build.gradle.kts`), but a different
  Gradle, JDK or WASI SDK version can change the output. Their versions are in the table above.
- Changing anything under `shim/` or `tools/` changes modules; `convert-all --only-changed` notices
  this (it compares a hash of those folders) and converts everything again.
- The `.jar` made by dex2jar (anime packages) was not checked for repeatability.
- `report.json` and `state.json` contain run times, so they differ from run to run. The list
  (`index.json`) does not contain times, but it lists only what converted in that run.

## How a hosted job would call it

A build machine with the tools above, the app's `crates/ext-wasm` folder checked out, and
`./holo-convert setup` run once. Then one command on a schedule:

```
./convert-all keiyoushi --only-changed
./convert-all yuzono --only-changed   # when the anime command set exists
```

and upload `out/<repo>/` (everything but `state.json`) as static files. The state and
`work/downloads` should be kept between runs so only changed extensions are rebuilt. No
hosting or upload code is part of this tool.

## Licences

The converter code here is its own work. The extensions it converts come from the
repositories named above; their licences are stated in their own `LICENSE` files. A
converted module contains the extension's code, so redistributing modules is a licensing
question to settle separately.
