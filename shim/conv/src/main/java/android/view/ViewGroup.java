package android.view;

/** Minimal container view kept so WebView overlay scaffolding loads cleanly. */
public class ViewGroup extends View implements ViewParent {
    public static class LayoutParams {
        public static final int MATCH_PARENT = -1;
        public static final int WRAP_CONTENT = -2;
        public int width;
        public int height;

        public LayoutParams(int width, int height) {
            this.width = width;
            this.height = height;
        }
    }

    public void addView(View child, LayoutParams params) {}
    public void removeView(View view) {}
}
