package vn.edu.course.studytalk.ui.profile;

import android.app.Application;
import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.core.graphics.drawable.RoundedBitmapDrawable;
import androidx.core.graphics.drawable.RoundedBitmapDrawableFactory;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModelProvider;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import vn.edu.course.studytalk.ui.MainActivity;
import vn.edu.course.studytalk.ui.common.StudyAvatar;

/** An Activity's in-memory image cache, scoped to a verified session. */
public final class ProfileModel extends AndroidViewModel {
    private final ExecutorService io = Executors.newFixedThreadPool(3);
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Map<View, Target> targets = new WeakHashMap<>();
    private final Map<String, Object> pending = new HashMap<>();
    private final LruCache<String, Boolean> absent = new LruCache<>(256);
    private final LruCache<String, Long> versions = new LruCache<>(256);
    private final LruCache<String, Bitmap> images = new LruCache<String, Bitmap>(8 * 1024 * 1024) {
        @Override protected int sizeOf(String key, Bitmap bitmap) { return bitmap.getByteCount(); }
    };
    final MutableLiveData<String> changed = new MutableLiveData<>();
    private ProfileRepository repository;
    private Runnable rejected;
    String owner;

    public ProfileModel(Application application) { super(application); }

    public void session(String id, Runnable onRejected) {
        rejected = onRejected;
        if (Objects.equals(owner, id)) return;
        if (repository != null) repository.close();
        repository = id == null ? null : new ProfileRepository(getApplication());
        owner = id;
        for (View view : targets.keySet()) {
            if (view instanceof TextView) StudyAvatar.bind((TextView) view, "");
            else ((ImageView) view).setImageDrawable(null);
        }
        targets.clear();
        versions.evictAll();
        clearImages();
        changed.setValue(null);
    }

    private void clearImages() {
        images.evictAll();
        absent.evictAll();
        pending.clear();
    }

    public void reconnected() {
        if (owner == null) return;
        clearImages();
        for (Map.Entry<View,Target> entry : targets.entrySet()) {
            if (entry.getKey().isAttachedToWindow()) load(entry.getKey(), entry.getValue());
        }
        changed.setValue("*");
    }

    public void invalidate(String id, long version) {
        if (owner == null || id == null) return;
        Long previous = versions.get(id);
        if (previous != null && previous >= version) return;
        versions.put(id, version);
        for (String kind : new String[]{"thumb", "avatar", "cover"}) {
            String key = id + "/" + kind;
            pending.remove(key);
            images.remove(key);
            absent.remove(key);
        }
        for (Map.Entry<View, Target> entry : targets.entrySet()) {
            Target target = entry.getValue();
            if (id.equals(target.id)) load(entry.getKey(), target);
        }
        changed.setValue(id);
    }

    static MainActivity activity(View view) {
        Context context = view.getContext();
        while (context instanceof ContextWrapper && !(context instanceof MainActivity))
            context = ((ContextWrapper) context).getBaseContext();
        return context instanceof MainActivity ? (MainActivity) context : null;
    }

    public static void link(View view, String id) {
        view.setOnClickListener(id == null ? null : v -> {
            MainActivity host = activity(v);
            if (host != null) host.openProfile(id);
        });
        view.setClickable(id != null);
    }

    public static void membership(TextView view, String account) {
        MainActivity host = activity(view);
        if (host != null) new ViewModelProvider(host).get(ProfileModel.class).bind(view, account, null, "thumb");
    }

    public static void avatar(TextView view, String id, String name) {
        MainActivity host = activity(view);
        if (host == null) { StudyAvatar.bind(view, name); return; }
        ProfileModel model = new ViewModelProvider(host).get(ProfileModel.class);
        model.bind(view, id, name, "thumb");
        link(view, id);
    }

    void bind(View view, String id, String name, String kind) {
        Target target = targets.remove(view);
        if (target == null || !Objects.equals(target.id, id) || !Objects.equals(target.name, name)
                || !target.kind.equals(kind)) {
            target = new Target(id, name, kind);
        }
        if (repository == null || id == null) { target.draw(view, null); return; }
        targets.put(view, target);
        load(view, target);
    }

    private static final class Target {
        final String id, name, key, kind;
        Target(String id, String name, String kind) {
            this.id = id;
            this.name = name;
            this.kind = kind;
            key = id + "/" + kind;
        }
        void draw(View view, Bitmap bitmap) {
            if (view instanceof ImageView) {
                ((ImageView) view).setImageBitmap(bitmap);
                return;
            }
            TextView text = (TextView) view;
            if (name == null) text.setVisibility(bitmap == null ? View.GONE : View.VISIBLE);
            text.setContentDescription(name);
            if (bitmap == null) StudyAvatar.bind(text, name);
            else {
                if (text.getBackground() instanceof RoundedBitmapDrawable
                        && ((RoundedBitmapDrawable) text.getBackground()).getBitmap() == bitmap) return;
                RoundedBitmapDrawable circle = RoundedBitmapDrawableFactory.create(view.getResources(), bitmap);
                circle.setCircular(true);
                text.setText("");
                text.setBackground(circle);
            }
        }
    }

    private void load(View view, Target t) {
        Bitmap cached = images.get(t.key);
        t.draw(view, cached);
        if (cached != null || absent.get(t.key) != null || pending.containsKey(t.key)) return;
        Object ticket = new Object();
        pending.put(t.key, ticket);
        run(repo -> repo.bitmap(t.id, "cover".equals(t.kind) ? "cover" : "avatar", "thumb".equals(t.kind)),
                (bitmap, error) -> {
            if (pending.get(t.key) != ticket) return;
            pending.remove(t.key);
            if (error == 404) absent.put(t.key, true);
            if (bitmap == null) return;
            images.put(t.key, bitmap);
            for (Map.Entry<View, Target> entry : targets.entrySet()) {
                if (entry.getValue().key.equals(t.key)) entry.getValue().draw(entry.getKey(), bitmap);
            }
        });
    }

    interface Job<T> { T perform(ProfileRepository repo) throws Exception; }
    interface Result<T> { void accept(T value, int status); }
    <T> void run(Job<T> job, Result<T> callback) {
        ProfileRepository source = repository;
        if (source == null) { callback.accept(null, 503); return; }
        io.execute(() -> {
            T value = null;
            int error = 0;
            try { value = job.perform(source); }
            catch (ProfileRepository.Failure failure) { error = failure.code; }
            catch (Exception failure) { error = 503; }
            T data = value;
            int status = error;
            main.post(() -> {
                if (source != repository) return;
                if (status == 401) { rejected.run(); return; }
                callback.accept(data, status);
            });
        });
    }

    @Override protected void onCleared() {
        session(null, null);
        io.shutdownNow();
    }
}
