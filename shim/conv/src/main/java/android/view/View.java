package android.view;
public class View {
    public static class MeasureSpec {
        public static final int UNSPECIFIED = 0;
        public static final int EXACTLY = 1 << 30;
        public static final int AT_MOST = 2 << 30;
        private static final int MODE_MASK = 3 << 30;

        public static int makeMeasureSpec(int size, int mode) {
            return (size & ~MODE_MASK) | (mode & MODE_MASK);
        }
    }

    private int width;
    private int height;
    private ViewGroup.LayoutParams layoutParams;
    private int importantForAccessibility;
    private float translationX;
    private float translationY;

    public View findViewById(int id) { return this; }
    public View getRootView() { return this; }
    public void setEnabled(boolean e) {}
    public ViewParent getParent() { return null; }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public void measure(int widthMeasureSpec, int heightMeasureSpec) {
        this.width = widthMeasureSpec & ~MeasureSpec.MODE_MASK;
        this.height = heightMeasureSpec & ~MeasureSpec.MODE_MASK;
    }
    public void layout(int l, int t, int r, int b) {
        this.width = r - l;
        this.height = b - t;
    }
    public ViewGroup.LayoutParams getLayoutParams() { return layoutParams; }
    public void setLayoutParams(ViewGroup.LayoutParams params) { this.layoutParams = params; }
    public void setBackgroundColor(int color) {}
    public int getImportantForAccessibility() { return importantForAccessibility; }
    public void setImportantForAccessibility(int mode) { this.importantForAccessibility = mode; }
    public float getTranslationX() { return translationX; }
    public void setTranslationX(float translationX) { this.translationX = translationX; }
    public float getTranslationY() { return translationY; }
    public void setTranslationY(float translationY) { this.translationY = translationY; }
}
