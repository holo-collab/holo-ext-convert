package probe;
import org.teavm.interop.Address;
import java.nio.charset.StandardCharsets;
/** Transport double: checks that production encoding reaches the native boundary. */
public final class HostNative {
    static byte[] pending;
    public static String expected = "player.js\n'動画'";
    public static String response = "{\"ok\":true,\"value\":\"動画\"}";
    public static int length = -2;
    public static final java.util.List<String> logs = new java.util.ArrayList<>();
    static void log(Address message, int len) { logs.add(new String(message.data, 0, len, StandardCharsets.UTF_8)); }
    static int jsEval(Address req, int len) {
        String text = new String(req.data, 0, len, StandardCharsets.UTF_8);
        if (!text.equals(expected)) throw new AssertionError(text);
        pending = response.getBytes(StandardCharsets.UTF_8);
        return length == -2 ? pending.length : length;
    }
    static void take(Address dst, int len) { System.arraycopy(pending, 0, dst.data, 0, len); }
}
