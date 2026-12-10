package android.graphics;

import java.io.InputStream;

/** Image decoding is not bundled in a module: callers fail with a clear UnsupportedOperationException. */
public class BitmapFactory {
    public static class Options {
        public boolean inMutable;
        public Bitmap.Config inPreferredConfig = Bitmap.Config.ARGB_8888;
        public int outWidth;
        public int outHeight;
        public String outMimeType;
    }

    public static Bitmap decodeStream(InputStream is) { return decodeStream(is, null, null); }

    public static Bitmap decodeStream(InputStream is, Rect outPadding, Options opts) {
        throw new UnsupportedOperationException("BitmapFactory image decoding is not available in a module");
    }

    public static Bitmap decodeByteArray(byte[] data, int offset, int length) {
        return decodeByteArray(data, offset, length, null);
    }

    public static Bitmap decodeByteArray(byte[] data, int offset, int length, Options opts) {
        throw new UnsupportedOperationException("BitmapFactory image decoding is not available in a module");
    }
}
