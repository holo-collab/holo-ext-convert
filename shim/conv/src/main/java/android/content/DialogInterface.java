package android.content;

/** Minimal dialog callback interface stand-in. */
public interface DialogInterface {
    interface OnCancelListener {
        void onCancel(DialogInterface dialog);
    }
    interface OnDismissListener {
        void onDismiss(DialogInterface dialog);
    }
}
