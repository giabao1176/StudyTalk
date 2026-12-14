package vn.edu.course.studytalk.data.groups;

import androidx.annotation.NonNull;
import androidx.room.Entity;

@Entity(tableName = "group_conversations", primaryKeys = {"accountId", "id"})
public final class GroupConversation {
    @NonNull public final String accountId;
    @NonNull public final String id;
    @NonNull public final String name;
    @NonNull public final String myRole;
    public final int memberCount;

    public GroupConversation(@NonNull String accountId, @NonNull String id, @NonNull String name,
                             @NonNull String myRole, int memberCount) {
        this.accountId = accountId;
        this.id = id;
        this.name = name;
        this.myRole = myRole;
        this.memberCount = memberCount;
    }

    public boolean canManage() {
        return "ADMIN".equals(myRole);
    }
}
