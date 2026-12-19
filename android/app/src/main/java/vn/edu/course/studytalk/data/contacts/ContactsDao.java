package vn.edu.course.studytalk.data.contacts;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Query;
import androidx.room.Transaction;
import androidx.room.Upsert;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Dao
public abstract class ContactsDao {
    @Query("SELECT * FROM contacts WHERE accountId = :owner ORDER BY displayName COLLATE NOCASE, userId")
    public abstract LiveData<List<SavedContact>> observeContacts(String owner);

    @Query("SELECT * FROM direct_conversations WHERE accountId = :owner ORDER BY createdAt DESC, peerDisplayName COLLATE NOCASE, id")
    public abstract LiveData<List<DirectConversation>> observeDirectConversations(String owner);

    @Query("SELECT userId FROM contacts WHERE accountId = :owner")
    public abstract List<String> contactIds(String owner);

    @Query("SELECT id FROM direct_conversations WHERE accountId = :owner")
    public abstract List<String> directIds(String owner);

    @Upsert
    public abstract void upsertContact(SavedContact contact);

    @Query("DELETE FROM contacts WHERE accountId = :owner AND userId = :userId")
    public abstract void deleteContact(String owner, String userId);

    @Upsert
    public abstract void upsertDirect(DirectConversation conversation);

    @Query("DELETE FROM direct_conversations WHERE accountId = :owner AND id = :id")
    public abstract void deleteDirect(String owner, String id);

    @Transaction
    public void replaceAll(String owner, List<SavedContact> contacts, List<DirectConversation> directs) {
        Set<String> staleContacts = new HashSet<>(contactIds(owner));
        for (SavedContact contact : contacts) {
            if (!owner.equals(contact.accountId)) throw new IllegalArgumentException("Mismatched account");
            upsertContact(contact);
            staleContacts.remove(contact.userId);
        }
        for (String userId : staleContacts) deleteContact(owner, userId);

        Set<String> staleDirects = new HashSet<>(directIds(owner));
        for (DirectConversation direct : directs) {
            if (!owner.equals(direct.accountId)) throw new IllegalArgumentException("Mismatched account");
            upsertDirect(direct);
            staleDirects.remove(direct.id);
        }
        for (String id : staleDirects) deleteDirect(owner, id);
    }
}
