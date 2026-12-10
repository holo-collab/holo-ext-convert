package probe;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/** Reference host for running the same code on a normal JVM (never compiled by TeaVM). */
public final class JvmHost implements Host.Impl {
    @Override public long nowMillis() { return System.currentTimeMillis(); }

    @Override public void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { throw new RuntimeException(e); } }

    @Override public byte[] http(byte[] req) {
        try {
            int[] pos = {0};
            String method = line(req, pos), url = line(req, pos);
            String replay = System.getenv("HOLO_REPLAY");
            if (replay != null) {
                java.nio.file.Path f = java.nio.file.Path.of(replay, String.format("%016x.bin", fnv(method, url)));
                if (java.nio.file.Files.exists(f)) { System.err.println("  jvm replay " + method + " " + url); return java.nio.file.Files.readAllBytes(f); }
            }
            int n = Integer.parseInt(line(req, pos));
            HttpURLConnection c = (HttpURLConnection) URI.create(url).toURL().openConnection();
            c.setInstanceFollowRedirects(false);
            c.setRequestMethod(method);
            for (int i = 0; i < n; i++) {
                String k = line(req, pos), v = line(req, pos);
                if (k.equalsIgnoreCase("Accept-Encoding")) v = v.replace("zstd, ", "").replace(", zstd", "").replace("zstd", "");
                c.addRequestProperty(k, v);
            }
            int blen = Integer.parseInt(line(req, pos));
            if (blen > 0) { c.setDoOutput(true); c.getOutputStream().write(req, pos[0], blen); }
            long sent = System.currentTimeMillis();
            int status = c.getResponseCode();
            InputStream in = status >= 400 ? c.getErrorStream() : c.getInputStream();
            byte[] body = in == null ? new byte[0] : in.readAllBytes();
            StringBuilder sb = new StringBuilder();
            sb.append(status).append('\n').append(c.getResponseMessage() == null ? "" : c.getResponseMessage()).append('\n')
              .append(sent).append('\n').append(System.currentTimeMillis()).append('\n');
            StringBuilder hs = new StringBuilder(); int hn = 0;
            for (Map.Entry<String, List<String>> e : c.getHeaderFields().entrySet()) {
                if (e.getKey() == null) continue;
                for (String v : e.getValue()) { hs.append(e.getKey()).append('\n').append(v).append('\n'); hn++; }
            }
            sb.append(hn).append('\n').append(hs);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            out.write(sb.toString().getBytes(StandardCharsets.UTF_8));
            out.write(body);
            System.err.println("  jvm http " + method + " " + url + " -> " + status + ", " + body.length + " bytes");
            return out.toByteArray();
        } catch (Exception e) {
            System.err.println("  jvm http error " + e);
            return null;
        }
    }

    static long fnv(String a, String b) {
        long h = 1469598103934665603L; // same (non-standard) basis as host.c
        for (byte x : (a + b).getBytes(StandardCharsets.UTF_8)) { h ^= (x & 0xff); h *= 0x100000001b3L; }
        return h;
    }

    private static String line(byte[] b, int[] pos) {
        int s = pos[0], e = s;
        while (b[e] != '\n') e++;
        pos[0] = e + 1;
        return new String(b, s, e - s, StandardCharsets.UTF_8);
    }

    /** JVM entry: java -Dprobe.jvm=1 -cp ... probe.JvmHost "popular en 1" ... */
    public static void main(String[] args) {
        for (String cmd : args) {
            long t0 = System.currentTimeMillis();
            String out;
            try { out = "OK\n" + (EntryClass.ANIME ? AnimeRunner.INSTANCE.run(cmd) : Runner.INSTANCE.run(cmd)); } catch (Throwable t) { if (WebViewHost.challengeUrl != null) t = WebViewHost.needsPerson(WebViewHost.challengeUrl); java.io.StringWriter w = new java.io.StringWriter(); t.printStackTrace(new java.io.PrintWriter(w)); out = "ERROR " + w; }
            System.out.println("=== command: " + cmd + "\njvm_wall_ms\t" + (System.currentTimeMillis() - t0) + "\n" + out);
        }
    }
}
