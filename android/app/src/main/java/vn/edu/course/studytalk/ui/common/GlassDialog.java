package vn.edu.course.studytalk.ui.common;

import android.content.Context;
import androidx.appcompat.content.res.AppCompatResources;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import vn.edu.course.studytalk.R;

/** Keep the Material dialog's window insets, button handling and accessibility. */
public final class GlassDialog extends MaterialAlertDialogBuilder {
    public GlassDialog(Context context) {
        super(context);
        setBackground(AppCompatResources.getDrawable(getContext(), R.drawable.glass_dialog));
    }
}
