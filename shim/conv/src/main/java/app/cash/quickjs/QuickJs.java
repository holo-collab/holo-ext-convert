package app.cash.quickjs;

/** The QuickJS wrapper extensions use to run a script from a page. A module has no script engine of its own: evaluate
 *  hands the script to probe.JsHost, which asks the app (the proposed js_eval host call) or, until the app has it,
 *  fails with a clear text that shows up in the check runs. */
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
