package android.webkit;

public class WebResourceResponse {
    private final String mimeType;
    private final String encoding;
    private final java.io.InputStream data;

    public WebResourceResponse(String mimeType, String encoding, java.io.InputStream data) {
        this.mimeType = mimeType;
        this.encoding = encoding;
        this.data = data;
    }

    public String getMimeType() { return mimeType; }
    public String getEncoding() { return encoding; }
    public java.io.InputStream getData() { return data; }
}
