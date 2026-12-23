package vn.edu.course.studytalk.data.chat;

import android.content.Context;
import androidx.room.Room;
import java.util.UUID;
import java.io.IOException;
import vn.edu.course.studytalk.data.feed.FeedRepository;

/** Uses a unique test-owned on-disk database, not the user's outbox. */
public final class OutboxRoomCheck {
    private OutboxRoomCheck() { }

    public static void run(Context context) throws IOException {
        String name = "outbox-check-" + UUID.randomUUID() + ".db";
        String a = UUID.randomUUID().toString(), b = UUID.randomUUID().toString();
        String room = UUID.randomUUID().toString(), id = UUID.randomUUID().toString();
        String fileId = UUID.randomUUID().toString();
        OutboxItem[] fileItem = new OutboxItem[1];
        try {
            OutboxDatabase first = Room.databaseBuilder(context, OutboxDatabase.class, name).build();
            try {
                first.outbox().insert(new OutboxItem(a, room, id, "TEXT", "hello", null, null, null, 1, "QUEUED", 0));
                first.outbox().insert(new OutboxItem(b, room, id, "TEXT", "other", null, null, null, 2, "QUEUED", 0));
                OutboxStore store = new OutboxStore(context, first.outbox());
                fileItem[0] = store.enqueueFile(a, room, fileId,
                        new FeedRepository.AttachmentPayload("sample.txt", "text/plain", "aGVsbG8="));
                check(first.outbox().setState(b, room, id, "FAILED", 403) == 1, "Cannot change B state");
                check(first.outbox().next(a) != null && first.outbox().next(b) == null, "Account isolation failed");
            } finally { first.close(); }
            OutboxDatabase second = Room.databaseBuilder(context, OutboxDatabase.class, name).build();
            try {
                OutboxItem persisted = second.outbox().find(a, room, id);
                check(persisted != null && "hello".equals(persisted.body) && id.equals(persisted.clientMessageId),
                        "Queued message did not survive database reopen");
                check(second.outbox().claim(a, room, id) == 1 && second.outbox().claim(a, room, id) == 0,
                        "A queued message was claimed twice");
                new OutboxStore(context, second.outbox()).remove(persisted);
                check(second.outbox().find(a, room, id) != null, "Discard removed an in-flight message");
                check(second.outbox().deleteIfState(a, room, id, "QUEUED") == 0,
                        "An in-flight message was deleted as queued");
                check(second.outbox().recover(a) == 1 && second.outbox().next(a) != null,
                        "Interrupted send was not recovered");
                check(second.outbox().claim(a, room, id) == 1, "Recovered message was not claimable");
                check(second.outbox().finishAttempt(a, room, id, "FAILED", 403) == 1,
                        "Failure status was not saved");
                check(second.outbox().retry(a, room, id) == 1 && second.outbox().next(a) != null,
                        "Failed message did not return to queue");
                OutboxStore store = new OutboxStore(context, second.outbox());
                check("aGVsbG8=".equals(store.readFile(fileItem[0]).data), "Queued file did not survive reopen");
                store.remove(fileItem[0]);
                check(second.outbox().find(a, room, fileId) == null, "Queued file entry was not removed");
                check(second.outbox().delete(a, room, id) == 1, "Cannot delete A item");
                check(second.outbox().find(b, room, id) != null, "Deleting A removed B item");
            } finally { second.close(); }
            String claims = "{\"sub\":\"" + a + "\",\"exp\":4102444800}";
            String token = "x." + android.util.Base64.encodeToString(claims.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                    android.util.Base64.URL_SAFE | android.util.Base64.NO_WRAP | android.util.Base64.NO_PADDING) + ".y";
            check(a.equals(OutboxWorker.owner(token, 1)) && OutboxWorker.owner(token, 4102444800L) == null
                    && OutboxWorker.owner("bad", 1) == null, "Token namespace validation failed");
        } finally {
            if (fileItem[0] != null) {
                OutboxDatabase cleanup = Room.databaseBuilder(context, OutboxDatabase.class, name).build();
                try { new OutboxStore(context, cleanup.outbox()).remove(fileItem[0]); }
                finally { cleanup.close(); }
            }
            context.deleteDatabase(name);
        }
    }

    private static void check(boolean valid, String message) {
        if (!valid) throw new AssertionError(message);
    }
}
