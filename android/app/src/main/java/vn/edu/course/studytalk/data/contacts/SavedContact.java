package vn.edu.course.studytalk.data.contacts;

import androidx.annotation.NonNull;
import androidx.room.Entity;

/** Cached contact scoped to the signed-in accountId. */
@Entity(tableName = "contacts", primaryKeys = {"accountId", "userId"})
public final class SavedContact {
    @NonNull public final String accountId;
    @NonNull public final String userId;
    @NonNull public final String displayName;
    @NonNull public final String phone;
    public final long createdAt;

    public SavedContact(@NonNull String accountId, @NonNull String userId,
                        @NonNull String displayName, @NonNull String phone, long createdAt) {
        this.accountId = accountId;
        this.userId = userId;
        this.displayName = displayName;
        this.phone = phone;
        this.createdAt = createdAt;
    }
}
