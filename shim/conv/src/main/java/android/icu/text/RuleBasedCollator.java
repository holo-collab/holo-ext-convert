package android.icu.text;

public class RuleBasedCollator extends Collator {
    public void setCaseLevel(boolean on) { caseLevel = on; }
    boolean caseLevel;

    @Override public int compare(String a, String b) {
        if (strength == PRIMARY && !caseLevel) { a = a.toLowerCase(); b = b.toLowerCase(); }
        return super.compare(a, b);
    }
}
