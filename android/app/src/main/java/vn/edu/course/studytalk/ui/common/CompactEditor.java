package vn.edu.course.studytalk.ui.common;

import android.view.View;
import android.widget.EditText;

import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import vn.edu.course.studytalk.R;

/** Keep the focused field usable even on a short landscape window above the keyboard. */
public final class CompactEditor {
    private CompactEditor() {}

    public static void attach(View root, EditText field, View... extras) {
        int lines = field.getMaxLines();
        int threshold = root.getResources().getDimensionPixelSize(R.dimen.study_editor_min_height);
        root.addOnLayoutChangeListener((v, l, t, r, b, oldL, oldT, oldR, oldB) -> {
            WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(v);
            boolean compact = b - t < threshold && insets != null
                    && insets.isVisible(WindowInsetsCompat.Type.ime());
            for (View extra : extras) extra.setVisibility(compact ? View.GONE : View.VISIBLE);
            int limit = compact ? 1 : lines;
            if (field.getMaxLines() != limit) field.setMaxLines(limit);
        });
    }
}
