package android.webkit;

/** Settings of a web view: kept, never used (see WebView). */
public class WebSettings {
    private String userAgent = "";
    private boolean javaScript;

    public static String getDefaultUserAgent(android.content.Context context) { return eu.kanade.tachiyomi.network.NetworkHelper.Companion.getInstance().defaultUserAgentProvider(); }
    public void setJavaScriptEnabled(boolean on) { javaScript = on; }
    public boolean getJavaScriptEnabled() { return javaScript; }
    public void setDomStorageEnabled(boolean on) {}
    public void setDatabaseEnabled(boolean on) {}
    public void setLoadWithOverviewMode(boolean on) {}
    public void setUseWideViewPort(boolean on) {}
    public void setMixedContentMode(int mode) {}
    public void setBlockNetworkImage(boolean on) {}
    public void setLoadsImagesAutomatically(boolean on) {}
    public void setMediaPlaybackRequiresUserGesture(boolean on) {}
    public void setCacheMode(int mode) {}
    public void setAllowFileAccess(boolean on) {}
    public void setSupportMultipleWindows(boolean on) {}
    public void setUserAgentString(String ua) { userAgent = ua == null ? "" : ua; }
    public String getUserAgentString() { return userAgent; }
}
