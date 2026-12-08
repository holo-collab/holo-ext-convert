package android.content;
public class Intent {
    private android.net.Uri data; private String action;
    public Intent() {}
    public Intent putExtra(String k, String v) { return this; }
    public Intent setAction(String a) { action = a; return this; }
    public android.net.Uri getData() { return data; }
}
