package vn.edu.course.studytalk.data.groups;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Transaction;
import androidx.room.Upsert;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Dao
public abstract class GroupDao {
    @Query("SELECT * FROM group_conversations WHERE accountId = :owner ORDER BY name COLLATE NOCASE, id")
    public abstract LiveData<List<GroupConversation>> observeGroups(String owner);

    @Query("SELECT * FROM group_memberships WHERE accountId = :owner AND conversationId = :id "
            + "ORDER BY role, displayName COLLATE NOCASE, userId")
    public abstract LiveData<List<GroupMembership>> observeMembers(String owner, String id);

    @Query("SELECT id FROM group_conversations WHERE accountId = :owner")
    public abstract List<String> ids(String owner);

    @Query("SELECT DISTINCT conversationId FROM group_memberships WHERE accountId = :owner")
    abstract List<String> cachedRosters(String owner);

    // SQLite REPLACE would delete the parent and cascade to the offline roster.
    @Upsert
    public abstract void save(GroupConversation group);

    @Query("DELETE FROM group_conversations WHERE accountId = :owner AND id = :id")
    public abstract void forget(String owner, String id);

    @Query("DELETE FROM group_memberships WHERE accountId = :owner AND conversationId = :id")
    abstract void clearMembers(String owner, String id);

    @Insert
    abstract void insertMembers(List<GroupMembership> members);

    @Query("DELETE FROM group_memberships WHERE accountId = :owner AND conversationId = :id AND userId = :member")
    abstract int deleteMember(String owner, String id, String member);

    @Query("UPDATE group_conversations SET memberCount = MAX(1, memberCount - 1) WHERE accountId = :owner AND id = :id")
    abstract void decrement(String owner, String id);

    @Transaction
    public void memberRemoved(String owner, String id, String member) {
        if (deleteMember(owner, id, member) == 1) decrement(owner, id);
    }

    @Transaction
    public void replaceGroups(String owner, List<GroupConversation> groups) {
        Set<String> missing = new HashSet<>(ids(owner));
        for (GroupConversation group : groups) {
            if (!owner.equals(group.accountId)) throw new IllegalArgumentException("Mismatched account");
            save(group);
            missing.remove(group.id);
        }
        for (String id : missing) forget(owner, id);
    }

    @Transaction
    public void replaceDetail(GroupConversation group, List<GroupMembership> members) {
        for (GroupMembership member : members) {
            if (!group.accountId.equals(member.accountId) || !group.id.equals(member.conversationId)) {
                throw new IllegalArgumentException("Mismatched membership");
            }
        }
        save(group);
        clearMembers(group.accountId, group.id);
        insertMembers(members);
    }
}
