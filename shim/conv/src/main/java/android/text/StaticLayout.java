package android.text;

/** Multi-line text layout stand-in reporting approximate height from line breaks and width. */
public class StaticLayout extends Layout {
    private final int height;

    public StaticLayout(CharSequence source, TextPaint paint, int width, Alignment align, float spacingmult, float spacingadd, boolean includepad) {
        int len = source == null ? 0 : source.length();
        float textSize = paint == null ? 16f : paint.getTextSize();
        int lineHeight = Math.max(1, Math.round(textSize * Math.max(1f, spacingmult) + spacingadd));
        int lines = Math.max(1, width <= 0 ? 1 : 1 + (int) ((len * textSize * 0.6f) / width));
        this.height = lines * lineHeight;
    }

    @Override
    public int getHeight() { return height; }
}
