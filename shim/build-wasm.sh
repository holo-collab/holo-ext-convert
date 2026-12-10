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
# TeaVM 0.17.1 checks isPrimitive(arrayClass) instead of isPrimitive(arrayClass->itemType) in Object.clone,
# overflowing byte[]/boolean[]/short[]/char[] clones and truncating long[]/double[] clones.
if [ -f c/j/l/Object.c ]; then
  sed -i 's/meth_otr_RuntimeClass_isPrimitive(\(teavm_local_[0-9]*\)) ? TEAVM_FIELD(TEAVM_FIELD(\1, TeaVM_Class, itemType)/meth_otr_RuntimeClass_isPrimitive(TEAVM_FIELD(\1, TeaVM_Class, itemType)) ? TEAVM_FIELD(TEAVM_FIELD(\1, TeaVM_Class, itemType)/g' c/j/l/Object.c
fi

FLAGS="--target=wasm32-wasip1 --sysroot=$SDK/share/wasi-sysroot"
"$SDK/bin/clang" $FLAGS $OPT \
  -std=gnu23 -fwrapv -fno-strict-aliasing -DHOLO_WASM=1 -D_WASI_EMULATED_SIGNAL -D_WASI_EMULATED_PROCESS_CLOCKS -D_WASI_EMULATED_MMAN \
  -mllvm -wasm-enable-sjlj -mllvm -wasm-use-legacy-eh=false -fwasm-exceptions \
  -Wno-everything -ffile-prefix-map="$SRC"=src -I"$GLUE" \
  -c all.c -o all.o

# Link. The module's initial memory must hold its static data: start at 8 MiB, and when the linker
# says it needs more, round that up to the next whole MiB and link again (the compile above is the slow part).
INIT=8388608
for try in 1 2 3; do
  if "$SDK/bin/clang" $FLAGS all.o -o "$OUT" \
      -lsetjmp -lwasi-emulated-signal -lwasi-emulated-process-clocks -lwasi-emulated-mman \
      -Wl,-z,stack-size=1048576 -Wl,--initial-memory=$INIT 2> link.err; then
    exit 0
  fi
  need=$(sed -n 's/.*initial memory too small, \([0-9]*\) bytes needed.*/\1/p' link.err | head -1)
  if [ -z "$need" ]; then cat link.err >&2; exit 1; fi
  INIT=$(( (need / 1048576 + 1) * 1048576 ))
done
cat link.err >&2
exit 1
