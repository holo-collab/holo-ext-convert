package android.content;
public abstract class Context {
    public static final int MODE_PRIVATE = 0;
    public abstract SharedPreferences getSharedPreferences(String name, int mode);
    public String getPackageName() { return "app.holo.probe"; }
    public Context getApplicationContext() { return this; }
    /** The module has no system services: every lookup answers null. */
    public Object getSystemService(String name) { return null; }
    public final <T> T getSystemService(Class<T> c) { return null; }
    public ClassLoader getClassLoader() { return null; }
    /** No other app screens exist: starting one does nothing. */
    public void startActivity(Intent intent) {}
    public android.content.pm.ApplicationInfo getApplicationInfo() { return new android.content.pm.ApplicationInfo(); }
}
