package vn.edu.course.studytalk.ui.groups;

import android.content.res.Configuration;
import android.graphics.Rect;
import android.view.View;
import android.widget.EditText;

import com.google.android.material.color.MaterialColors;

import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.NestedScrollView;

import vn.edu.course.studytalk.R;

/** Only pad the part of this scroll view actually covered by the IME, excluding the host navigation. */
public final class GroupsInsets {
    private GroupsInsets() {}

    public static void apply(View scroll) {
        // The shared Activity already paints the Auralis background in day mode.
        if ((scroll.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES) {
            scroll.setBackgroundColor(MaterialColors.getColor(scroll,
                    com.google.android.material.R.attr.colorSurface));
        }
        if (!(scroll instanceof NestedScrollView)) return;
        // BottomNavigationView may resize the fragment after the IME insets arrive.
        // Measuring earlier would reserve the keyboard height twice.
        scroll.addOnLayoutChangeListener((v, l, t, r, b, oldL, oldT, oldR, oldB) -> {
            if (b != oldB || t != oldT) v.post(() -> fitField(v));
        });
        ViewCompat.setOnApplyWindowInsetsListener(scroll, (view, insets) -> {
            view.post(() -> fitField(view));
            return insets;
        });
        ViewCompat.requestApplyInsets(scroll);
    }

    private static void fitField(View view) {
        WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(view);
        if (insets == null || !view.isAttachedToWindow()) return;
        int ime = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
        int[] location = new int[2];
        view.getLocationInWindow(location);
        int covered = location[1] + view.getHeight() - (view.getRootView().getHeight() - ime);
        int bottom = ime == 0 ? 0 : Math.max(0, covered);
        if (bottom != view.getPaddingBottom()) view.setPadding(0, 0, 0, bottom);
        View field = view.findFocus();
        if (ime == 0 || !(field instanceof EditText)) return;
        Rect rect = new Rect(0, 0, field.getWidth(), field.getHeight());
        int space = view.getHeight() - bottom;
        View send = view.findViewById(R.id.ai_send);
        if (send != null) {
            field.getLocationInWindow(location);
            int top = location[1];
            send.getLocationInWindow(location);
            int throughButton = location[1] + send.getHeight() - top;
            if (throughButton <= space) rect.bottom = Math.max(rect.bottom, throughButton);
        }
        if (rect.height() > space) field.getFocusedRect(rect);
        field.requestRectangleOnScreen(rect, true);
    }
}
