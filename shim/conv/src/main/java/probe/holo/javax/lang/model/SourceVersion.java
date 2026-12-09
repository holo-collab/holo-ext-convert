package probe.holo.javax.lang.model;

/** The two questions about names that script engines ask: is this a Java keyword, is this a Java name. */
public final class SourceVersion {
    private static final java.util.Set<String> KEYWORDS = new java.util.HashSet<>(java.util.Arrays.asList(
        "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char", "class", "const", "continue", "default", "do",
        "double", "else", "enum", "extends", "final", "finally", "float", "for", "goto", "if", "implements", "import", "instanceof",
        "int", "interface", "long", "native", "new", "package", "private", "protected", "public", "return", "short", "static",
        "strictfp", "super", "switch", "synchronized", "this", "throw", "throws", "transient", "try", "void", "volatile", "while",
        "true", "false", "null", "_"));

    private SourceVersion() {}

    public static boolean isKeyword(CharSequence s) { return KEYWORDS.contains(s.toString()); }

    public static boolean isIdentifier(CharSequence s) {
        if (s.length() == 0 || !Character.isJavaIdentifierStart(s.charAt(0))) return false;
        for (int i = 1; i < s.length(); i++) if (!Character.isJavaIdentifierPart(s.charAt(i))) return false;
        return true;
    }

    public static boolean isName(CharSequence s) {
        for (String part : s.toString().split("\\.", -1)) if (!isIdentifier(part) || isKeyword(part)) return false;
        return true;
    }
}
