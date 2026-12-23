package vn.edu.course.studytalk.ui.chat;

import android.app.Application;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import androidx.core.content.FileProvider;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.MutableLiveData;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.data.chat.ChatRepository.Draft;
import vn.edu.course.studytalk.data.chat.ChatRepository.Failure;
import vn.edu.course.studytalk.data.chat.ChatRepository.Message;
import vn.edu.course.studytalk.data.chat.ChatRepository.Page;
import vn.edu.course.studytalk.data.chat.ChatRepository.Room;
import vn.edu.course.studytalk.data.chat.ChatRepository;
import vn.edu.course.studytalk.data.chat.OutboxDatabase;
import vn.edu.course.studytalk.data.chat.OutboxItem;
import vn.edu.course.studytalk.data.chat.OutboxScheduler;
import vn.edu.course.studytalk.data.chat.OutboxStore;
import vn.edu.course.studytalk.ui.feed.FeedAttachment;

public final class ChatViewModel extends AndroidViewModel {
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private ChatRepository repo;
    private String newest;
    private boolean refreshAgain;
    private boolean firstPage;
    private String readPending, readLast;
    private boolean readInFlight;

    final MutableLiveData<ChatViewModel> state = new MutableLiveData<>();
    final MutableLiveData<OpenedFile> openedFile = new MutableLiveData<>();
    static final class OpenedFile {
        final Uri uri; final String mime;
        OpenedFile(Uri uri, String mime) { this.uri = uri; this.mime = mime; }
    }
    List<Room> rooms = Collections.emptyList();
    List<OutboxItem> outboxItems = Collections.emptyList();
    Timeline timeline = new Timeline();
    String id, title, user, before, peer;
    boolean groupRoom;
    String draft = "";
    String pickerRoom;
    private Uri selectedFile;
    ChatRepository.FileDraft retryFile;
    String search = "";
    int roomFilter;

    vn.edu.course.studytalk.ui.common.ImagePreviews.Source preview(Message message) {
        ChatRepository source = repo;
        String room = id;
        return () -> {
            if (source == null || room == null) throw new IOException("Closed room");
            return source.attachment(room, message);
        };
    }

    void previewDenied(IOException error) {
        if (repo == null || !(error instanceof Failure)) return;
        int status = ((Failure) error).status;
        if (status == 401) block(true);
        else if (status == 403 || status == 404) load(false);
    }
    boolean active, loading, rejected;
    int notice;

    public ChatViewModel(Application app) { super(app); }

    static boolean shouldRefreshForMessage(String currentRoom, String eventRoom) {
        return eventRoom != null && (currentRoom == null || currentRoom.equals(eventRoom));
    }

    static boolean acknowledgesFile(ChatRepository.FileDraft pending, Message item, String actor) {
        return pending != null && item != null && actor != null && actor.equals(item.senderId)
                && pending.clientMessageId.equals(item.clientMessageId);
    }

    static boolean retryableFileFailure(int code) {
        return code == 0 || code == 408 || code == 429 || code >= 500;
    }

    static String attachmentSuffix(String mime) throws IOException {
        if (mime == null) throw new IOException("Missing file type");
        switch (mime) {
            case "image/png": return ".png";
            case "image/jpeg": return ".jpg";
            case "image/webp": return ".webp";
            case "application/pdf": return ".pdf";
            case "text/plain": return ".txt";
            default: throw new IOException("Unsupported file type");
        }
    }

    void session(boolean allowed, String argument) {
        if (active == allowed && state.getValue() != null) return;
        active = allowed;
        open(allowed ? argument : null);
    }

    void open(String conversation) {
        if (repo != null) repo.close();
        if (!active) clearCachedFiles();
        repo = active ? new ChatRepository(getApplication()) : null;
        id = conversation;
        groupRoom = false;
        peer = user = title = before = newest = null;
        draft = "";
        pickerRoom = null;
        selectedFile = null;
        openedFile.setValue(null);
        readPending = readLast = null;
        readInFlight = false;
        retryFile = null;
        search = "";
        rooms = Collections.emptyList();
        outboxItems = Collections.emptyList();
        timeline = new Timeline();
        firstPage = true;
        loading = refreshAgain = rejected = false;
        notice = active ? 0 : R.string.chat_login;
        if (active) load(false);
        else update();
    }

    void removed(String room) {
        if (room == null || !active) return;
        if (id == null) load(false);
        else if (id.equals(room)) block(false);
    }

