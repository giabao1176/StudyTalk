package vn.edu.course.studytalk.ui.common;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.ImageView;
import android.widget.TextView;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import vn.edu.course.studytalk.R;

/** View-scoped thumbnails. No application-wide cache or disk writes. */
public final class ImagePreviews {
    public interface Source { byte[] read() throws IOException; }
    public interface Denied { void handle(IOException error); }

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final LruCache<String, Bitmap> images = new LruCache<String, Bitmap>(4 * 1024 * 1024) {
        @Override protected int sizeOf(String key, Bitmap value) { return value.getByteCount(); }
    };
    private volatile int generation;

    public void reset() {
        generation++;
        images.evictAll();
    }

    public void close() {
        reset();
        worker.shutdownNow();
    }

    public void cancel(ImageView image) {
        if (image.getTag() instanceof AtomicBoolean) ((AtomicBoolean) image.getTag()).set(false);
        image.setTag(null);
        image.setImageDrawable(null);
        image.setVisibility(View.GONE);
    }

    public void bind(ImageView image, TextView status, String key, Source source, Denied denied, Runnable ready) {
        cancel(image);
        status.setVisibility(View.GONE);
        status.setOnClickListener(null);
        status.setClickable(false);
        if (key == null || worker.isShutdown()) return;
        Bitmap cached = images.get(key);
        if (cached != null) {
            show(image, cached);
            return;
        }
        status.setMinHeight(0);
        status.setText(R.string.emerald_loading);
        status.setVisibility(View.VISIBLE);
        int ticket = generation;
        int limit = image.getResources().getDimensionPixelSize(R.dimen.emerald_photo);
        // A new binding cancels the previous request, including results waiting in the main queue.
        AtomicBoolean request = new AtomicBoolean(true);
        image.setTag(request);
        worker.execute(() -> {
            if (generation != ticket || !request.get() || Thread.currentThread().isInterrupted()) return;
            try {
                byte[] bytes = source.read();
                if (generation != ticket || !request.get() || Thread.currentThread().isInterrupted()) return;
                Bitmap result = decode(bytes, limit);
                main.post(() -> {
                    if (ticket != generation || image.getTag() != request) return;
                    images.put(key, result);
                    status.setVisibility(View.GONE);
                    show(image, result);
                    ready.run();
                });
            } catch (IOException | RuntimeException error) {
                main.post(() -> {
                    if (ticket != generation) return;
                    if (error instanceof IOException) denied.handle((IOException) error);
                    if (ticket != generation || image.getTag() != request) return;
                    status.setText(R.string.emerald_preview);
                    status.setMinHeight(status.getResources().getDimensionPixelSize(R.dimen.study_touch));
                    status.setOnClickListener(v -> bind(image, status, key, source, denied, ready));
                });
            }
        });
    }

    private static Bitmap decode(byte[] bytes, int limit) throws IOException {
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(bytes, 0, bytes.length, opts);
        if (opts.outWidth <= 0 || opts.outHeight <= 0) throw new IOException("Invalid image");
        opts.inSampleSize = 1;
        while (Math.max(opts.outWidth, opts.outHeight) / opts.inSampleSize > Math.min(768, limit * 2)) {
            opts.inSampleSize *= 2;
        }
        opts.inJustDecodeBounds = false;
        Bitmap bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, opts);
        if (bitmap == null) throw new IOException("Unreadable image");
        return bitmap;
    }

    private static void show(ImageView image, Bitmap bitmap) {
        if (!image.getClipToOutline()) {
            image.setBackgroundResource(R.drawable.study_soft);
            image.setOutlineProvider(ViewOutlineProvider.BACKGROUND);
            image.setClipToOutline(true);
        }
        image.setImageBitmap(bitmap);
        image.setVisibility(View.VISIBLE);
    }
}
