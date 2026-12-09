package probe;

/** What answers a script: the app, through a host call, once it has one (see JsHost). Returns JSON text:
 *  {"ok":true,"value":<json>} or {"ok":false,"error":"..."}. */
public interface JsEngine {
    String eval(String script, String fileName);
}
