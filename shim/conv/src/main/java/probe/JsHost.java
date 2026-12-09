package probe;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The one place script evaluation goes through. [engine] is null in a module today: the app has no js_eval call, so
 *  evaluate fails with the text below (an extension that needs a script converts, loads, and says so when it runs).
 *  The self-test sets [engine] to a test double. Results come back as JSON and are turned into what the QuickJS
 *  library returns: null, Boolean, Integer, Double, String, Object[] and Map for arrays and objects. */
public final class JsHost {
    public static JsEngine engine;
    public static final String UNAVAILABLE = "js_eval is not available: the app does not run scripts for modules yet";

    private JsHost() {}

    public static Object eval(String script, String fileName) {
        if (engine == null) throw new app.cash.quickjs.QuickJsException(UNAVAILABLE);
        String answer = engine.eval(script, fileName);
        Object parsed = JsHostJson.parse(answer);
        if (!(parsed instanceof Map)) throw new app.cash.quickjs.QuickJsException("bad js_eval answer");
        Map<?, ?> m = (Map<?, ?>) parsed;
        if (Boolean.TRUE.equals(m.get("ok"))) return convert(m.get("value"));
        throw new app.cash.quickjs.QuickJsException(String.valueOf(m.get("error")));
    }

    private static Object convert(Object v) {
        if (v instanceof Double) {
            double d = (Double) v;
            if (d == Math.rint(d) && Math.abs(d) < 2147483647.0) return (int) d;
            return v;
        }
        if (v instanceof List) {
            List<?> l = (List<?>) v;
            Object[] out = new Object[l.size()];
            for (int i = 0; i < out.length; i++) out[i] = convert(l.get(i));
            return out;
        }
        if (v instanceof Map) {
            Map<String, Object> out = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : ((Map<?, ?>) v).entrySet()) out.put((String) e.getKey(), convert(e.getValue()));
            return out;
        }
        return v;
    }
}
