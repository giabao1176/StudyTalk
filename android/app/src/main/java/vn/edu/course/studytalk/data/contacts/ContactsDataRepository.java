package vn.edu.course.studytalk.data.contacts;

import androidx.lifecycle.LiveData;

import java.io.IOException;
import java.util.List;

/** Contract for account-scoped Contacts and DIRECT conversations backed by REST and Room. */
public interface ContactsDataRepository {
    LiveData<List<SavedContact>> contacts(String owner);
    LiveData<List<DirectConversation>> directConversations(String owner);
    String currentAccount() throws IOException;
    void refreshAll(String owner) throws IOException;
    ContactCandidate lookup(String owner, String phone) throws IOException;
    void addContact(String owner, String userId) throws IOException;
    void removeContact(String owner, String userId) throws IOException;
    DirectConversation openDirect(String owner, String peerUserId) throws IOException;

    final class Failure extends IOException {
        public final int status;
        public Failure(int status) {
            this.status = status;
        }
    }
}
