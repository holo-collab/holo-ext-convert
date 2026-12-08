package android.app;
import android.content.SharedPreferences;
public class Application extends android.content.ContextWrapper {
    public static final Application instance = new Application();
    // There is no file system for the module: these folders only exist as names (writes fail, as on a read-only disk).
    public java.io.File getCacheDir() { return new java.io.File("/cache"); }
    public java.io.File getExternalCacheDir() { return new java.io.File("/cache"); }
    public java.io.File getCodeCacheDir() { return new java.io.File("/cache"); }
    public java.io.File getFilesDir() { return new java.io.File("/files"); }
    @Override public SharedPreferences getSharedPreferences(String name, int mode) { return new probe.HostPrefs(name); }
}
