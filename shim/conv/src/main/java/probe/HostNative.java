package probe;

import org.teavm.interop.Address;
import org.teavm.interop.Import;
import org.teavm.interop.c.Include;

/** The whole host interface of the module: imports from the "holo" wasm module (see c/holo_host.h). */
final class HostNative {
    private HostNative() {}

    /** Performs an HTTP request (encoded by Host.http); returns the length of the encoded response, -1 on network error. */
    @Import(name = "holo_http") @Include(value = "holo_host.h", isSystem = false)
    static native int http(Address req, int len);

    @Import(name = "holo_js_eval") @Include(value = "holo_host.h", isSystem = false)
    static native int jsEval(Address req, int len);

    @Import(name = "holo_img") @Include(value = "holo_host.h", isSystem = false)
    static native int img(Address req, int len);

    /** Copies the last result produced by the host (response, pref value, command) into dst. */
    @Import(name = "holo_take") @Include(value = "holo_host.h", isSystem = false)
    static native void take(Address dst, int len);

    @Import(name = "holo_pref_get") @Include(value = "holo_host.h", isSystem = false)
    static native int prefGet(Address key, int len);

    /** vlen = -1 removes the key. */
    @Import(name = "holo_pref_set") @Include(value = "holo_host.h", isSystem = false)
    static native void prefSet(Address key, int klen, Address value, int vlen);

    @Import(name = "holo_log") @Include(value = "holo_host.h", isSystem = false)
    static native void log(Address msg, int len);

    @Import(name = "holo_now_ms") @Include(value = "holo_host.h", isSystem = false)
    static native long nowMs();

    @Import(name = "holo_sleep_ms") @Include(value = "holo_host.h", isSystem = false)
    static native void sleepMs(int ms);

    /** Blocks until the host has a command; returns its length, or -1 to stop. */
    @Import(name = "holo_next_cmd") @Include(value = "holo_host.h", isSystem = false)
    static native int nextCmd();

    @Import(name = "holo_result") @Include(value = "holo_host.h", isSystem = false)
    static native void result(Address data, int len);

    /** Fills dst with len random bytes (the WASI random_get call); 0 when it worked. */
    @Import(name = "holo_random") @Include(value = "holo_host.h", isSystem = false)
    static native int random(Address dst, int len);
}
