package vn.edu.course.studytalk.data.chat;

import android.content.Context;
import android.util.AtomicFile;
import android.util.Base64;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.UUID;
import vn.edu.course.studytalk.data.feed.FeedRepository;

/** Worker-thread storage. Files are private to the app; only a generated basename enters Room. */
public final class OutboxStore {
    private static final Object FILE_LOCK = new Object();
    private final OutboxDao dao;
    private final File directory;

    public OutboxStore(Context context, OutboxDao dao) {
        this.dao = dao;
        directory = new File(context.getApplicationContext().getFilesDir(), "chat-outbox");
    }

    public OutboxItem enqueueText(String account, String room, String id, String body) throws IOException {
        validateId(account); validateId(room); validateId(id);
        if (body == null || body.codePointCount(0, body.length()) > 4000 ||
                body.matches("[\\p{IsWhite_Space}\\uFEFF]*") ||
                java.util.regex.Pattern.compile("[\\p{Cs}\\x00-\\x08\\x0b\\x0c\\x0e-\\x1f\\x7f-\\x9f]").matcher(body).find()) {
            throw new IOException("Invalid message");
        }
        OutboxItem item = new OutboxItem(account, room, id, "TEXT", body,
                null, null, null, System.currentTimeMillis(), "QUEUED", 0);
        dao.insert(item);
        return item;
    }

    public OutboxItem enqueueFile(String account, String room, String id,
                                  FeedRepository.AttachmentPayload payload) throws IOException {
        synchronized (FILE_LOCK) { return enqueueFileLocked(account, room, id, payload); }
    }

    private OutboxItem enqueueFileLocked(String account, String room, String id,
                                         FeedRepository.AttachmentPayload payload) throws IOException {
        validateId(account); validateId(room); validateId(id);
        if (payload == null || payload.filename == null || payload.filename.isEmpty() ||
                payload.filename.codePointCount(0, payload.filename.length()) > 120 ||
                payload.filename.matches(".*[\\\\/\\p{Cntrl}].*") ||
                !supported(payload.mime) || payload.data == null) throw new IOException("Invalid attachment");
        if (payload.data.length() > 4 * ((FeedRepository.MAX_FILE_BYTES + 2) / 3)) throw new IOException("Attachment too large");
        final byte[] bytes;
        try { bytes = Base64.decode(payload.data, Base64.DEFAULT); }
        catch (IllegalArgumentException invalid) { throw new IOException("Invalid attachment", invalid); }
        if (bytes.length == 0 || bytes.length > FeedRepository.MAX_FILE_BYTES) throw new IOException("Invalid attachment size");
        if (!directory.isDirectory() && !directory.mkdirs()) throw new IOException("Cannot create outbox directory");
        String local = UUID.randomUUID().toString();
        AtomicFile file = new AtomicFile(new File(directory, local));
        FileOutputStream stream = null;
        try {
            stream = file.startWrite();
            stream.write(bytes);
            file.finishWrite(stream);
            stream = null;
            OutboxItem item = new OutboxItem(account, room, id, "FILE", payload.filename,
                    payload.mime, payload.filename, local, System.currentTimeMillis(), "QUEUED", 0);
            dao.insert(item);
            return item;
        } catch (IOException | RuntimeException error) {
            if (stream != null) file.failWrite(stream);
            file.delete();
            throw error;
        }
    }

    public FeedRepository.AttachmentPayload readFile(OutboxItem item) throws IOException {
        synchronized (FILE_LOCK) { return readFileLocked(item); }
    }

    private FeedRepository.AttachmentPayload readFileLocked(OutboxItem item) throws IOException {
        if (item == null) throw new IOException("Missing queued attachment");
        validateId(item.accountId); validateId(item.conversationId); validateId(item.clientMessageId);
        item = dao.find(item.accountId, item.conversationId, item.clientMessageId);
        if (item == null || !"FILE".equals(item.type) || !supported(item.mime) || item.fileName == null) {
            throw new IOException("Invalid queued attachment");
        }
        validateId(item.localFile);
        File file = new File(directory, item.localFile);
        try (java.io.FileInputStream input = new AtomicFile(file).openRead(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int count, total = 0;
            while ((count = input.read(buffer)) != -1) {
                total += count;
                if (total > FeedRepository.MAX_FILE_BYTES) throw new IOException("Queued file too large");
                out.write(buffer, 0, count);
            }
            if (total == 0) throw new IOException("Queued file is empty");
            return new FeedRepository.AttachmentPayload(item.fileName, item.mime,
                    Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP));
        }
    }

    public void remove(OutboxItem item) throws IOException {
        removeState(item, "QUEUED");
        removeState(item, "FAILED");
    }

    public void complete(OutboxItem item) throws IOException {
        removeState(item, "SENDING");
    }

    private void removeState(OutboxItem item, String expected) throws IOException {
        synchronized (FILE_LOCK) { removeStateLocked(item, expected); }
    }

    private void removeStateLocked(OutboxItem item, String expected) throws IOException {
        validateId(item.accountId); validateId(item.conversationId); validateId(item.clientMessageId);
        OutboxItem stored = dao.find(item.accountId, item.conversationId, item.clientMessageId);
        if (stored == null) return;
        if (stored.localFile != null) validateId(stored.localFile);
        if (dao.deleteIfState(item.accountId, item.conversationId, item.clientMessageId, expected) == 1 && stored.localFile != null) {
            new AtomicFile(new File(directory, stored.localFile)).delete();
        }
    }

    /** Only generated names in this dedicated directory are eligible for cleanup. */
    public void cleanupOrphans() {
        synchronized (FILE_LOCK) {
            java.util.Set<String> referenced = new java.util.HashSet<>(dao.localFiles());
            File[] files = directory.listFiles();
            if (files == null) return;
            for (File file : files) {
                String name = file.getName();
                String base = name.endsWith(".bak") || name.endsWith(".new")
                        ? name.substring(0, name.length() - 4) : name;
                try { validateId(base); } catch (IOException invalid) { continue; }
                if (!referenced.contains(base) && file.isFile()) file.delete();
            }
        }
    }

    private static void validateId(String id) throws IOException {
        try { if (id != null && UUID.fromString(id).toString().equals(id)) return; }
        catch (IllegalArgumentException ignored) { }
        throw new IOException("Invalid outbox identifier");
    }

    private static boolean supported(String mime) {
        return "image/png".equals(mime) || "image/jpeg".equals(mime) || "image/webp".equals(mime)
                || "application/pdf".equals(mime) || "text/plain".equals(mime);
    }
}
