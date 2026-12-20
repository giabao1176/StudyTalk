package vn.edu.course.studytalk.ui.feed;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;
import android.net.Uri;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import androidx.core.content.FileProvider;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.MutableLiveData;
import java.io.IOException;
import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.data.feed.FeedRepository;

public final class FeedViewModel extends AndroidViewModel {
    final MutableLiveData<FeedViewModel> state = new MutableLiveData<>();
    final MutableLiveData<List<FeedRepository.Reply>> replies = new MutableLiveData<>();
    final MutableLiveData<Integer> published = new MutableLiveData<>(0);
    final MutableLiveData<Integer> replied = new MutableLiveData<>(0);
    final MutableLiveData<OpenedFile> openedFile = new MutableLiveData<>();
    final MutableLiveData<Boolean> postUnavailable = new MutableLiveData<>();
    final ExecutorService worker = Executors.newSingleThreadExecutor();
    final Handler main = new Handler(Looper.getMainLooper());
    final FeedRepository repo;
    List<FeedRepository.Post> posts = Collections.emptyList();
    String cursor, selected, pendingId, pendingBody, pendingKind;
    String replyId, replyBody, replyPost;
    Uri attachmentUri, pendingAttachment;
    boolean active, busy, rejected;
    boolean refreshPending;
    String replyRefreshPending;
    int notice;
    private volatile int generation;
    private int pickerGeneration = -1;
    static final class OpenedFile {
        final Bitmap image; final Uri uri; final String mime, name;
        OpenedFile(Bitmap image, Uri uri, String mime, String name) { this.image = image; this.uri = uri; this.mime = mime; this.name = name; }
    }
    private static final class FileFailure extends IOException {
        FileFailure(IOException cause) { super(cause); }
    }
    public FeedViewModel(Application app) { super(app); repo = new FeedRepository(app); }
    void session(boolean allowed) {
        if (allowed == active && state.getValue() != null) return;
        active = allowed; generation++; busy = rejected = false; cursor = selected = null;
        refreshPending = false; replyRefreshPending = null;
        pendingId = pendingBody = pendingKind = null;
        attachmentUri = pendingAttachment = null; openedFile.setValue(null);
        pickerGeneration = -1;
        replyId = replyBody = replyPost = null;
        posts = Collections.emptyList(); replies.setValue(Collections.emptyList());
        notice = allowed ? 0 : R.string.feed_login;
        if (allowed) load(false); else { worker.execute(this::clearCachedFiles); update(); }
    }
    private void update() { state.setValue(this); }
    interface Task { void run() throws IOException; }
    private void submit(Task task) {
        if (!active || busy) return;
        int ticket = generation; busy = true; notice = 0; update();
        worker.execute(() -> {
            if (ticket != generation) return;
            try { task.run(); }
            catch (IOException | RuntimeException failure) {
                int status = failure instanceof FeedRepository.Failure ? ((FeedRepository.Failure) failure).status : 0;
                boolean fileError = failure instanceof FileFailure;
                main.post(() -> {
                    if (ticket != generation) return;
                    busy = false; refreshPending = false; replyRefreshPending = null;
                    if (status == 401) { active = false; posts = Collections.emptyList(); replies.setValue(Collections.emptyList()); rejected = true; notice = R.string.feed_login; }
                    else if (status == 404 && selected != null) {
                        selected = null; replies.setValue(Collections.emptyList()); postUnavailable.setValue(true);
                        notice = R.string.feed_post_unavailable; refreshPending = true;
                    } else notice = fileError ? R.string.feed_file_error : R.string.feed_error;
                    update();
                    if (status == 404) drain();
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
                next.addAll(page.items); posts = next; cursor = page.nextCursor; busy = false; update(); drain();
            });
        });
    }
    void post(String body, boolean ai) {
        String text = body.trim();
        if (text.isEmpty() || text.codePointCount(0, text.length()) > 4000) { notice = R.string.feed_invalid; update(); return; }
        String kind = ai ? "AI_SHARE" : "QUESTION";
        Uri file = attachmentUri;
        if (!text.equals(pendingBody) || !kind.equals(pendingKind) || !Objects.equals(file, pendingAttachment)) {
            pendingId = UUID.randomUUID().toString(); pendingBody = text; pendingKind = kind; pendingAttachment = file;
        }
        final int ticket = generation;
        Map<String, Object> data = new HashMap<>(); data.put("id", pendingId); data.put("body", text); data.put("kind", kind);
        submit(() -> {
            if (ticket != generation) return;
            String token = repo.token();
            if (file != null) {
                try { data.put("attachment", FeedAttachment.read(getApplication().getContentResolver(), file)); }
                catch (IOException invalid) { throw new FileFailure(invalid); }
            }
            if (ticket != generation) return;
            repo.post(data, token);
            main.post(() -> { if (ticket != generation) return; pendingId = pendingBody = pendingKind = null; pendingAttachment = attachmentUri = null; published.setValue(published.getValue() + 1); busy = false; load(false); });
        });
    }
    void beginAttachmentSelection() { pickerGeneration = generation; }
    void selectAttachment(Uri uri) {
        if (active && pickerGeneration == generation) { attachmentUri = uri; update(); }
        pickerGeneration = -1;
    }
    void clearAttachment() { if (!busy) { attachmentUri = null; update(); } }
    void openAttachment(FeedRepository.Post post) {
        FeedRepository.AttachmentInfo info = post.attachment;
        if (info == null || info.mime == null || info.filename == null || info.size <= 0 || info.size > FeedRepository.MAX_FILE_BYTES) return;
        if (!("image/png".equals(info.mime) || "image/jpeg".equals(info.mime) || "image/webp".equals(info.mime)
                || "application/pdf".equals(info.mime) || "text/plain".equals(info.mime))) return;
        final int ticket = generation;
        submit(() -> {
            byte[] data = repo.attachment(post.id, info);
            if (ticket != generation) return;
            OpenedFile opened;
            if (info.mime.startsWith("image/")) {
                BitmapFactory.Options options = new BitmapFactory.Options(); options.inJustDecodeBounds = true;
                BitmapFactory.decodeByteArray(data, 0, data.length, options);
                if (options.outWidth <= 0 || options.outHeight <= 0) throw new IOException("Invalid image");
                options.inJustDecodeBounds = false; options.inSampleSize = 1;
                while (options.outWidth / options.inSampleSize > 2048 || options.outHeight / options.inSampleSize > 2048)
                    options.inSampleSize *= 2;
                Bitmap image = BitmapFactory.decodeByteArray(data, 0, data.length, options);
                if (image == null) throw new IOException("Invalid image");
                opened = new OpenedFile(image, null, info.mime, info.filename);
            } else {
                File dir = new File(getApplication().getCacheDir(), "feed-files");
                if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Cannot create cache");
                File file = File.createTempFile("studytalk-", "application/pdf".equals(info.mime) ? ".pdf" : ".txt", dir);
                try (FileOutputStream output = new FileOutputStream(file)) { output.write(data); }
                Uri uri = FileProvider.getUriForFile(getApplication(), getApplication().getPackageName() + ".feedfiles", file);
                opened = new OpenedFile(null, uri, info.mime, info.filename);
            }
            main.post(() -> { if (ticket != generation) return; busy = false; openedFile.setValue(opened); update(); drain(); });
        });
    }
    private void clearCachedFiles() {
        File[] files = new File(getApplication().getCacheDir(), "feed-files").listFiles();
        if (files != null) for (File file : files) if (file.isFile()) file.delete();
    }
    void loadReplies(String post) {
        selected = post; replies.setValue(null); final int ticket = generation;
        submit(() -> {
            FeedRepository.Replies page = repo.replies(post);
            if (page.items == null) throw new IOException();
            main.post(() -> { if (ticket != generation) return; if (post.equals(selected)) replies.setValue(page.items); busy = false; update(); drain(); });
        });
    }
    void feedChanged(String post) {
        if (!active || post == null) return;
        refreshPending = true;
        if (post.equals(selected)) replyRefreshPending = post;
        drain();
    }
    void closeReplies() {
        selected = null; replyRefreshPending = null;
        if (active) { refreshPending = true; drain(); }
    }
    void requestRefresh() {
        if (!active) return;
        refreshPending = true;
        if (selected != null) replyRefreshPending = selected;
        drain();
    }
    void notifyView() { update(); }
    private void drain() {
        if (!active || busy) return;
        if (replyRefreshPending != null && replyRefreshPending.equals(selected)) {
            String post = replyRefreshPending; replyRefreshPending = null; loadReplies(post); return;
        }
        replyRefreshPending = null;
        if (refreshPending) { refreshPending = false; load(false); }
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
        submit(() -> {
            String token = repo.token();
            if (ticket != generation) return;
            repo.reply(post, data, token);
            main.post(() -> { if (ticket != generation) return; replyId = replyBody = replyPost = null; replied.setValue(replied.getValue() + 1); busy = false; if (post.equals(selected)) loadReplies(post); else load(false); });
        });
    }
    @Override protected void onCleared() { generation++; worker.shutdownNow(); }
}
