package vn.edu.course.studytalk.data.chat;

import android.content.Context;
import android.util.Base64;
import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;
import com.google.gson.Gson;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import vn.edu.course.studytalk.ui.account.SessionStore;

/** One worker chain per account; server authentication remains authoritative. */
public final class OutboxWorker extends Worker {
    private volatile ChatRepository activeRepository;
    public OutboxWorker(@NonNull Context context, @NonNull WorkerParameters params) { super(context, params); }

    private static final class Claims { String sub; long exp; }

    static String owner(String token, long now) {
        try {
            String[] parts = token.split("\\.", -1);
            if (parts.length != 3 || parts[0].isEmpty() || parts[2].isEmpty()) return null;
            Claims claims = new Gson().fromJson(new String(Base64.decode(parts[1], Base64.URL_SAFE | Base64.NO_WRAP),
                    StandardCharsets.UTF_8), Claims.class);
            if (claims == null || claims.sub == null || claims.exp <= now ||
                    !UUID.fromString(claims.sub).toString().equals(claims.sub)) return null;
            return claims.sub;
        } catch (RuntimeException invalid) { return null; }
    }

    @NonNull @Override public Result doWork() {
        String account = getInputData().getString("accountId");
        String token;
        try { token = new SessionStore(getApplicationContext()).read(); }
        catch (Exception unavailable) { return Result.success(); }
        if (token == null || account == null || !account.equals(owner(token, System.currentTimeMillis() / 1000))) return Result.success();
        OutboxDao dao = OutboxDatabase.get(getApplicationContext()).outbox();
        OutboxStore store = new OutboxStore(getApplicationContext(), dao);
        store.cleanupOrphans();
        dao.recover(account);
        ChatRepository source = new ChatRepository(getApplicationContext());
        activeRepository = source;
        try {
            while (!isStopped()) {
                OutboxItem item = dao.next(account);
                if (item == null) return Result.success();
                if (dao.claim(account, item.conversationId, item.clientMessageId) != 1) continue;
                try {
                    ChatRepository.Page page = source.history(item.conversationId, null);
                    if (!account.equals(page.userId)) {
                        dao.finishAttempt(account, item.conversationId, item.clientMessageId, "QUEUED", 0);
                        return Result.success();
                    }
                    if ("TEXT".equals(item.type)) {
                        source.send(item.conversationId, account, new ChatRepository.Draft(item.clientMessageId, item.body));
                    } else if ("FILE".equals(item.type)) {
                        final vn.edu.course.studytalk.data.feed.FeedRepository.AttachmentPayload payload;
                        try { payload = store.readFile(item); }
                        catch (IOException missing) {
                            dao.finishAttempt(account, item.conversationId, item.clientMessageId, "FAILED", 422);
                            continue;
                        }
                        source.sendFile(item.conversationId, account, new ChatRepository.FileDraft(item.clientMessageId, payload));
                    } else {
                        dao.finishAttempt(account, item.conversationId, item.clientMessageId, "FAILED", 400);
                        continue;
                    }
                    store.complete(item);
                } catch (IOException failure) {
                    int code = failure instanceof ChatRepository.Failure ? ((ChatRepository.Failure) failure).status : 0;
                    String current;
                    try { current = new SessionStore(getApplicationContext()).read(); }
                    catch (Exception unavailable) { current = null; }
                    if (code == 401 || isStopped() || !token.equals(current)) {
                        dao.finishAttempt(account, item.conversationId, item.clientMessageId, "QUEUED", 0);
                        return Result.success();
                    }
                    if (code == 0 || code == 408 || code == 429 || code >= 500) {
                        dao.finishAttempt(account, item.conversationId, item.clientMessageId, "QUEUED", code);
                        return Result.retry();
                    }
                    dao.finishAttempt(account, item.conversationId, item.clientMessageId, "FAILED", code);
                }
            }
            return Result.retry();
        } finally {
            activeRepository = null;
            source.close();
        }
    }

    @Override public void onStopped() {
        ChatRepository source = activeRepository;
        if (source != null) source.close();
        super.onStopped();
    }
}
