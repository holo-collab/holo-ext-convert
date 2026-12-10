package probe;

import java.util.HashMap;
import java.util.Map;

/**
 * The one place a web view goes through. [engine] is null in a module today: the app has no web view call, so loadUrl
 * fails with the text below. With an engine, the page's requests are shown to the extension's WebViewClient the way a
 * real web view would (onPageStarted is not offered: it carries a Bitmap), then onPageFinished.
 */
public final class WebViewHost {
    public static WebViewEngine engine;
    public static final Map<String, Object> interfaces = new HashMap<>();
    public static final String UNAVAILABLE = "web view is not available: the app does not provide one for modules yet";

    /** The page a module wanted to show in a web view when the app has none: the app shows it to the person (see [needsPerson]). */
    public static String challengeUrl;
    private static String lastUrl;
    private static final java.util.Set<String> asked = new java.util.HashSet<>();

    private WebViewHost() {}

    /**
     * No hidden web view and nothing that passes a check on its own: an extension that loads its site in a web view
     * (to earn a cookie) gets an error carrying the tag the app turns into its "Site needs a browser check" card; the
     * person opens the page in the visible web view, and the cookies and identity that come back are sent with the
     * extension's later requests.
     */
    public static IllegalStateException needsPerson(String url) {
        String u = url == null ? "" : url;
        if (!u.startsWith("https://") && !u.startsWith("http://")) u = lastUrl == null ? "" : lastUrl;
        if (u.isEmpty()) return new IllegalStateException(UNAVAILABLE);
        // Once per site while the module lives: after the person has done the check, the same request must not ask again
        // (an extension that only wants to watch a page's requests would otherwise loop); it then gets the plain refusal.
        String site = u.indexOf('/', 8) < 0 ? u : u.substring(0, u.indexOf('/', 8));
        if (!asked.add(site.toLowerCase())) return new IllegalStateException(UNAVAILABLE);
        challengeUrl = u;
        return tagged(u);
    }

    /** The error the app turns into its browser-check card. */
    public static IllegalStateException tagged(String url) {
        return new IllegalStateException("HOLO_BROWSER_CHALLENGE " + JsHostJson.write(url));
    }

    public static void load(android.webkit.WebView view, String url, Map<String, String> headers, String userAgent, android.webkit.WebViewClient client) {
        lastUrl = url;
        if (engine == null) throw needsPerson(url);
        Object parsed = JsHostJson.parse(engine.load(url, headers, userAgent, true));
        Map<?, ?> m = (Map<?, ?>) parsed;
        if (!Boolean.TRUE.equals(m.get("ok"))) {
            client.onReceivedError(view, -1, String.valueOf(m.get("error")), url);
            return;
        }
        java.util.List<?> reqs = (java.util.List<?>) m.get("requests");
        if (reqs != null) {
            for (Object o : reqs) {
                final Map<?, ?> r = (Map<?, ?>) o;
                final String ru = String.valueOf(r.get("url"));
                final Map<String, String> hs = new HashMap<>();
                Object h = r.get("headers");
                if (h instanceof Map) for (Map.Entry<?, ?> e : ((Map<?, ?>) h).entrySet()) hs.put(String.valueOf(e.getKey()), String.valueOf(e.getValue()));
                final boolean main = Boolean.TRUE.equals(r.get("mainFrame"));
                final String method = r.get("method") == null ? "GET" : String.valueOf(r.get("method"));
                android.webkit.WebResourceRequest req = new android.webkit.WebResourceRequest() {
                    public android.net.Uri getUrl() { return android.net.Uri.parse(ru); }
                    public boolean isForMainFrame() { return main; }
                    public boolean hasGesture() { return false; }
                    public String getMethod() { return method; }
                    public Map<String, String> getRequestHeaders() { return hs; }
                };
                client.onLoadResource(view, ru);
                client.shouldInterceptRequest(view, req);
            }
        }
        client.onPageFinished(view, m.get("finalUrl") == null ? url : String.valueOf(m.get("finalUrl")));
    }

    public static String evaluate(String script) {
        if (engine == null) throw needsPerson(null);
        Object parsed = JsHostJson.parse(engine.evaluate(script));
        Map<?, ?> m = (Map<?, ?>) parsed;
        if (!Boolean.TRUE.equals(m.get("ok"))) throw new IllegalStateException(String.valueOf(m.get("error")));
        Object v = m.get("value");
        return v == null ? "null" : JsHostJson.write(v);
    }
}