    private void block(boolean unauthorized) {
        if (repo == null) return;
        repo.close();
        repo = null;
        groupRoom = false;
        peer = user = title = before = newest = null;
        draft = "";
        pickerRoom = null;
        selectedFile = null;
        openedFile.setValue(null);
        readPending = readLast = null;
        readInFlight = false;
        retryFile = null;
        clearCachedFiles();
        search = "";
        rooms = Collections.emptyList();
        outboxItems = Collections.emptyList();
        timeline = new Timeline();
        loading = refreshAgain = false;
        rejected = unauthorized;
        notice = unauthorized ? R.string.chat_login : R.string.chat_removed;
        update();
    }

    private void update() { state.setValue(this); }

    private void clearCachedFiles() {
        File[] cached = new File(getApplication().getCacheDir(), "chat-files").listFiles();
        if (cached != null) for (File file : cached) if (file.isFile()) file.delete();
    }

    private interface Request<T> { T run(ChatRepository source) throws IOException; }

    private <T> void request(Request<T> task, Consumer<T> result, boolean sending) {
        request(task, result, sending, code -> {});
    }

    private <T> void request(Request<T> task, Consumer<T> result, boolean sending, Consumer<Integer> failed) {
        ChatRepository source = repo;
        worker.execute(() -> {
            try {
                T value = task.run(source);
                main.post(() -> {
                    if (repo != source) return;
                    result.accept(value);
                    finish(sending);
                });
            } catch (IOException | RuntimeException error) {
                int code = error instanceof Failure ? ((Failure) error).status : 0;
                main.post(() -> {
                    if (repo != source) return;
                    if (code == 401 || code == 403 || code == 404) {
                        block(code == 401);
                        return;
                    }
                    if (sending) timeline.fail();
                    failed.accept(code);
                    notice = code == 409 ? R.string.chat_conflict : R.string.chat_error;
                    finish(sending);
                });
            }
        });
    }

    private void finish(boolean sending) {
        if (!sending) loading = false;
        update();
        if (!loading && timeline.sending == null && selectedFile != null) {
            Uri pending = selectedFile;
            selectedFile = null;
            sendFile(pending);
            if (loading) return;
        }
        if (refreshAgain && !loading && timeline.sending == null) load(false);
    }

    void load(boolean older) {
        if (repo == null || (older && before == null)) return;
        if (loading || timeline.sending != null) {
            if (!older) refreshAgain = true;
            return;
        }
        loading = true;
        refreshAgain = false;
        notice = 0;
        update();
        if (id == null) {
            request(ChatRepository::rooms, result -> rooms = result, false);
            return;
        }
        String room = id;
        String cursor = older ? before : null;
        // An empty first page has no anchor. A later sync must still reach that empty boundary.
        String stop = older || firstPage ? null : newest == null ? "" : newest;
        request(source -> catchUp(key -> source.history(room, key), cursor, stop), page -> {
            user = page.userId;
            peer = page.conversation.peerUserId;
            title = page.conversation.name;
            groupRoom = "GROUP".equals(page.conversation.type);
            for (Message item : page.items) {
                timeline.accept(item, user);
                if (acknowledgesFile(retryFile, item, user)) retryFile = null;
            }
            if (older || firstPage) before = page.nextCursor;
            firstPage = false;
            if (!older && !page.items.isEmpty()) newest = page.items.get(0).id;
        }, false);
    }

    // On reconnect there may be more than one page between the latest snapshot and our last read.
    interface History { Page read(String before) throws IOException; }

    static Page catchUp(History source, String cursor, String stop) throws IOException {
        Page page = source.read(cursor);
        if (stop == null) return page;
        Set<String> seen = new HashSet<>();
        List<Message> all = new ArrayList<>();
        while (true) {
            all.addAll(page.items);
            if (page.nextCursor == null || page.items.stream().anyMatch(m -> stop.equals(m.id))) break;
            if (!seen.add(page.nextCursor)) throw new IOException();
            page = source.read(page.nextCursor);
        }
        page.items = all;
        return page;
    }

    boolean send(Draft retry) {
        if (repo == null || user == null || loading || timeline.sending != null) return false;
        if (retry == null) {
            if (!Timeline.valid(draft)) {
                notice = R.string.chat_invalid;
                update();
                return false;
            }
            timeline.sending = new Draft(draft);
            draft = "";
        } else if (!timeline.retry(retry)) return false;
        String room = id, actor = user;
        Draft pending = timeline.sending;
        notice = 0;
        update();
        request(source -> {
            OutboxStore store = new OutboxStore(getApplication(), OutboxDatabase.get(getApplication()).outbox());
            store.enqueueText(actor, room, pending.clientMessageId, pending.body);
            try { OutboxScheduler.schedule(getApplication(), actor); } catch (RuntimeException ignored) { /* retained for later scheduling */ }
            return pending;
        }, queued -> timeline.sending = null, true);
        return true;
    }

