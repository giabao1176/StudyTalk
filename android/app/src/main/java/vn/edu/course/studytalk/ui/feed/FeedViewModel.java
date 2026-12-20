package vn.edu.course.studytalk.ui.feed;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.MutableLiveData;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.data.feed.FeedRepository;

public final class FeedViewModel extends AndroidViewModel {
    final MutableLiveData<FeedViewModel> state = new MutableLiveData<>();
    final MutableLiveData<List<FeedRepository.Reply>> replies = new MutableLiveData<>();
    final MutableLiveData<Integer> published = new MutableLiveData<>(0);
    final MutableLiveData<Integer> replied = new MutableLiveData<>(0);
    final ExecutorService worker = Executors.newSingleThreadExecutor();
    final Handler main = new Handler(Looper.getMainLooper());
    final FeedRepository repo;
    List<FeedRepository.Post> posts = Collections.emptyList();
    String cursor, selected, pendingId, pendingBody, pendingKind;
    String replyId, replyBody, replyPost;
    boolean active, busy, rejected;
    int notice;
    private int generation;
    public FeedViewModel(Application app) { super(app); repo = new FeedRepository(app); }
    void session(boolean allowed) {
        if (allowed == active && state.getValue() != null) return;
        active = allowed; generation++; busy = rejected = false; cursor = selected = null;
        pendingId = pendingBody = pendingKind = null;
        replyId = replyBody = replyPost = null;
        posts = Collections.emptyList(); replies.setValue(Collections.emptyList());
        notice = allowed ? 0 : R.string.feed_login;
        if (allowed) load(false); else update();
    }
    private void update() { state.setValue(this); }
    interface Task { void run() throws IOException; }
    private void submit(Task task) {
        if (!active || busy) return;
        int ticket = generation; busy = true; notice = 0; update();
        worker.execute(() -> {
            try { task.run(); }
            catch (IOException | RuntimeException failure) {
                int status = failure instanceof FeedRepository.Failure ? ((FeedRepository.Failure) failure).status : 0;
                main.post(() -> {
                    if (ticket != generation) return;
                    busy = false;
                    if (status == 401) { active = false; posts = Collections.emptyList(); replies.setValue(Collections.emptyList()); rejected = true; notice = R.string.feed_login; }
                    else notice = R.string.feed_error;
                    update();
                });
            }
        });
    }
    void load(boolean older) {
        if (older && cursor == null) return;
        final int ticket = generation; final String before = older ? cursor : null;
        submit(() -> {
            FeedRepository.Page page = repo.posts(before);
            if (page.items == null) throw new IOException();
            main.post(() -> {
                if (ticket != generation) return;
                List<FeedRepository.Post> next = older ? new ArrayList<>(posts) : new ArrayList<>();
                next.addAll(page.items); posts = next; cursor = page.nextCursor; busy = false; update();
            });
        });
    }
    void post(String body, boolean ai) {
        String text = body.trim();
        if (text.isEmpty() || text.codePointCount(0, text.length()) > 4000) { notice = R.string.feed_invalid; update(); return; }
        String kind = ai ? "AI_SHARE" : "QUESTION";
        if (!text.equals(pendingBody) || !kind.equals(pendingKind)) {
            pendingId = UUID.randomUUID().toString(); pendingBody = text; pendingKind = kind;
        }
        final int ticket = generation;
        Map<String, String> data = new HashMap<>(); data.put("id", pendingId); data.put("body", text); data.put("kind", kind);
        submit(() -> {
            repo.post(data);
            main.post(() -> { if (ticket != generation) return; pendingId = pendingBody = pendingKind = null; published.setValue(published.getValue() + 1); busy = false; load(false); });
        });
    }
    void loadReplies(String post) {
        selected = post; replies.setValue(null); final int ticket = generation;
        submit(() -> {
            FeedRepository.Replies page = repo.replies(post);
            if (page.items == null) throw new IOException();
            main.post(() -> { if (ticket != generation || !post.equals(selected)) return; replies.setValue(page.items); busy = false; update(); });
        });
    }
    void delete(String post) {
        final int ticket = generation;
        submit(() -> { repo.delete(post); main.post(() -> { if (ticket != generation) return; busy = false; load(false); }); });
    }
    void reply(String post, String body) {
        String text = body.trim();
        if (text.isEmpty() || text.codePointCount(0, text.length()) > 4000) { notice = R.string.feed_invalid; update(); return; }
        final int ticket = generation;
        if (!text.equals(replyBody) || !post.equals(replyPost)) {
            replyId = UUID.randomUUID().toString(); replyBody = text; replyPost = post;
        }
        Map<String, String> data = new HashMap<>(); data.put("id", replyId); data.put("body", text);
        submit(() -> { repo.reply(post, data); main.post(() -> { if (ticket != generation) return; replyId = replyBody = replyPost = null; replied.setValue(replied.getValue() + 1); busy = false; loadReplies(post); }); });
    }
    @Override protected void onCleared() { generation++; worker.shutdownNow(); }
}
