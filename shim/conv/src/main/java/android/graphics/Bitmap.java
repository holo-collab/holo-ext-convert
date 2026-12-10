package android.graphics;

import java.io.OutputStream;
import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.Arrays;

/**
 * In-memory ARGB pixel buffer for Bitmap manipulation. Pixel transforms and blitting work on real int[]
 * backing data, while PNG/JPEG compression throws UnsupportedOperationException because no codec is bundled.
 */
public final class Bitmap {
    public enum Config {
        ALPHA_8, RGB_565, ARGB_4444, ARGB_8888
    }

    public enum CompressFormat {
        JPEG, PNG, WEBP
    }

    private final int width;
    private final int height;
    private final Config config;
    final int[] pixels;
    private boolean recycled;

    private Bitmap(int width, int height, Config config, int[] pixels) {
        this.width = Math.max(0, width);
        this.height = Math.max(0, height);
        this.config = config == null ? Config.ARGB_8888 : config;
        this.pixels = pixels;
    }

    public static Bitmap createBitmap(int width, int height, Config config) {
        if (width <= 0 || height <= 0) throw new IllegalArgumentException("width and height must be > 0");
        return new Bitmap(width, height, config, new int[width * height]);
    }

    public static Bitmap createBitmap(int[] colors, int width, int height, Config config) {
        if (width <= 0 || height <= 0) throw new IllegalArgumentException("width and height must be > 0");
        int[] copy = new int[width * height];
        if (colors != null) System.arraycopy(colors, 0, copy, 0, Math.min(colors.length, copy.length));
        return new Bitmap(width, height, config, copy);
    }

    public static Bitmap createBitmap(Bitmap source, int x, int y, int width, int height) {
        Bitmap out = createBitmap(width, height, source.config);
        int[] row = new int[width * height];
        source.getPixels(row, 0, width, x, y, width, height);
        out.setPixels(row, 0, width, 0, 0, width, height);
        return out;
    }

    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public Config getConfig() { return config; }
    public boolean isRecycled() { return recycled; }

    public void eraseColor(int color) {
        if (!recycled) Arrays.fill(pixels, color);
    }

    public void getPixels(int[] out, int offset, int stride, int x, int y, int w, int h) {
        copyRect(pixels, this.width, x, y, out, offset, stride, 0, 0, w, h, true);
    }

    public void setPixels(int[] in, int offset, int stride, int x, int y, int w, int h) {
        copyRect(in, stride, 0, 0, pixels, 0, this.width, x, y, w, h, false, offset);
    }

    private void copyRect(int[] src, int srcStride, int sx, int sy, int[] dst, int dstOffset, int dstStride, int dx, int dy, int w, int h, boolean reading) {
        copyRect(src, srcStride, sx, sy, dst, dstOffset, dstStride, dx, dy, w, h, reading, 0);
    }

    private void copyRect(int[] src, int srcStride, int sx, int sy, int[] dst, int dstOffset, int dstStride, int dx, int dy, int w, int h, boolean reading, int srcOffset) {
        for (int row = 0; row < h; row++) {
            int sY = sy + row;
            int dY = dy + row;
            if (reading && (sY < 0 || sY >= height)) continue;
            if (!reading && (dY < 0 || dY >= height)) continue;
            for (int col = 0; col < w; col++) {
                int sX = sx + col;
                int dX = dx + col;
                if (reading && (sX < 0 || sX >= width)) continue;
                if (!reading && (dX < 0 || dX >= width)) continue;
                dst[dstOffset + dY * dstStride + dX] = src[srcOffset + sY * srcStride + sX];
            }
        }
    }

    public void copyPixelsFromBuffer(Buffer src) {
        if (src instanceof IntBuffer) {
            IntBuffer ib = (IntBuffer) src;
            int n = Math.min(pixels.length, ib.remaining());
            ib.get(pixels, 0, n);
        } else if (src instanceof ByteBuffer) {
            ByteBuffer bb = (ByteBuffer) src;
            int n = Math.min(pixels.length, bb.remaining() / 4);
            for (int i = 0; i < n; i++) pixels[i] = bb.getInt();
        }
    }

    public Bitmap copy(Config config, boolean isMutable) {
        return new Bitmap(width, height, config, Arrays.copyOf(pixels, pixels.length));
    }

    public void recycle() { recycled = true; }

    public boolean compress(CompressFormat format, int quality, OutputStream stream) {
        throw new UnsupportedOperationException("Bitmap compression is not available in a module");
    }
}
