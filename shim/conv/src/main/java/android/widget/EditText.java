package android.widget;
public class EditText extends android.view.View {
    private CharSequence error;
    public void setError(CharSequence e) { error = e; }
    public CharSequence getError() { return error; }
    public void addTextChangedListener(android.text.TextWatcher w) {}
}
