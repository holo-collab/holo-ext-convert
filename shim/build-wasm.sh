#!/bin/sh
# TeaVM's generated C -> one wasm32-wasip1 module (exnref exceptions, no executable memory needed to run it).
# Usage: build-wasm.sh <wasi-sdk dir> <glue dir> <c source dir (patched in place)> <output .wasm> [opt]
set -e
SDK=$1; GLUE=$2; SRC=$3; OUT=$4; OPT=${5:--O2}
cd "$SRC"

# Small patches to TeaVM's C runtime for WASI (no mmap/mprotect, signals, timers, passwd).
sed -i 's/defined(__EMSCRIPTEN__)/(defined(__EMSCRIPTEN__) || defined(HOLO_WASM))/; s/#ifdef __EMSCRIPTEN__/#if defined(__EMSCRIPTEN__) || defined(HOLO_WASM)/' memory.c fiber.c
sed -i 's/^        mprotect(address, size, PROT_NONE);$/        (void) address; (void) size;/' memory.c
sed -i 's/^#include <pwd.h>$//; s/^#include <utime.h>$//' file.c
sed -i 's/struct passwd \*pw = getpwuid(getuid());/const char* homedir = "\/";/; s/teavm_mbToChar16(pw->pw_dir, &length)/teavm_mbToChar16((char*) homedir, \&length)/' file.c
sed -i 's/^    struct utimbuf newTime;$/    return 0; struct { long actime, modtime; } newTime;/; s/^    return utime(mbName, &newTime) == 0;$//' file.c

"$SDK/bin/clang" --target=wasm32-wasip1 --sysroot="$SDK/share/wasi-sysroot" $OPT \
  -std=gnu23 -fwrapv -DHOLO_WASM=1 -D_WASI_EMULATED_SIGNAL -D_WASI_EMULATED_PROCESS_CLOCKS -D_WASI_EMULATED_MMAN \
  -mllvm -wasm-enable-sjlj -mllvm -wasm-use-legacy-eh=false -fwasm-exceptions \
  -Wno-everything -ffile-prefix-map="$SRC"=src -I"$GLUE" \
  all.c -o "$OUT" \
  -lsetjmp -lwasi-emulated-signal -lwasi-emulated-process-clocks -lwasi-emulated-mman \
  -Wl,-z,stack-size=1048576 -Wl,--initial-memory=8388608
