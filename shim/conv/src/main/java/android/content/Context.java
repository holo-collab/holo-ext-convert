package android.content;
public abstract class Context {
    public static final int MODE_PRIVATE = 0;
    public abstract SharedPreferences getSharedPreferences(String name, int mode);
    public String getPackageName() { return "app.holo.probe"; }
    public Context getApplicationContext() { return this; }
}
