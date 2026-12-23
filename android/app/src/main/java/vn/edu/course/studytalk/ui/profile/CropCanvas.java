package vn.edu.course.studytalk.ui.profile;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.function.IntConsumer;

/** All transforms use the same source-to-window matrix for preview and compressed output. */
public final class CropCanvas extends View {
    private final ScaleGestureDetector scale;
    private final Matrix image = new Matrix();
    private final RectF window = new RectF();
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final Path mask = new Path();
    private Bitmap bitmap;
    private boolean cover;
    private float zoom = 1, x, y, touchX, touchY;
    private int turns;
    IntConsumer onZoom;

    public CropCanvas(Context context, AttributeSet attrs) {
        super(context, attrs);
        scale = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector detector) {
                zoom(Math.round((zoom * detector.getScaleFactor() - 1) * 100));
                if (onZoom != null) onZoom.accept(Math.round((zoom - 1) * 100));
                return true;
            }
        });
    }

    void setPhoto(Bitmap source, boolean wide, float[] state) {
        bitmap = source;
        cover = wide;
        if (state != null) {
            zoom = state[0]; x = state[1]; y = state[2]; turns = (int) state[3];
        }
        update();
    }

    float[] state() { return new float[]{zoom, x, y, turns}; }

    void zoom(int value) {
        zoom = Math.max(1f, Math.min(4f, 1 + value / 100f));
        update();
    }

    void rotate() {
        turns = (turns + 1) % 4;
        x = y = 0;
        update();
    }

    private static float clamp(float v, float max) {
        return Math.max(-max, Math.min(v, max));
    }

    private void update() {
        if (bitmap == null || getWidth() == 0 || getHeight() == 0) return;
        float ratio = cover ? 2f : 1f;
        float w = Math.min(getWidth(), getHeight() * ratio) * .96f;
        float h = w / ratio, cx = getWidth() / 2f, cy = getHeight() / 2f;
        window.set(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2);
        float bw = turns % 2 == 0 ? bitmap.getWidth() : bitmap.getHeight();
        float bh = turns % 2 == 0 ? bitmap.getHeight() : bitmap.getWidth();
        float factor = zoom * Math.max(w / bw, h / bh);
        x = clamp(x, Math.max(0, (bw * factor / w - 1) / 2));
        y = clamp(y, Math.max(0, (bh * factor / h - 1) / 2));
        image.setTranslate(-bitmap.getWidth() / 2f, -bitmap.getHeight() / 2f);
        image.postRotate(90f * turns);
        image.postScale(factor, factor);
        image.postTranslate(cx + x * w, cy + y * h);
        mask.reset();
        if (cover) mask.addRect(window, Path.Direction.CW);
        else mask.addOval(window, Path.Direction.CW);
        invalidate();
    }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) { update(); }

    @Override protected void onDraw(Canvas canvas) {
        if (bitmap == null) return;
        canvas.drawBitmap(bitmap, image, paint);
        int save = canvas.save();
        canvas.clipOutPath(mask);
        canvas.drawColor(0xac041619);
        canvas.restoreToCount(save);
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(Color.WHITE);
        paint.setStrokeWidth(2f);
        canvas.drawPath(mask, paint);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (bitmap == null || window.isEmpty() || !isEnabled()) return false;
        scale.onTouchEvent(e);
        if (e.getActionMasked() == MotionEvent.ACTION_MOVE && e.getPointerCount() == 1) {
            x += (e.getX() - touchX) / window.width();
            y += (e.getY() - touchY) / window.height();
            update();
        } else if (e.getActionMasked() == MotionEvent.ACTION_UP) performClick();
        int index = e.getActionMasked() == MotionEvent.ACTION_POINTER_UP && e.getActionIndex() == 0 ? 1 : 0;
        touchX = e.getX(index);
        touchY = e.getY(index);
        return true;
    }
    @Override public boolean performClick() { super.performClick(); return true; }

    Encoder snapshot() {
        int width = cover ? 1280 : 512, height = cover ? 640 : 512;
        Matrix output = new Matrix(image);
        output.postTranslate(-window.left, -window.top);
        float factor = width / window.width();
        output.postScale(factor, factor);
        Bitmap input = bitmap;
        return () -> {
            Bitmap result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(result);
            canvas.drawColor(Color.WHITE);
            canvas.drawBitmap(input, output, new Paint(Paint.FILTER_BITMAP_FLAG));
            ByteArrayOutputStream stream = new ByteArrayOutputStream();
            if (!result.compress(Bitmap.CompressFormat.JPEG, 89, stream)) throw new IOException();
            return stream.toByteArray();
        };
    }

    interface Encoder { byte[] encode() throws IOException; }
}
