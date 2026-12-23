package vn.edu.course.studytalk.ui.common;

import android.content.res.Resources;
import android.graphics.drawable.GradientDrawable;
import android.widget.TextView;

import java.text.BreakIterator;
import java.util.Locale;

import vn.edu.course.studytalk.R;

/** The same name keeps its color across chat, contacts, groups and the feed. */
public final class StudyAvatar {
    private StudyAvatar() {}

    private static final int[] SURFACES = {R.color.study_panel, R.color.study_mint, R.color.study_sun, R.color.study_rose};
    private static final int[] INKS = {R.color.study_ink, R.color.study_accent, R.color.study_gold, R.color.study_pink};

    public static int ink(android.content.Context context, String name) {
        return context.getColor(INKS[Math.floorMod(name.trim().hashCode(), INKS.length)]);
    }

    public static void bind(TextView view, String name) {
        String label = name == null ? "" : name.trim();
        int index = Math.floorMod(label.hashCode(), SURFACES.length);
        Resources resources = view.getResources();
        Locale locale = resources.getConfiguration().getLocales().get(0);
        int end = label.isEmpty() ? 0 : 1;
        if (end != 0 && (Character.isSurrogate(label.charAt(0))
                || (label.length() > 1 && label.charAt(1) > 127))) {
            BreakIterator letters = BreakIterator.getCharacterInstance(locale);
            letters.setText(label);
            end = letters.next();
        }
        view.setText(label.substring(0, end).toUpperCase(locale));
        GradientDrawable background;
        if (view.getBackground() instanceof GradientDrawable) {
            background = (GradientDrawable) view.getBackground().mutate();
        } else {
            background = new GradientDrawable();
            view.setBackground(background);
        }
        background.setShape(GradientDrawable.OVAL);
        background.setColor(view.getContext().getColor(SURFACES[index]));
        view.setTextColor(view.getContext().getColor(INKS[index]));
    }
}
