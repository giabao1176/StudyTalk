package vn.edu.course.studytalk.ui.chat;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.LinearLayout;

/** Room rows fill their parent. Messages keep a readable gutter at any window width. */
public final class BubbleLayout extends LinearLayout {
    public BubbleLayout(Context context, AttributeSet attrs) { super(context, attrs); }

    @Override protected void onMeasure(int width, int height) {
        if (MeasureSpec.getMode(width) == MeasureSpec.AT_MOST) {
            width = MeasureSpec.makeMeasureSpec(Math.round(MeasureSpec.getSize(width) * .82f),
                    MeasureSpec.AT_MOST);
        }
        super.onMeasure(width, height);
    }
}
