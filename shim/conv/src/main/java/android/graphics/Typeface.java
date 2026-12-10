package android.graphics;

import java.io.File;

/** Minimal font family stand-in. */
public class Typeface {
    public static final Typeface DEFAULT = new Typeface();
    public static final Typeface DEFAULT_BOLD = new Typeface();

    public static Typeface createFromFile(File path) { return DEFAULT; }
}
