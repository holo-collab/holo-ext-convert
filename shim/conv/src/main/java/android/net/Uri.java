package android.net;
public class Uri {
    private final String s;
    private Uri(String s) { this.s = s; }
    public static Uri parse(String s) { return new Uri(s); }
    /** Percent-encodes everything except letters, digits and "-_.!~*'()" (as Android's Uri.encode). */
    public static String encode(String s) { return encode(s, null); }
    public static String encode(String s, String allow) {
        if (s == null) return null;
        StringBuilder sb = new StringBuilder();
        for (byte b : s.getBytes(java.nio.charset.StandardCharsets.UTF_8)) {
            char c = (char) (b & 0xff);
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || "-_.!~*'()".indexOf(c) >= 0
                    || (allow != null && allow.indexOf(c) >= 0)) {
                sb.append(c);
            } else {
                sb.append('%').append("0123456789ABCDEF".charAt((c >> 4) & 15)).append("0123456789ABCDEF".charAt(c & 15));
            }
        }
        return sb.toString();
    }
    @Override public String toString() { return s; }
}
