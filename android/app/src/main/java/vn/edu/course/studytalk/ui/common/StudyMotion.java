package vn.edu.course.studytalk.ui.common;

import android.animation.ValueAnimator;
import android.view.View;

import vn.edu.course.studytalk.R;

public final class StudyMotion {
    private StudyMotion() {}

    // A layered translucent drawable has no reliable outline for the native shadow.
    public static void roundGlass(View view) {
        view.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View v, android.graphics.Outline outline) {
                outline.setRoundRect(0, 0, v.getWidth(), v.getHeight(), v.getHeight() / 2f);
                outline.setAlpha(.6f);
            }
        });
    }

    public static void appear(View view) {
        if (view == null || !view.isLaidOut() || !ValueAnimator.areAnimatorsEnabled()) return;
        view.animate().cancel();
        view.setAlpha(.55f);
        view.setScaleX(.94f);
        view.setScaleY(.94f);
        view.animate().alpha(1f).scaleX(1f).scaleY(1f)
                .setDuration(view.getResources().getInteger(R.integer.loop_press)).start();
    }

    public static void focus(View view) {
        view.setOnFocusChangeListener((v, focused) -> {
            float raised = focused ? v.getResources().getDisplayMetrics().density * 3 : 0;
            if (ValueAnimator.areAnimatorsEnabled()) v.animate().translationZ(raised).setDuration(160).start();
            else v.setTranslationZ(raised);
        });
    }
}
