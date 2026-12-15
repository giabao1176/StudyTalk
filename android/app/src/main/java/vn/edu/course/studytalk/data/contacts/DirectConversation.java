package vn.edu.course.studytalk.data.contacts;

import androidx.annotation.NonNull;
import androidx.room.Entity;

/** Cached 1-to-1 DIRECT conversation scoped to the signed-in accountId. */
@Entity(tableName = "direct_conversations", primaryKeys = {"accountId", "id"})
public final class DirectConversation {
    @NonNull public final String accountId;
    @NonNull public final String id;
    @NonNull public final String peerUserId;
    @NonNull public final String peerDisplayName;
    @NonNull public final String peerPhone;
    public final long createdAt;

    public DirectConversation(@NonNull String accountId, @NonNull String id,
                              @NonNull String peerUserId, @NonNull String peerDisplayName,
                              @NonNull String peerPhone, long createdAt) {
        this.accountId = accountId;
        this.id = id;
        this.peerUserId = peerUserId;
        this.peerDisplayName = peerDisplayName;
        this.peerPhone = peerPhone;
        this.createdAt = createdAt;
    }
}
