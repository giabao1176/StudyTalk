package vn.edu.course.studytalk.ui.common;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;

/** Both the main window and foreground calls use the same saved DayNight preference. */
public final class LoopAppearance {
    private static final String NIGHT = "night";

    private LoopAppearance() {}

    private static SharedPreferences preferences(Context context) {
        return context.getSharedPreferences("loop.appearance", Context.MODE_PRIVATE);
    }

    public static void restore(AppCompatActivity activity) {
        int mode = preferences(activity).getInt(NIGHT, AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        activity.getDelegate().setLocalNightMode(mode);
    }

    public static void save(AppCompatActivity activity, int mode) {
        preferences(activity).edit().putInt(NIGHT, mode).apply();
        activity.getDelegate().setLocalNightMode(mode);
    }
}