    void sendFile(Uri uri) {
        if (uri == null || repo == null || id == null || !id.equals(pickerRoom)) return;
        // A realtime refresh may begin while the system picker is open. Keep the
        // returned URI until that request finishes instead of silently dropping it.
        if (loading || timeline.sending != null) {
            selectedFile = uri;
            return;
        }
        if (user == null || retryFile != null) {
            pickerRoom = null;
            notice = R.string.chat_error;
            update();
            return;
        }
        pickerRoom = null;
        loading = true; notice = 0; update();
        String room = id, actor = user;
        request(source -> {
            ChatRepository.FileDraft file = new ChatRepository.FileDraft(FeedAttachment.read(getApplication().getContentResolver(), uri));
            OutboxStore store = new OutboxStore(getApplication(), OutboxDatabase.get(getApplication()).outbox());
            store.enqueueFile(actor, room, file.clientMessageId, file.attachment);
            try { OutboxScheduler.schedule(getApplication(), actor); } catch (RuntimeException ignored) { /* retained for later scheduling */ }
            return file;
        }, queued -> { }, false);
    }

    void retryFile() {
        if (repo == null || user == null || loading || timeline.sending != null || retryFile == null) return;
        ChatRepository.FileDraft pending = retryFile;
        String room = id, actor = user;
        loading = true; notice = 0; update();
        request(source -> source.sendFile(room, actor, pending), message -> {
            retryFile = null;
            timeline.accept(message, actor);
        }, false, code -> { if (!retryableFileFailure(code)) retryFile = null; });
    }

    void discardFile() {
        if (!loading) { retryFile = null; update(); }
    }

    void retryOutbox(OutboxItem item) {
        if (item == null || user == null || !user.equals(item.accountId) || !item.conversationId.equals(id)) return;
        worker.execute(() -> {
            if (OutboxDatabase.get(getApplication()).outbox().retry(item.accountId, item.conversationId, item.clientMessageId) == 1) {
                OutboxScheduler.schedule(getApplication(), item.accountId);
            }
        });
    }

    void discardOutbox(OutboxItem item) {
        if (item == null || user == null || !user.equals(item.accountId) || !item.conversationId.equals(id)) return;
        worker.execute(() -> {
            try { new OutboxStore(getApplication(), OutboxDatabase.get(getApplication()).outbox()).remove(item); }
            catch (IOException ignored) { main.post(() -> { notice = R.string.chat_error; update(); }); }
        });
    }

    // Called only for a message visible while the chat screen is resumed.
    void markVisible(String messageId) {
        if (repo == null || id == null || user == null || messageId == null || messageId.equals(readLast)) return;
        readPending = messageId;
        flushRead();
    }

    private void flushRead() {
        if (readInFlight || readPending == null || repo == null || id == null) return;
        String requested = readPending, room = id;
        readPending = null;
        ChatRepository source = repo;
        readInFlight = true;
        worker.execute(() -> {
            try {
                source.markRead(room, requested);
                main.post(() -> {
                    if (repo != source) return;
                    readInFlight = false;
                    readLast = requested;
                    if (requested.equals(readPending)) readPending = null;
                    flushRead();
                });
            } catch (IOException | RuntimeException error) {
                int code = error instanceof Failure ? ((Failure) error).status : 0;
                main.post(() -> {
                    if (repo != source) return;
                    readInFlight = false;
                    if (code == 401 || code == 403 || code == 404) block(code == 401);
                    // Other failures retry on a later screen refresh or scroll.
                });
            }
        });
    }

    void openFile(Message message) {
        if (repo == null || id == null || loading || message.attachment == null) return;
        loading = true; notice = 0; update();
        String room = id;
        request(source -> {
            byte[] content = source.attachment(room, message);
            File dir = new File(getApplication().getCacheDir(), "chat-files");
            if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Cannot create cache");
            File file = File.createTempFile("studytalk-", attachmentSuffix(message.attachment.mime), dir);
            try (FileOutputStream stream = new FileOutputStream(file)) { stream.write(content); }
            return new OpenedFile(FileProvider.getUriForFile(getApplication(), getApplication().getPackageName() + ".feedfiles", file), message.attachment.mime);
        }, openedFile::setValue, false);
    }

    @Override protected void onCleared() {
        if (repo != null) repo.close();
        repo = null;
        worker.shutdownNow();
    }
}
