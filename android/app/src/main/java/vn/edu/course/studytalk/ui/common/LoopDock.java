package vn.edu.course.studytalk.ui.common;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.OvershootInterpolator;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import vn.edu.course.studytalk.R;

/** Keep the Material menu and accessibility semantics. Only the selected capsule moves. */
public final class LoopDock extends BottomNavigationView {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect bounds = new Rect();
    private final RectF pill = new RectF();
    private final ValueAnimator glide = ValueAnimator.ofFloat(0, 1);
    private float center, target, radiusX, iconY, radiusY;
    private int requested;
    private final float inset;

    public LoopDock(Context context, AttributeSet attrs) {
        super(context, attrs);
        setItemActiveIndicatorEnabled(false);
        fill.setColor(context.getColor(R.color.loop_capsule));
        inset = getResources().getDimensionPixelSize(R.dimen.study_space_xs);
        glide.setInterpolator(new OvershootInterpolator(.6f));
        glide.setDuration(getResources().getInteger(R.integer.loop_motion));
        glide.addUpdateListener(a -> {
            center = (float) a.getAnimatedValue();
            invalidate();
        });
    }

    public void select(int id) {
        requested = id;
        if (isLaidOut()) position(id, true);
    }

    private void position(int id, boolean animate) {
        View item = findViewById(id);
        if (item == null || item.getWidth() == 0) return;
        item.getDrawingRect(bounds);
        offsetDescendantRectToMyCoords(item, bounds);
        // Keep the entire Material item clickable. Only the icon has a moving background.
        float halfIcon = getItemIconSize() * .5f;
        radiusX = Math.min(bounds.width() * .5f - inset, halfIcon + 3 * inset);
        radiusY = halfIcon + inset * .5f;
        iconY = bounds.top + getItemPaddingTop() + halfIcon;
        float next = bounds.exactCenterX();
        if (next == target && (glide.isRunning() || center == target)) return;
        glide.cancel();
        target = next;
        if (animate && center > 0 && hasWindowFocus() && isShown() && ValueAnimator.areAnimatorsEnabled()) {
            glide.setFloatValues(center, target);
            glide.start();
            performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
        } else {
            center = target;
            invalidate();
        }
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        position(requested == 0 ? getSelectedItemId() : requested, false);
    }

    @Override protected void dispatchDraw(Canvas canvas) {
        if (center > 0) {
            pill.set(center - radiusX, iconY - radiusY, center + radiusX, iconY + radiusY);
            float radius = pill.height() * .5f;
            canvas.drawRoundRect(pill, radius, radius, fill);
        }
        super.dispatchDraw(canvas);
    }

    private void settle() {
        glide.cancel();
        center = target;
        invalidate();
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (!focused) settle();
    }

    @Override public void onVisibilityAggregated(boolean visible) {
        super.onVisibilityAggregated(visible);
        if (!visible) settle();
    }

    @Override protected void onDetachedFromWindow() {
        settle();
        super.onDetachedFromWindow();
    }
}
