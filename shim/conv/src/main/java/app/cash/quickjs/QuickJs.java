package app.cash.quickjs;

/** The upstream wrapper delegates script evaluation to the app host. */
public class QuickJs implements java.io.Closeable {
    private boolean closed;

    private QuickJs() {}

    public static QuickJs create() { return new QuickJs(); }

    public Object evaluate(String script) { return evaluate(script, "?"); }

    public Object evaluate(String script, String fileName) {
        if (closed) throw new IllegalStateException("The QuickJs instance is closed");
        return probe.JsHost.eval(script, fileName);
    }

    @Override public void close() { closed = true; }
}
