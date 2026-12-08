package android.util;
public final class Log {
    public static int d(String t, String m) { probe.Host.log("D/" + t + ": " + m); return 0; }
    public static int i(String t, String m) { probe.Host.log("I/" + t + ": " + m); return 0; }
    public static int w(String t, String m) { probe.Host.log("W/" + t + ": " + m); return 0; }
    public static int w(String t, String m, Throwable e) { probe.Host.log("W/" + t + ": " + m + " " + e); return 0; }
    public static int e(String t, String m) { probe.Host.log("E/" + t + ": " + m); return 0; }
    public static int e(String t, String m, Throwable e) { probe.Host.log("E/" + t + ": " + m + " " + e); return 0; }
}
