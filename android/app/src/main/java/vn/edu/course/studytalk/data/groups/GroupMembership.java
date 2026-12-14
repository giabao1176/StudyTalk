package vn.edu.course.studytalk.data.groups;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;

@Entity(tableName = "group_memberships",
        primaryKeys = {"accountId", "conversationId", "userId"},
        foreignKeys = @ForeignKey(entity = GroupConversation.class,
                parentColumns = {"accountId", "id"}, childColumns = {"accountId", "conversationId"},
                onDelete = ForeignKey.CASCADE))
public final class GroupMembership {
    @NonNull public final String accountId;
    @NonNull public final String conversationId;
    @NonNull public final String userId;
    @NonNull public final String displayName;
    @NonNull public final String role;

    public GroupMembership(@NonNull String accountId, @NonNull String conversationId,
                           @NonNull String userId, @NonNull String displayName, @NonNull String role) {
        this.accountId = accountId;
        this.conversationId = conversationId;
        this.userId = userId;
        this.displayName = displayName;
        this.role = role;
    }
}
