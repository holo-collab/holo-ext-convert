package android.app;
import android.content.SharedPreferences;
public class Application extends android.content.ContextWrapper {
    public static final Application instance = new Application();
    @Override public SharedPreferences getSharedPreferences(String name, int mode) { return new probe.HostPrefs(name); }
}
