#pragma once
/* Host interface of a converted extension module: everything comes from the "holo" import module. */
#include <stdint.h>
#include <wasi/api.h>

#define HOLO_IMPORT(n) __attribute__((import_module("holo"), import_name(#n)))

HOLO_IMPORT(js_eval) int32_t holo_js_eval(void* req, int32_t len);
HOLO_IMPORT(img) int32_t holo_img(void* req, int32_t len);
HOLO_IMPORT(http) int32_t holo_http(void* req, int32_t len);
HOLO_IMPORT(take) void holo_take(void* dst, int32_t len);
HOLO_IMPORT(pref_get) int32_t holo_pref_get(void* key, int32_t len);
HOLO_IMPORT(pref_set) void holo_pref_set(void* key, int32_t klen, void* value, int32_t vlen);
HOLO_IMPORT(log) void holo_log(void* msg, int32_t len);
HOLO_IMPORT(now_ms) int64_t holo_now_ms(void);
HOLO_IMPORT(sleep_ms) void holo_sleep_ms(int32_t ms);
HOLO_IMPORT(next_cmd) int32_t holo_next_cmd(void);
HOLO_IMPORT(result) void holo_result(void* data, int32_t len);

/* Random bytes from the host: the WASI random_get call. 0 when it worked. */
static inline int32_t holo_random(void* buf, int32_t len) { return __wasi_random_get((uint8_t*) buf, (__wasi_size_t) len) == 0 ? 0 : -1; }
