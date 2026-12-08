package probe;

import java.util.Locale;

/** Targets of the call-site rewrites done by scripts/Patcher.java (JDK methods TeaVM lacks). */
public final class Compat {
    private Compat() {}

    public static Locale forLanguageTag(String tag) {
        if (tag == null || tag.isEmpty() || tag.equals("und")) return Locale.ROOT;
        String[] p = tag.replace('_', '-').split("-");
        if (p.length == 1) return new Locale(p[0]);
        String region = "";
        for (int i = 1; i < p.length; i++) if (p[i].length() == 2 || (p[i].length() == 3 && Character.isDigit(p[i].charAt(0)))) { region = p[i]; break; }
        return new Locale(p[0], region);
    }

    public static String toLanguageTag(Locale l) {
        String lang = l.getLanguage().isEmpty() ? "und" : l.getLanguage();
        return l.getCountry().isEmpty() ? lang : lang + "-" + l.getCountry();
    }

    public static void setContextClassLoader(Thread t, ClassLoader cl) {}

    public static ClassLoader getContextClassLoader(Thread t) { return null; }

    public static Class<?> loadClass(ClassLoader cl, String name) throws ClassNotFoundException {
        throw new ClassNotFoundException(name);
    }

    public static void yieldThread() {}

    public static java.util.Enumeration<java.net.URL> getResources(ClassLoader cl, String name) {
        return java.util.Collections.emptyEnumeration();
    }

    /** No class path on the device: resources read through URLs are reported missing. */
    public static java.net.URL getResource(ClassLoader cl, String name) { return null; }

    public static java.net.URL getResource(Class<?> c, String name) { return null; }

    /** Thread.sleep: the host waits (the module has one thread). */
    public static void sleep(long ms) { Host.sleep(ms); }

    /** Dispatchers.IO and Dispatchers.Default: there are no worker threads, work runs where it is started. */
    public static kotlinx.coroutines.CoroutineDispatcher ioDispatcher() { return kotlinx.coroutines.Dispatchers.getUnconfined(); }

    public static boolean charsetIsSupported(String name) {
        try {
            java.nio.charset.Charset.forName(name);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** No network stack inside the module except the host's HTTP import. */
    public static java.net.URLConnection openConnection(java.net.URL url) throws java.io.IOException {
        throw new java.io.IOException("URL connections are not available in the module: " + url);
    }

    public static int availableProcessors(Runtime r) { return 1; }

    public static java.lang.reflect.Type getGenericSuperclass(Class<?> c) { return null; }

    /** Method.isDefault: TeaVM's Method does not have it. Answers false (an ordinary method, not an interface default). */
    public static boolean methodIsDefault(java.lang.reflect.Method m) { return false; }
}
